package com.splashpatrol.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import kotlin.math.sin

/** Accent colour for each tier: it changes as you reach new worlds, and turns gold on a super soak. */
private val ACCENTS = listOf(
    Color.valueOf("ff8a1f"), Color.valueOf("19d3ff"), Color.valueOf("ff3b30"), Color.valueOf("c45bff"),
)

private val DARK = Color.valueOf("1d2333")
private val METAL = Color.valueOf("8b97ad")
private val SHINE = Color.valueOf("dfe7f5")

class Blaster(private val shapes: ShapeRenderer) {
    private var cos = 0f
    private var sin = 1f
    private var back = 0f

    // Points are given as (along the barrel, sideways), measured from the nozzle pivot.
    private fun px(a: Float, s: Float) = NOZZLE_X + cos * (a - back) - sin * s
    private fun py(a: Float, s: Float) = NOZZLE_Y + sin * (a - back) + cos * s

    private fun quad(a1: Float, s1: Float, a2: Float, s2: Float, a3: Float, s3: Float, a4: Float, s4: Float) {
        shapes.triangle(px(a1, s1), py(a1, s1), px(a2, s2), py(a2, s2), px(a3, s3), py(a3, s3))
        shapes.triangle(px(a1, s1), py(a1, s1), px(a3, s3), py(a3, s3), px(a4, s4), py(a4, s4))
    }

    /** A block running from [from] to [to], [half] wide on each side of the line at [side]. */
    private fun bar(from: Float, to: Float, half: Float, color: Color, side: Float = 0f) {
        shapes.color = color
        quad(from, side - half, to, side - half, to, side + half, from, side + half)
    }

    private fun dot(a: Float, s: Float, r: Float) = shapes.circle(px(a, s), py(a, s), r, 20)

    fun draw(aimX: Float, aimY: Float, water: Float, tier: Int, soaking: Boolean, firing: Boolean, time: Float) {
        val angle = MathUtils.atan2(aimY - NOZZLE_Y, aimX - NOZZLE_X)
        cos = MathUtils.cos(angle)
        sin = MathUtils.sin(angle)
        back = if (firing) 5f + sin(time * 70f) * 4f else 0f
        val accent = if (soaking) Color.GOLD else ACCENTS[tier.coerceIn(0, ACCENTS.lastIndex)]
        val glow = accent.cpy()
        val pulse = 0.5f + 0.5f * sin(time * if (firing) 18f else 4f)

        // Shrunk around the pivot so the tank stays clear of the bottom of the screen.
        shapes.translate(NOZZLE_X, NOZZLE_Y, 0f)
        shapes.scale(0.75f, 0.75f, 1f)
        shapes.translate(-NOZZLE_X, -NOZZLE_Y, 0f)

        // Glow behind the whole thing.
        glow.a = 0.14f + 0.1f * pulse
        shapes.color = glow
        dot(-100f, 0f, 92f)
        dot(6f, 0f, 46f + 10f * pulse)

        // Swept-back fins.
        for (side in floatArrayOf(-1f, 1f)) {
            shapes.color = DARK
            quad(-52f, side * 40f, -112f, side * 92f, -154f, side * 92f, -122f, side * 40f)
            shapes.color = accent
            quad(-66f, side * 46f, -114f, side * 82f, -138f, side * 82f, -110f, side * 46f)
        }

        // Bottle tank with a rounded base.
        shapes.color = DARK
        dot(-168f, 0f, 50f)
        bar(-168f, -52f, 50f, DARK)
        shapes.color = SHINE
        dot(-166f, 0f, 43f)
        bar(-166f, -56f, 43f, SHINE)
        val level = (water / 100f).coerceIn(0f, 1f)
        if (level > 0f) {
            val top = -166f + 108f * level
            val liquid = Color.valueOf("178cf2")
            shapes.color = liquid
            dot(-166f, 0f, 37f)
            bar(-166f, top, 37f, liquid)
            // Sloshing surface and rising bubbles.
            val slosh = sin(time * 9f) * if (firing) 9f else 3f
            shapes.color = liquid
            quad(top, -37f, top + slosh, -37f, top - slosh, 37f, top, 37f)
            shapes.setColor(0.75f, 0.92f, 1f, 0.8f)
            for (i in 0 until 5) {
                val rise = (time * (0.5f + i * 0.13f) + i * 0.37f) % 1f
                val a = -175f + (top + 175f) * rise
                dot(a, -26f + i * 13f, 3f + i % 3)
            }
        }
        shapes.setColor(1f, 1f, 1f, 0.55f)
        quad(-170f, 22f, -64f, 22f, -64f, 32f, -170f, 32f)

        // Armour bands around the tank.
        for (a in floatArrayOf(-140f, -92f)) {
            bar(a, a + 13f, 52f, DARK)
            bar(a + 3f, a + 10f, 52f, accent)
        }

        // Pump collar, barrel with energy rings, and flared muzzle.
        bar(-56f, -30f, 38f, DARK)
        bar(-51f, -35f, 34f, METAL)
        bar(-30f, 22f, 24f, DARK)
        bar(-30f, 22f, 17f, METAL)
        bar(-30f, 22f, 4f, SHINE, 8f)
        for (i in 0 until 3) {
            val lit = if (firing && ((time * 14f).toInt() + i) % 3 == 0) Color.WHITE else accent
            bar(-24f + i * 16f, -16f + i * 16f, 28f, lit)
        }
        shapes.color = DARK
        quad(18f, -22f, 42f, -34f, 42f, 34f, 18f, 22f)
        shapes.color = accent
        quad(22f, -18f, 36f, -26f, 36f, 26f, 22f, 18f)

        // Twin side canisters.
        for (side in floatArrayOf(-1f, 1f)) {
            bar(-84f, -26f, 11f, DARK, side * 54f)
            bar(-80f, -30f, 7f, accent, side * 54f)
            shapes.color = SHINE
            dot(-26f, side * 54f, 7f)
        }

        // Muzzle splash.
        if (firing) {
            shapes.setColor(0.8f, 0.95f, 1f, 0.85f)
            dot(48f, 0f, 14f + 6f * pulse)
            for (i in -2..2) {
                val reach = 68f + 14f * sin(time * 40f + i * 2f)
                shapes.triangle(px(44f, i * 7f - 5f), py(44f, i * 7f - 5f), px(44f, i * 7f + 5f), py(44f, i * 7f + 5f),
                    px(reach, i * 17f), py(reach, i * 17f))
            }
        }
        shapes.identity()
    }
}
