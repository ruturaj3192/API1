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
