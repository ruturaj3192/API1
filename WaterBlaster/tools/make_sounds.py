"""Synthesizes the game's sound effects. Run from WaterBlaster/: python3 tools/make_sounds.py"""
import math, random, struct, wave

RATE = 22050
random.seed(7)


def save(name, samples):
    with wave.open(f"assets/sounds/{name}.wav", "wb") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(RATE)
        f.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s)) * 32000)) for s in samples))


def tone(seconds, start, end, volume=0.6, decay=3.0, square=False):
    out, phase, n = [], 0.0, int(RATE * seconds)
    for i in range(n):
        p = i / n
        phase += 2 * math.pi * (start + (end - start) * p) / RATE
        v = math.sin(phase)
        if square:
            v = 0.5 if v > 0 else -0.5
        fade_in = min(1.0, i / (RATE * 0.004))
        out.append(v * volume * fade_in * math.exp(-decay * p) * (1 - p))
    return out


def noise(seconds, smooth, volume=0.6, decay=3.0):
    """Filtered noise: smooth near 0 is a hiss, near 1 is a rumble."""
    out, last, n = [], 0.0, int(RATE * seconds)
    for i in range(n):
        p = i / n
        last = last * smooth + random.uniform(-1, 1) * (1 - smooth)
        fade_in = min(1.0, i / (RATE * 0.004))
        out.append(last * volume * (1 + smooth * 3) * fade_in * math.exp(-decay * p) * (1 - p))
    return out


def mix(*tracks):
    n = max(len(t) for t in tracks)
    return [sum(t[i] for t in tracks if i < len(t)) for i in range(n)]


def notes(freqs, seconds, **kw):
    return [s for f in freqs for s in tone(seconds, f, f, **kw)]


# A seamless hiss for the spray: the tail is cross-faded into the head.
hiss, last = [], 0.0
for i in range(RATE):
    last = last * 0.35 + random.uniform(-1, 1) * 0.65
    hiss.append(last * 0.35 * (0.85 + 0.15 * math.sin(2 * math.pi * 14 * i / RATE)))
blend = RATE // 10
body = hiss[:-blend]
for i in range(blend):
    k = i / blend
    body[i] = body[i] * k + hiss[len(hiss) - blend + i] * (1 - k)
save("spray", body)

save("hit", mix(tone(0.07, 900, 380, 0.5), noise(0.05, 0.2, 0.25)))
save("smash", mix(noise(0.35, 0.6, 0.6), tone(0.2, 320, 70, 0.5)))
save("wall", mix(noise(0.9, 0.85, 0.7, 2.0), tone(0.7, 120, 35, 0.8, 2.0),
                 [0.0] * int(RATE * 0.25) + notes([523, 659, 784, 1047], 0.12, decay=1.0, volume=0.35)))
save("locked", notes([180, 140], 0.09, square=True, decay=1.0, volume=0.5))
save("powerup", notes([523, 659, 784, 1047, 1319], 0.08, decay=1.0, volume=0.45))
save("empty", mix(tone(0.3, 420, 90, 0.4, square=True), noise(0.25, 0.5, 0.3)))
save("splat", mix(tone(0.18, 500, 120, 0.55), noise(0.22, 0.45, 0.45)))
save("ouch", tone(0.45, 400, 110, 0.6, 1.5, square=True))
save("over", notes([392, 330, 262, 196], 0.22, decay=1.5, volume=0.5))
save("click", tone(0.06, 660, 990, 0.45))
save("roar", mix(tone(0.4, 160, 70, 0.45, 1.5, square=True), noise(0.4, 0.8, 0.35, 1.5)))
# Mints plopping into the bottle, one after another.
save("pour", [s for i in range(6) for s in tone(0.12, 1100 - i * 90, 300, 0.55) + [0.0] * int(RATE * 0.09)])
save("geyser", mix(noise(2.5, 0.25, 0.55, 1.0), noise(2.5, 0.9, 0.6, 1.2), tone(1.2, 90, 500, 0.35, 1.0)))

save("buy", notes([1319, 1760], 0.07, decay=0.8, volume=0.4) + tone(0.3, 2093, 2093, 0.4, 4.0))
save("victory", notes([523, 523, 523, 659, 784, 659, 784], 0.11, decay=0.8, volume=0.45) + tone(0.6, 1047, 1047, 0.5, 2.0))
save("wave", notes([392, 523, 659], 0.09, decay=1.0, volume=0.45, square=True))
save("bubble", mix(tone(0.25, 600, 1400, 0.4, 1.0), tone(0.25, 900, 1900, 0.2, 1.0)))
save("ready", notes([880, 1175, 1760], 0.08, decay=0.8, volume=0.4))
save("refill", tone(0.18, 300, 900, 0.4, 1.0))
save("rage", mix(tone(0.8, 90, 55, 0.6, 1.0, square=True), noise(0.8, 0.85, 0.5, 1.0)))
save("step", mix(tone(0.14, 300, 620, 0.35), noise(0.14, 0.6, 0.2)))


def music(name, beat, bass, melody, drums):
    """A seamless loop: every note has died away before the next step starts."""
    hz = lambda semitone: 220.0 * 2 ** (semitone / 12)
    out = []
    for i, note in enumerate(melody):
        length = int(RATE * beat)
        step = [0.0] * length
        parts = [tone(beat, hz(bass[i // 4 % len(bass)] - 12), hz(bass[i // 4 % len(bass)] - 12), 0.28, 1.5)]
        if note is not None:
            parts.append(tone(beat, hz(note), hz(note), 0.14, 2.5, square=True))
        if drums:
            parts.append(noise(0.05, 0.1, 0.12) if i % 2 else tone(0.1, 140, 45, 0.45))
        for part in parts:
            for k, v in enumerate(part[:length]):
                step[k] += v
        out += step
    save(name, out)


_ = None
music("music_menu", 0.25, [3, 8, -4, -2],
      [15, _, 19, _, 22, _, 19, _, 20, _, 24, _, 20, _, _, _, 8, _, 12, _, 15, _, 12, _, 10, _, 14, _, 17, _, 14, _], False)
music("music_play", 0.19, [0, 0, 5, 7],
      [12, _, 16, 19, _, 16, 12, _, 12, 16, 19, 24, _, 19, 16, _, 17, _, 21, 24, _, 21, 17, _, 19, _, 23, 26, 23, _, 19, _], True)
music("music_boss", 0.16, [0, -4, -5, -2],
      [12, 12, 15, 12, 18, 12, 17, 15, 8, 8, 12, 8, 15, 8, 14, 12, 7, 7, 11, 7, 14, 7, 13, 11, 10, 10, 14, 10, 17, 14, 19, 22], True)
