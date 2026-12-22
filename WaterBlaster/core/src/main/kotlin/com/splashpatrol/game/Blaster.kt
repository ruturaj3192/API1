package com.splashpatrol.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import kotlin.math.sin

/** Accent for the Classic skin: it changes as you reach new worlds. */
private val TIERS = listOf("ff8a1f", "19d3ff", "ff3b30", "c45bff")

private val DARK = Color.valueOf("1d2333")
private val METAL = Color.valueOf("8b97ad")
private val SHINE = Color.valueOf("dfe7f5")

class Blaster(private val shapes: ShapeRenderer) {
    private var cos = 0f
    private var sin = 1f
    private var back = 0f

    private var cx = NOZZLE_X
    private var cy = NOZZLE_Y

    // Points are given as (along the barrel, sideways), measured from the nozzle pivot.
    private fun px(a: Float, s: Float) = cx + cos * (a - back) - sin * s
    private fun py(a: Float, s: Float) = cy + sin * (a - back) + cos * s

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

    fun draw(
        aimX: Float, aimY: Float, water: Float, tier: Int, soaking: Boolean, firing: Boolean, time: Float,
        skin: Skin, pouring: Float = 0f, x: Float = NOZZLE_X, y: Float = NOZZLE_Y, scale: Float = 0.75f,
    ) {
        cx = x
        cy = y
        val angle = MathUtils.atan2(aimY - y, aimX - x)
        cos = MathUtils.cos(angle)
        sin = MathUtils.sin(angle)
        back = if (firing) 5f + sin(time * 70f) * 4f else 0f
        val own = skin.accent.ifEmpty { TIERS[tier.coerceIn(0, TIERS.lastIndex)] }
        val accent = if (soaking) Color.GOLD else Color.valueOf(own)
        val glow = accent.cpy()
        val pulse = 0.5f + 0.5f * sin(time * if (firing) 18f else 4f)

        // Scaled around the pivot so the tank stays clear of the bottom of the screen.
        shapes.translate(x, y, 0f)
        shapes.scale(scale, scale, 1f)
        shapes.translate(-x, -y, 0f)

        if (skin.isCola) {
            drawCola(water, skin, firing, time, pulse)
        } else {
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
        val shell = Color.valueOf(skin.shell)
        shapes.color = shell
        dot(-166f, 0f, 43f)
        bar(-166f, -56f, 43f, shell)
        val level = (water / 100f).coerceIn(0f, 1f)
        if (level > 0f) {
            val top = -166f + 108f * level
            val liquid = Color.valueOf(skin.liquid)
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

        }

        if (pouring > 0f) drawCandies(1f - pouring / POUR_TIME)

        // Muzzle splash.
        if (firing) {
            val spray = Color.valueOf(skin.stream).lerp(Color.WHITE, 0.55f)
            shapes.setColor(spray.r, spray.g, spray.b, 0.85f)
            dot(48f, 0f, 14f + 6f * pulse)
            for (i in -2..2) {
                val reach = 68f + 14f * sin(time * 40f + i * 2f)
                shapes.triangle(px(44f, i * 7f - 5f), py(44f, i * 7f - 5f), px(44f, i * 7f + 5f), py(44f, i * 7f + 5f),
                    px(reach, i * 17f), py(reach, i * 17f))
            }
        }
        shapes.identity()
    }

    /** A curvy soda bottle with a plain red label; the lettering is added by the text pass. */
    private fun drawCola(water: Float, skin: Skin, firing: Boolean, time: Float, pulse: Float) {
        val red = Color.valueOf(skin.accent)
        val glass = Color.valueOf(skin.shell)
        val cola = Color.valueOf(skin.liquid)
        shapes.setColor(red.r, red.g, red.b, 0.14f + 0.1f * pulse)
        dot(-110f, 0f, 95f)

        // Outline then glass: round base, waist, shoulders and neck.
        for ((color, edge) in listOf(DARK to 7f, glass to 0f)) {
            shapes.color = color
            dot(-176f, 0f, 40f + edge)
            bar(-178f, -142f, 45f + edge, color)
            quad(-142f, -45f - edge, -112f, -35f - edge, -112f, 35f + edge, -142f, 45f + edge)
            quad(-112f, -35f - edge, -74f, -47f - edge, -74f, 47f + edge, -112f, 35f + edge)
            bar(-74f, -52f, 47f + edge, color)
            quad(-52f, -47f - edge, -6f, -17f - edge, -6f, 17f + edge, -52f, 47f + edge)
            bar(-6f, 24f, 17f + edge, color)
        }
        val level = (water / 100f).coerceIn(0f, 1f)
        if (level > 0f) {
            val top = -182f + 134f * level
            bar(-182f, top, 33f, cola)
            val slosh = sin(time * 9f) * if (firing) 8f else 3f
            quad(top, -33f, top + slosh, -33f, top - slosh, 33f, top, 33f)
            shapes.setColor(0.85f, 0.6f, 0.45f, 0.85f)
            for (i in 0 until 7) {
                val rise = (time * (0.6f + i * 0.11f) + i * 0.29f) % 1f
                dot(-185f + (top + 185f) * rise, -24f + i * 8f, 2f + i % 3)
            }
        }
        bar(-158f, -62f, 46f, red)
        bar(-154f, -150f, 46f, Color.WHITE)
        bar(-70f, -66f, 46f, Color.WHITE)
        shapes.setColor(1f, 1f, 1f, 0.5f)
        quad(-186f, 25f, -160f, 25f, -160f, 33f, -186f, 33f)
        bar(24f, 40f, 24f, DARK)
        bar(27f, 37f, 21f, red)
    }

    /** Mints tumbling in through the neck. [progress] runs from 0 to 1. */
    private fun drawCandies(progress: Float) {
        for (i in 0 until 6) {
            val fall = progress * 1.9f - i * 0.16f
            if (fall < 0f || fall > 1f) continue
            val a = 170f - 310f * fall
            val s = sin(i * 2.4f + fall * 9f) * 10f
            shapes.color = DARK
            dot(a, s, 17f)
            shapes.color = Color.WHITE
            dot(a, s, 14f)
            shapes.color = SHINE
            dot(a - 3f, s - 3f, 6f)
        }
    }
}
