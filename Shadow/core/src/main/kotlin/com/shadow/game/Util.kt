package com.shadow.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

const val ARENA = 16f
val PIf = PI.toFloat()
val TAU = (PI * 2).toFloat()

fun clamp(v: Float, a: Float, b: Float) = max(a, min(b, v))
fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
fun ease(k: Float) = k * k * (3 - 2 * k)
fun angDiff(a: Float, b: Float): Float { var d = a - b; while (d > PIf) d -= TAU; while (d < -PIf) d += TAU; return d }
fun sign(v: Float) = if (v < 0) -1f else 1f
fun hyp(a: Float, b: Float) = kotlin.math.sqrt(a * a + b * b)

/** Random numbers. The daily challenge swaps in a seeded generator so everybody gets the same run. */
object Rand {
    private val plain = java.util.Random()
    var seeded: java.util.Random? = null
    fun f(): Float = (seeded ?: plain).nextFloat()
    fun range(a: Float, b: Float) = a + f() * (b - a)
    fun int(n: Int) = (f() * n).toInt().coerceIn(0, n - 1)
    fun <T> pick(l: List<T>) = l[int(l.size)]
    fun plainF(): Float = plain.nextFloat()
    fun plainRange(a: Float, b: Float) = a + plainF() * (b - a)
}
fun rnd(a: Float, b: Float) = Rand.plainRange(a, b)

fun hexToRgb(hex: Int): FloatArray = floatArrayOf(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f)
fun colorOf(hex: Int, a: Float = 1f) = com.badlogic.gdx.graphics.Color(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, a)
