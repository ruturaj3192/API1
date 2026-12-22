package com.splashpatrol.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import kotlin.math.sin

/** Draws each boss. [r] is its size, so the same art serves the fight and the menu. */
class BossArt(private val shapes: ShapeRenderer) {
    fun draw(index: Int, x: Float, y: Float, r: Float, time: Float, wet: Boolean, angry: Boolean) {
        val wave = sin(time * 6f)
        fun paint(hex: String) { shapes.color = if (wet) Color.WHITE else Color.valueOf(hex) }
        fun circle(dx: Float, dy: Float, size: Float) = shapes.circle(x + dx * r, y + dy * r, size * r)
        fun box(dx: Float, dy: Float, w: Float, h: Float) = shapes.rect(x + dx * r, y + dy * r, w * r, h * r)
        fun tri(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float) =
            shapes.triangle(x + ax * r, y + ay * r, x + bx * r, y + by * r, x + cx * r, y + cy * r)
        fun line(ax: Float, ay: Float, bx: Float, by: Float, w: Float) =
            shapes.rectLine(x + ax * r, y + ay * r, x + bx * r, y + by * r, w * r)
        fun crown(dy: Float) {
            shapes.color = Color.GOLD
            box(-0.45f, dy, 0.9f, 0.18f)
            for (i in -1..1) tri(i * 0.3f - 0.15f, dy + 0.18f, i * 0.3f + 0.15f, dy + 0.18f, i * 0.3f, dy + 0.5f)
        }

        when (index) {
            0 -> {
                paint("e8421f")
                for (i in -2..2) tri(i * 0.4f - 0.3f, 0.3f, i * 0.4f + 0.3f, 0.3f, i * 0.45f + wave * 0.08f, 1.5f - 0.15f * MathUtils.clamp(i * i, 0, 4))
                circle(0f, 0f, 1f)
                paint("ffb824"); circle(0f, -0.2f, 0.65f)
                crown(0.75f)
            }
            1 -> {
                paint("3fae3a")
                circle(0f, 0f, 0.95f)
                box(-1.1f, -0.85f, 2.2f, 0.75f)
                for (i in 0 until 5) circle(-0.95f + i * 0.47f, -0.85f + sin(time * 4f + i) * 0.08f, 0.26f)
                paint("8ee06a"); circle(-0.45f, 0.45f, 0.2f)
                crown(0.82f)
            }
            2 -> {
                paint("eef6ff")
                circle(0f, -0.45f, 0.85f); circle(0f, 0.3f, 0.65f)
                circle(-1f, -0.1f + wave * 0.08f, 0.3f); circle(1f, -0.1f - wave * 0.08f, 0.3f)
                paint("2a3550"); box(-0.5f, 0.82f, 1f, 0.14f); box(-0.3f, 0.95f, 0.6f, 0.45f)
                paint("ff8a1f"); tri(-0.08f, 0.2f, 0.08f, 0.2f, 0f, -0.25f)
            }
            3 -> {
                paint("7d7468")
                box(-0.8f, -0.8f, 1.6f, 1.5f); box(-0.55f, 0.6f, 1.1f, 0.4f)
                box(-1.35f, -0.6f + wave * 0.1f, 0.5f, 0.7f); box(0.85f, -0.6f - wave * 0.1f, 0.5f, 0.7f)
                paint("5a5248")
                line(-0.8f, -0.3f, 0.1f, -0.6f, 0.08f); line(0.2f, -0.2f, 0.8f, -0.5f, 0.08f)
            }
            4 -> {
                paint("ffe23a")
                for (i in -1..1) {
                    val flash = if (((time * 5f).toInt() + i) % 2 == 0) 0f else 0.15f
                    tri(i * 0.55f - 0.12f, -0.4f, i * 0.55f + 0.18f, -0.4f, i * 0.55f - 0.15f, -1.25f - flash)
                }
                paint("5b647a")
                circle(0f, 0.15f, 0.8f); circle(-0.72f, -0.1f, 0.55f); circle(0.72f, -0.1f, 0.55f)
                box(-0.75f, -0.62f, 1.5f, 0.6f)
            }
            5 -> {
                paint("ffd9a0"); tri(-0.8f, 0.4f, -0.35f, 0.7f, -1.15f, 1.35f); tri(0.8f, 0.4f, 0.35f, 0.7f, 1.15f, 1.35f)
                paint("b3261e")
                circle(0f, 0.15f, 0.85f)
                box(-0.55f, -0.9f, 1.1f, 0.8f)
                for (side in intArrayOf(-1, 1)) tri(side * 0.75f, 0.1f, side * 0.75f, -0.45f, side * 1.4f, 0.1f + wave * 0.15f)
                paint("ff8c1a"); box(-0.45f, -0.72f - 0.1f * (wave + 1f), 0.9f, 0.2f + 0.1f * (wave + 1f))
                shapes.color = Color.WHITE
                for (i in 0 until 4) tri(-0.45f + i * 0.23f, -0.5f, -0.27f + i * 0.23f, -0.5f, -0.36f + i * 0.23f, -0.7f)
            }
            6 -> {
                paint("8b97ad")
                box(-0.85f, -0.75f, 1.7f, 1.5f); line(0f, 0.75f, 0f, 1.2f, 0.08f)
                box(-1.25f, -0.35f, 0.4f, 0.5f); box(0.85f, -0.35f, 0.4f, 0.5f)
                paint("2a3550"); box(-0.65f, -0.2f, 1.3f, 0.65f); box(-0.5f, -0.62f, 1f, 0.25f)
                shapes.color = if (wave > 0f) Color.RED else Color.ORANGE; circle(0f, 1.25f, 0.13f)
                paint("56f0d0")
                for (i in 0 until 5) box(-0.42f + i * 0.19f, -0.58f, 0.09f, 0.1f + 0.07f * (sin(time * 12f + i) + 1f))
            }
            else -> {
                paint("4d1f80")
                for (i in 0 until 8) {
                    val a = 180f + i * 26f - 2f
                    val bend = sin(time * 3f + i) * 14f
                    line(0f, 0f, MathUtils.cosDeg(a + bend) * 1.5f, MathUtils.sinDeg(a + bend) * 1.5f, 0.16f)
                }
                paint("7b2fbf"); circle(0f, 0f, 1f)
                shapes.color = Color.WHITE; circle(0f, 0.05f, 0.66f)
                paint("ff2d75"); circle(sin(time) * 0.15f, 0f, 0.34f)
                shapes.color = Color.BLACK; circle(sin(time) * 0.15f, 0f, 0.16f)
                return
            }
        }

        val eyeY = if (index == 2) 0.45f else 0.15f
        for (side in intArrayOf(-1, 1)) {
            shapes.color = Color.WHITE; circle(side * 0.3f, eyeY, 0.19f)
            shapes.color = if (angry) Color.RED else Color.BLACK; circle(side * 0.28f, eyeY - 0.03f, 0.1f)
            shapes.color = Color.BLACK
            line(side * 0.55f, eyeY + 0.32f, side * 0.1f, eyeY + 0.14f, 0.09f)
        }
    }
}
