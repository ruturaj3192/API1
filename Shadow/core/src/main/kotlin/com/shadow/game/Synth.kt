package com.shadow.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * A tiny software synthesizer (the native replacement for the web version's Web Audio code).
 * Everything is generated from oscillators and filtered noise, so the app needs no audio files.
 */
const val SR = 22050

enum class Wave { SINE, SQUARE, SAW, TRI }
enum class Filt { LOW, BAND, HIGH }

/** One sound: either a pitched tone with an optional pitch slide, or filtered noise with a filter sweep. */
class Voice(
    val delay: Int,            // samples until it starts
    val dur: Int,              // samples it lasts
    val vol: Float,
    val noise: Boolean,
    val wave: Wave = Wave.SINE, val f0: Float = 440f, val f1: Float = 440f,
    val filt: Filt = Filt.BAND, val q: Float = 1f,
) {
    var n = -delay
    private var phase = 0f
    // biquad state
    private var z1 = 0f; private var z2 = 0f
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f; private var a1 = 0f; private var a2 = 0f
    private val rnd = java.util.Random(31L * dur + f0.toInt())
    val done get() = n >= dur

    /** Adds this voice's next `len` samples into out[off until off+len]. */
    fun mix(out: FloatArray, off: Int, len: Int) {
        var i = 0
        while (i < len) {
            if (n < 0) { val skip = min(len - i, -n); n += skip; i += skip; continue }
            if (n >= dur) return
            val t = n.toFloat() / dur
            val freq = f0 * (f1 / f0).pow(t)
            val env = vol * (0.0001f / vol).pow(t) * min(1f, n / 44f)          // exponential decay + 2 ms attack (no clicks)
            val s: Float
            if (noise) {
                if (n % 32 == 0) setFilter(freq)
                val x = rnd.nextFloat() * 2f - 1f
                val y = b0 * x + z1
                z1 = b1 * x - a1 * y + z2; z2 = b2 * x - a2 * y
                s = y
            } else {
                phase += freq / SR; if (phase >= 1f) phase -= 1f
                s = when (wave) {
                    Wave.SINE -> sin(phase * 2f * PI.toFloat())
                    Wave.SQUARE -> if (phase < 0.5f) 1f else -1f
                    Wave.SAW -> phase * 2f - 1f
                    Wave.TRI -> 4f * abs(phase - 0.5f) - 1f
                }
            }
            out[off + i] += s * env
            n++; i++
        }
    }

    private fun setFilter(freq: Float) {
        val w0 = 2f * PI.toFloat() * clamp(freq, 40f, SR * 0.45f) / SR
        val cw = cos(w0); val alpha = sin(w0) / (2f * q); val a0 = 1f + alpha
        when (filt) {
            Filt.LOW -> { b0 = (1 - cw) / 2; b1 = 1 - cw; b2 = (1 - cw) / 2 }
            Filt.BAND -> { b0 = alpha; b1 = 0f; b2 = -alpha }
            Filt.HIGH -> { b0 = (1 + cw) / 2; b1 = -(1 + cw); b2 = (1 + cw) / 2 }
        }
        a1 = -2f * cw; a2 = 1f - alpha
        b0 /= a0; b1 /= a0; b2 /= a0; a1 /= a0; a2 /= a0
    }
}

/** Builders that mirror the helper names of the web version (tone / noise). */
object Sy {
    fun tone(freq: Float, dur: Float, wave: Wave = Wave.SQUARE, vol: Float = 0.06f, slide: Float = 0f, delay: Float = 0f) =
        Voice((delay * SR).toInt(), max(1, (dur * SR).toInt()), vol, false, wave, freq, max(25f, freq + slide))
    fun noise(dur: Float, f0: Float, f1: Float, vol: Float = 0.1f, filt: Filt = Filt.BAND, q: Float = 1f, delay: Float = 0f) =
        Voice((delay * SR).toInt(), max(1, (dur * SR).toInt()), vol, true, f0 = f0, f1 = max(40f, f1), filt = filt, q = q)

    /** Renders a list of voices to 16-bit PCM (used to pre-bake sound effects). */
    fun bake(vs: List<Voice>): ShortArray {
        val len = vs.maxOf { it.delay + it.dur } + SR / 20
        val buf = FloatArray(len)
        for (v in vs) v.mix(buf, 0, len)
        return ShortArray(len) { (clamp(buf[it] * 1.4f, -1f, 1f) * 32000f).toInt().toShort() }
    }

    fun wav(pcm: ShortArray): ByteArray {
        val bb = java.nio.ByteBuffer.allocate(44 + pcm.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt(36 + pcm.size * 2); bb.put("WAVE".toByteArray()); bb.put("fmt ".toByteArray())
        bb.putInt(16); bb.putShort(1); bb.putShort(1); bb.putInt(SR); bb.putInt(SR * 2); bb.putShort(2); bb.putShort(16)
        bb.put("data".toByteArray()); bb.putInt(pcm.size * 2); for (s in pcm) bb.putShort(s)
        return bb.array()
    }
}
