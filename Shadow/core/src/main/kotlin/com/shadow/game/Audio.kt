package com.shadow.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.AudioDevice
import com.badlogic.gdx.audio.Sound
import kotlin.math.floor
import kotlin.math.pow
import com.shadow.game.Sy.noise
import com.shadow.game.Sy.tone

/** Sound effects: synthesized once at startup, saved as small WAV files and played through libGDX's low-latency Sound. */
class Sfx {
    private val sounds = HashMap<String, Sound>()
    var volume = 0.9f
    var muted = false

    private fun defs(): Map<String, List<Voice>> = mapOf(
        "swing" to listOf(noise(0.16f, 1200f, 3800f, 0.22f, Filt.BAND, 2.5f)),
        "hit" to listOf(noise(0.1f, 2500f, 500f, 0.3f), tone(150f, 0.12f, Wave.SQUARE, 0.12f, -100f)),
        "heavy" to listOf(noise(0.22f, 3000f, 200f, 0.4f, Filt.LOW), tone(90f, 0.3f, Wave.SAW, 0.2f, -60f), tone(55f, 0.4f, Wave.SINE, 0.3f, -20f)),
        "kill" to listOf(tone(220f, 0.25f, Wave.SAW, 0.08f, -150f), noise(0.3f, 2000f, 200f, 0.25f, Filt.LOW)),
        "block" to listOf(noise(0.07f, 6000f, 3000f, 0.25f, Filt.HIGH), tone(700f, 0.1f, Wave.TRI, 0.09f, -300f)),
        "parry" to listOf(tone(1500f, 0.35f, Wave.TRI, 0.12f, -100f), tone(2250f, 0.3f, Wave.SINE, 0.08f, -100f), tone(3100f, 0.25f, Wave.SINE, 0.05f), noise(0.1f, 8000f, 4000f, 0.2f, Filt.HIGH)),
        "hurt" to listOf(tone(180f, 0.3f, Wave.SAW, 0.14f, -120f), noise(0.18f, 1500f, 200f, 0.3f, Filt.LOW)),
        "dash" to listOf(noise(0.22f, 400f, 4000f, 0.2f, Filt.BAND, 1.5f)),
        "star" to listOf(noise(0.12f, 5000f, 2500f, 0.12f, Filt.BAND, 4f), tone(1800f, 0.06f, Wave.SQUARE, 0.02f, -800f)),
        "jump" to listOf(tone(280f, 0.12f, Wave.SINE, 0.07f, 260f), noise(0.08f, 800f, 1600f, 0.06f)),
        "land" to listOf(noise(0.08f, 500f, 120f, 0.2f, Filt.LOW)),
        "gem" to listOf(tone(1760f, 0.12f, Wave.TRI, 0.08f), tone(2349f, 0.22f, Wave.TRI, 0.08f, 0f, 0.06f)),
        "warn" to listOf(tone(1300f, 0.05f, Wave.SQUARE, 0.035f)),
        "special" to listOf(tone(70f, 1.0f, Wave.SAW, 0.14f, 500f), tone(2000f, 0.8f, Wave.TRI, 0.06f, -1500f), noise(0.9f, 300f, 5000f, 0.25f)),
        "wave" to listOf(tone(392f, 0.28f, Wave.TRI, 0.08f), tone(523f, 0.28f, Wave.TRI, 0.08f, 0f, 0.12f), tone(784f, 0.28f, Wave.TRI, 0.08f, 0f, 0.24f)),
        "boss" to listOf(tone(60f, 1.2f, Wave.SAW, 0.18f, -20f), tone(45f, 1.4f, Wave.SINE, 0.3f), noise(1.0f, 200f, 60f, 0.3f, Filt.LOW)),
        "stealth" to listOf(tone(520f, 0.1f, Wave.TRI, 0.1f), tone(780f, 0.25f, Wave.TRI, 0.1f, 0f, 0.08f), noise(0.15f, 3000f, 800f, 0.15f, Filt.BAND, 2f)),
        "alert" to listOf(tone(880f, 0.12f, Wave.SQUARE, 0.06f), tone(660f, 0.12f, Wave.SQUARE, 0.06f, 0f, 0.1f)),
        "over" to listOf(330f, 262f, 196f, 131f).mapIndexed { i, f -> tone(f, 0.6f, Wave.TRI, 0.12f, -30f, i * 0.25f) },
        // one intro sting per boss
        "in_tengu" to listOf(noise(1.4f, 300f, 6000f, 0.25f, Filt.BAND, 1.2f), tone(900f, 0.6f, Wave.SINE, 0.08f, 500f, 0.3f)),
        "in_frost" to listOf(1568f, 1976f, 2349f, 3136f).mapIndexed { i, f -> tone(f, 0.9f, Wave.SINE, 0.07f, 0f, i * 0.15f) },
        "in_berserker" to (0 until 8).map { tone(90f, 0.12f, Wave.SINE, 0.35f, -30f, it * 0.09f) } + noise(0.7f, 200f, 3000f, 0.25f, Filt.BAND, 1f, 0.7f),
        "in_oni" to listOf(tone(55f, 1.8f, Wave.SAW, 0.16f, -10f), noise(1.2f, 150f, 50f, 0.3f, Filt.LOW)),
        "in_phantom" to (0 until 4).map { tone(880f * 1.5f.pow(it % 2), 0.3f, Wave.TRI, 0.06f, -200f, it * 0.1f) },
        "in_samurai" to listOf(tone(196f, 0.9f, Wave.TRI, 0.1f), noise(0.15f, 4000f, 1500f, 0.3f, Filt.BAND, 3f)),
        "in_shogun" to listOf(130f, 196f, 261f).mapIndexed { i, f -> tone(f, 1.0f, Wave.SAW, 0.09f, 0f, i * 0.3f) },
    )

    fun load() {
        if (Gdx.audio == null) return
        for ((name, voices) in defs()) {
            try {
                val f = Gdx.files.local("sfx/$name.wav")
                f.writeBytes(Sy.wav(Sy.bake(voices)), false)
                sounds[name] = Gdx.audio.newSound(f)
            } catch (e: Exception) { Gdx.app.error("Sfx", "could not build $name: $e") }
        }
    }

    fun play(name: String, vol: Float = 1f) { if (!muted && volume > 0f) sounds[name]?.play(volume * vol) }
    fun bossIn(type: String) { play("boss"); sounds["in_$type"]?.let { if (!muted) it.play(volume) } }
    fun dispose() { sounds.values.forEach { it.dispose() } }
}

/** Boss music themes (ported from the web game): each boss has its own tempo, scale, drums, bass line and lead. */
class Theme(
    val bpm: Float, val root: Float, val scale: IntArray, val kick: IntArray, val snare: IntArray, val hat: Int,
    val bassWave: Wave, val padWave: Wave, val leadWave: Wave, val bass: IntArray, val lead: IntArray,
    val kickF: Float = 95f, val bassDur: Float = 0.22f, val leadDur: Float = 0.3f, val leadVol: Float = 0.11f, val sparkle: Boolean = false,
    val extra: ((Int, (Voice) -> Unit) -> Unit)? = null,
) {
    fun note(deg: Int, oct: Int = 0): Float {
        val n = scale.size; val d = ((deg % n) + n) % n
        return root * 2f.pow((scale[d] + 12 * (floor(deg.toFloat() / n).toInt() + oct)) / 12f)
    }
}
private const val R_ = -1
object Themes {
    lateinit var map: Map<String, Theme>
    fun init() {
        lateinit var frost: Theme; lateinit var shogun: Theme
        frost = Theme(88f, 261.63f, intArrayOf(0, 2, 3, 7, 10), intArrayOf(0), intArrayOf(), 0, Wave.SINE, Wave.TRI, Wave.SINE,
            intArrayOf(0, R_, R_, R_, R_, R_, R_, R_, 3, R_, R_, R_, R_, R_, R_, R_),
            intArrayOf(7, R_, R_, 5, R_, R_, 3, R_, R_, 2, R_, R_, 0, R_, R_, R_, 7, R_, R_, 9, R_, R_, 7, R_, R_, 5, R_, R_, 3, R_, 2, R_),
            kickF = 80f, bassDur = 0.8f, leadDur = 1.0f, leadVol = 0.1f, sparkle = true,
            extra = { step, add -> if (step % 4 == 2 && Rand.plainF() < 0.5f) add(tone(frost.note(10 + Rand.plainRange(0f, 5f).toInt()), 0.3f, Wave.SINE, 0.03f)) })
        shogun = Theme(142f, 130.81f, intArrayOf(0, 1, 4, 5, 7, 8, 10), intArrayOf(0, 4, 8, 12), intArrayOf(4, 12), 2, Wave.SAW, Wave.SAW, Wave.SAW,
            intArrayOf(0, 0, R_, 0, 0, R_, 0, 2, 0, 0, R_, 0, 3, R_, 2, R_),
            intArrayOf(7, R_, R_, 7, 8, R_, 7, R_, 5, R_, R_, 4, R_, R_, 2, R_, 7, R_, R_, 7, 9, R_, 8, R_, 7, R_, 5, R_, 4, R_, R_, R_),
            leadDur = 0.35f, leadVol = 0.09f, sparkle = true,
            extra = { step, add -> val m = shogun.lead[step % 32]; if (m != R_) add(tone(shogun.note(m) * 1.5f, 0.3f, Wave.SQUARE, 0.04f)) })
        map = mapOf(
            "boss" to Theme(150f, 146.83f, intArrayOf(0, 1, 5, 7, 8), intArrayOf(0, 6, 8, 14), intArrayOf(4, 12), 2, Wave.SAW, Wave.SAW, Wave.TRI,
                intArrayOf(0, R_, 0, R_, 0, R_, 2, R_, 0, R_, 0, R_, 3, R_, 1, R_),
                intArrayOf(5, R_, 6, R_, 5, 7, R_, 5, 8, R_, 7, R_, 5, R_, 4, R_, 5, R_, 6, R_, 7, R_, 8, R_, 7, 5, R_, 4, R_, 3, R_, R_), sparkle = true),
            "oni" to Theme(112f, 82.41f, intArrayOf(0, 3, 5, 6, 7, 10), intArrayOf(0, 3, 8, 11), intArrayOf(6, 14), 0, Wave.SQUARE, Wave.SAW, Wave.SAW,
                intArrayOf(0, R_, R_, R_, 0, R_, R_, R_, 3, R_, R_, R_, 2, R_, R_, R_),
                intArrayOf(0, R_, R_, R_, R_, R_, 3, R_, 5, R_, R_, R_, 4, R_, R_, R_, 0, R_, R_, R_, R_, R_, 3, R_, 6, R_, 5, R_, 3, R_, R_, R_),
                kickF = 70f, bassDur = 0.4f, leadDur = 0.55f, leadVol = 0.09f),
            "tengu" to Theme(164f, 220f, intArrayOf(0, 2, 4, 7, 9), intArrayOf(0, 8), intArrayOf(4, 12), 1, Wave.TRI, Wave.SINE, Wave.SINE,
                intArrayOf(0, R_, 2, R_, 3, R_, 2, R_, 0, R_, 2, R_, 4, R_, 3, R_),
                intArrayOf(5, 6, 7, 9, 7, 6, 5, R_, 4, 5, 6, 7, 9, 7, 6, R_, 7, 9, 10, 9, 7, 6, 5, R_, 6, 7, 6, 5, 4, R_, 2, R_),
                leadDur = 0.2f, leadVol = 0.1f, extra = { step, add -> if (step % 32 == 16) add(noise(1.1f, 500f, 5000f, 0.09f, Filt.BAND, 1.2f)) }),
            "phantom" to Theme(172f, 196f, intArrayOf(0, 2, 3, 6, 7, 8, 11), intArrayOf(0, 10), intArrayOf(4, 12), 1, Wave.SAW, Wave.TRI, Wave.SQUARE,
                intArrayOf(0, R_, 0, 0, R_, 0, R_, 2, 0, R_, 0, 0, R_, 3, R_, 2),
                intArrayOf(7, 9, 11, 9, 7, 9, 11, 12, 11, 9, 7, 6, 7, 9, 7, R_, 7, 9, 11, 14, 12, 11, 9, 7, 6, 7, 9, 7, 6, 4, 3, R_),
                leadDur = 0.1f, leadVol = 0.07f),
            "samurai" to Theme(96f, 164.81f, intArrayOf(0, 2, 5, 7, 9), intArrayOf(0, 8), intArrayOf(), 0, Wave.TRI, Wave.TRI, Wave.TRI,
                intArrayOf(0, R_, R_, R_, R_, R_, R_, R_, 0, R_, R_, R_, 2, R_, R_, R_),
                intArrayOf(5, R_, R_, R_, 7, R_, R_, 5, R_, R_, 4, R_, R_, R_, 2, R_, 5, R_, R_, R_, 7, R_, 9, R_, 7, R_, R_, 5, R_, R_, R_, R_),
                bassDur = 0.5f, leadDur = 0.45f, leadVol = 0.13f, sparkle = true,
                extra = { step, add -> val q = step % 16; if (q == 4 || q == 12) { add(tone(120f, 0.25f, Wave.SINE, 0.4f, -40f)); add(noise(0.12f, 500f, 150f, 0.2f, Filt.LOW)) } }),
            "frost" to frost,
            "shogun" to shogun,
            "berserker" to Theme(176f, 110f, intArrayOf(0, 1, 3, 5, 6, 8, 10), intArrayOf(0, 2, 4, 6, 8, 10, 12, 14), intArrayOf(4, 12), 1, Wave.SQUARE, Wave.SAW, Wave.SAW,
                intArrayOf(0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 3, 3, 1, 1),
                intArrayOf(7, R_, R_, R_, R_, R_, 6, R_, R_, R_, 5, R_, R_, R_, R_, R_, 7, R_, R_, 8, R_, R_, 7, R_, 6, R_, R_, R_, 5, R_, R_, R_),
                kickF = 90f, bassDur = 0.1f, leadDur = 0.15f, leadVol = 0.08f, extra = { step, add -> if (step % 4 == 0) add(noise(0.06f, 300f, 100f, 0.22f, Filt.LOW)) }),
        )
    }
}

/** Streams the background music: a step sequencer feeding the synthesizer, running on its own thread. */
class MusicEngine {
    @Volatile var volume = 0.55f
    @Volatile var paused = true
    @Volatile var mode = "normal"        // "normal", "intro" or a boss key
    @Volatile var wave = 0
    @Volatile var inGame = false
    @Volatile private var running = false
    private var thread: Thread? = null

    private val ROOT = 146.83f
    private val SC = intArrayOf(0, 1, 5, 7, 8)
    private fun nf(deg: Int, oct: Int = 0) = ROOT * 2f.pow((SC[((deg % 5) + 5) % 5] + 12 * (floor(deg / 5f).toInt() + oct)) / 12f)
    private val bassLine = intArrayOf(0, R_, R_, 0, R_, 2, R_, R_, 0, R_, 3, R_, 2, R_, 1, R_)
    private var melody = IntArray(32) { R_ }
    private fun newPhrase() {
        var d = 5; val r = java.util.Random()
        for (i in 0 until 32) {
            if (i % 4 == 0 || r.nextFloat() < 0.38f) { d = (d + intArrayOf(-2, -1, -1, 0, 1, 1, 2)[r.nextInt(7)]).coerceIn(2, 11); melody[i] = d } else melody[i] = R_
        }
        melody[0] = 5; melody[28] = 4
    }

    fun start() {
        if (running) return; running = true; newPhrase()
        thread = Thread({ loop() }, "music").apply { isDaemon = true; start() }
    }
    fun stop() { running = false; try { thread?.join(500) } catch (e: Exception) {} }

    private fun loop() {
        val dev: AudioDevice = try { Gdx.audio.newAudioDevice(SR, true) } catch (e: Throwable) { Gdx.app.error("Music", "no audio device: $e"); return }
        val voices = ArrayList<Voice>(); val block = 1024; val mix = FloatArray(block); val out = ShortArray(block)
        var clock = 0L; var nextStep = 0L; var step = 0; var curMode = "normal"
        try {
            while (running) {
                if (paused) { Thread.sleep(25); continue }
                val m = mode
                if (m != curMode) { curMode = m; if (m != "normal" && m != "intro") { step = 0; nextStep = clock } }
                while (nextStep < clock + block) {
                    val delay = (nextStep - clock).coerceAtLeast(0).toInt() / SR.toFloat()
                    stepVoices(step, curMode) { v -> voices.add(Voice(v.delay + (delay * SR).toInt(), v.dur, v.vol, v.noise, v.wave, v.f0, v.f1, v.filt, v.q)) }
                    val bpm = when (curMode) { "intro" -> 72f; "normal" -> 96f + minOf(40, (if (inGame) wave else 0) * 4); else -> Themes.map[curMode]?.bpm ?: 120f }
                    nextStep += (SR * 60f / bpm / 4f).toLong(); step++
                    if (step % 128 == 0) newPhrase()
                }
                java.util.Arrays.fill(mix, 0f)
                val it = voices.iterator()
                while (it.hasNext()) { val v = it.next(); v.mix(mix, 0, block); if (v.done) it.remove() }
                val g = volume * 0.9f
                for (i in 0 until block) out[i] = (clamp(mix[i] * g, -1f, 1f) * 30000f).toInt().toShort()
                dev.writeSamples(out, 0, block); clock += block
            }
        } catch (e: InterruptedException) { } catch (e: Throwable) { Gdx.app.error("Music", e.toString()) }
        finally { try { dev.dispose() } catch (e: Throwable) {} }
    }

    private fun stepVoices(step: Int, mode: String, add: (Voice) -> Unit) {
        val s16 = step % 16; val s32 = step % 32
        if (mode == "intro") {
            if (step % 8 == 0) add(tone(52f, 0.45f, Wave.SINE, 0.5f, -15f)); if (step % 8 == 3) add(tone(52f, 0.3f, Wave.SINE, 0.3f, -15f))
            if (step % 32 == 0) add(noise(1.8f, 200f, 2500f, 0.14f, Filt.LOW)); return
        }
        Themes.map[mode]?.let { th ->
            if (s32 == 0) { add(tone(th.root / 2, 4.5f, th.padWave, 0.05f)); add(tone(th.root / 2 * 1.5f, 4.5f, Wave.SINE, 0.05f)) }
            if (th.kick.contains(s16)) { add(tone(th.kickF, 0.32f, Wave.SINE, 0.55f, -60f)); add(noise(0.08f, 700f, 150f, 0.2f, Filt.LOW)) }
            if (th.snare.contains(s16)) { add(noise(0.12f, 1800f, 500f, 0.2f)); add(tone(180f, 0.12f, Wave.TRI, 0.18f, -80f)) }
            if (th.hat > 0 && step % th.hat == 0) add(noise(0.04f, 8000f, 7000f, 0.05f, Filt.HIGH))
            val b = th.bass[s16]; if (b != R_) add(tone(th.note(b, -1), th.bassDur, th.bassWave, 0.11f, -5f))
            val m = th.lead[s32]; if (m != R_) { add(tone(th.note(m), th.leadDur, th.leadWave, th.leadVol)); if (th.sparkle) add(tone(th.note(m, 1), 0.2f, Wave.SINE, 0.04f)) }
            th.extra?.invoke(step, add); return
        }
        val w = if (inGame) wave else 0; val inten = if (inGame) minOf(1f, wave / 12f) else 0f
        if (step % 32 == 0) { add(tone(ROOT / 2, 4.2f, Wave.SAW, 0.05f)); add(tone(ROOT / 2 * 1.5f, 4.2f, Wave.SINE, 0.05f)) }
        if (inGame) {
            if (s16 == 0 || s16 == 8 || (w >= 6 && s16 == 10)) { add(tone(95f, 0.35f, Wave.SINE, if (s16 == 0) 0.55f else 0.4f, -60f)); add(noise(0.1f, 600f, 150f, 0.2f, Filt.LOW)) }
            if (w >= 3 && (s16 == 4 || s16 == 12)) { add(tone(140f, 0.2f, Wave.SINE, 0.25f, -60f)); add(noise(0.06f, 1500f, 400f, 0.12f)) }
            if (w >= 2 && step % 2 == 1) add(noise(0.04f, 7000f, 6000f, 0.05f + inten * 0.04f, Filt.HIGH))
            val b = bassLine[s16]; if (b != R_) add(tone(nf(b, -1), 0.28f, Wave.SAW, 0.1f, -5f))
            val m = melody[s32]; if (m != R_ && (w >= 4 || s32 < 16)) { add(tone(nf(m), 0.32f, Wave.TRI, 0.12f)); add(tone(nf(m) * 2, 0.15f, Wave.SINE, 0.04f)) }
        } else if (step % 8 == 0) { val m = melody[s32]; add(tone(nf(if (m == R_) 5 else m), 0.9f, Wave.TRI, 0.1f)) }
    }
}
