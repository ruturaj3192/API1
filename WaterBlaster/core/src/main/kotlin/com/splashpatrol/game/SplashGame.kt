package com.splashpatrol.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import kotlin.math.sin

/** [demo] plays by itself; the desktop build uses it to check the game on screen. */
class SplashGame(private val demo: Boolean = false) : ApplicationAdapter() {
    private enum class State { TITLE, PLAY, PAUSED, OVER }

    private lateinit var shapes: ShapeRenderer
    private lateinit var batch: SpriteBatch
    private lateinit var font: BitmapFont
    private val viewport = ExtendViewport(W, 1280f)
    private val touch = Vector2()
    private val layout = GlyphLayout()
    private var world = World()
    private var state = State.TITLE
    private var best = 0
    private var time = 0f
    private var overFor = 0f
    private var aimX = NOZZLE_X
    private var aimY = 700f

    override fun create() {
        shapes = ShapeRenderer()
        batch = SpriteBatch()
        font = BitmapFont()
        font.region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        font.setUseIntegerPositions(false)
        best = Gdx.app.getPreferences("splash-patrol").getInteger("best", 0)
        if (demo) state = State.PLAY
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun pause() {
        if (state == State.PLAY) state = State.PAUSED
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime.coerceAtMost(1f / 30f)
        time += dt
        viewport.apply()
        world.height = viewport.worldHeight
        update(dt)
        draw()
    }

    private fun update(dt: Float) {
        var firing = Gdx.input.isTouched
        if (firing) {
            viewport.unproject(touch.set(Gdx.input.x.toFloat(), Gdx.input.y.toFloat()))
            aimX = touch.x
            aimY = touch.y
        }
        if (demo) {
            val target = world.imps.minByOrNull { it.y }
            firing = target != null
            if (target != null) { aimX = target.x; aimY = target.y - target.speed * 0.15f }
        }
        when (state) {
            State.TITLE, State.PAUSED -> if (Gdx.input.justTouched()) state = State.PLAY
            State.OVER -> {
                overFor += dt
                if (overFor > 1f && Gdx.input.justTouched()) { world = World(); state = State.PLAY }
            }
            State.PLAY -> {
                world.update(dt, firing, aimX, aimY)
                if (world.over) {
                    state = State.OVER
                    overFor = 0f
                    if (world.score > best) {
                        best = world.score
                        Gdx.app.getPreferences("splash-patrol").putInteger("best", best).flush()
                    }
                }
            }
        }
    }

    private fun draw() {
        val h = viewport.worldHeight
        ScreenUtils.clear(0.62f, 0.84f, 0.96f, 1f)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.projectionMatrix = viewport.camera.combined
        shapes.begin(ShapeType.Filled)
        drawGarden()
        for (e in world.imps) drawImp(e)
        world.bubble?.let { b ->
            shapes.color = Color(1f, 0.85f, 0.2f, 0.9f)
            shapes.circle(b.x, b.y, 46f)
            shapes.color = Color(0.15f, 0.55f, 0.95f, 1f)
            shapes.circle(b.x, b.y - 8f, 20f)
            shapes.triangle(b.x - 17f, b.y + 2f, b.x + 17f, b.y + 2f, b.x, b.y + 32f)
        }
        shapes.setColor(0.1f, 0.5f, 0.95f, 0.85f)
        for (d in world.drops) shapes.circle(d.x, d.y, 8f, 10)
        for (p in world.puffs) {
            if (p.steam) shapes.setColor(1f, 1f, 1f, p.life * 2f) else shapes.setColor(0.2f, 0.6f, 1f, p.life * 2f)
            shapes.circle(p.x, p.y, 6f + p.life * 16f, 12)
        }
        drawBlaster()
        drawHud(h)
        if (state != State.PLAY) {
            shapes.setColor(0f, 0.1f, 0.25f, 0.65f)
            shapes.rect(-200f, 0f, W + 400f, h)
        }
        shapes.end()
        drawText(h)
    }

    private fun drawGarden() {
        shapes.setColor(0.36f, 0.66f, 0.3f, 1f)
        shapes.rect(-200f, 0f, W + 400f, GARDEN_Y)
        shapes.setColor(0.45f, 0.3f, 0.2f, 1f)
        shapes.rect(-200f, GARDEN_Y - 42f, W + 400f, 24f)
        val spots = floatArrayOf(70f, 180f, 540f, 650f, 260f)
        for (i in 0 until 5) {
            val x = spots[i]
            val alive = i < world.flowers
            val y = if (alive) 130f + sin(time * 2f + i) * 4f else 80f
            shapes.setColor(0.18f, 0.45f, 0.18f, 1f)
            shapes.rectLine(spots[i], GARDEN_Y - 42f, x, y, 8f)
            shapes.color = if (alive) Color(1f, 0.45f, 0.65f, 1f) else Color(0.3f, 0.25f, 0.22f, 1f)
            for (k in 0 until 5) {
                val a = k * 72f + 18f
                shapes.circle(x + MathUtils.cosDeg(a) * 18f, y + MathUtils.sinDeg(a) * 18f, 14f)
            }
            shapes.setColor(1f, 0.85f, 0.2f, 1f)
            shapes.circle(x, y, 12f)
        }
    }

    private fun drawImp(e: Imp) {
        val r = e.kind.radius
        val flicker = sin(time * 14f + e.phase) * r * 0.15f
        val wet = e.hit > 0f
        shapes.color = if (wet) Color.WHITE else Color(0.93f, 0.27f, 0.13f, 1f)
        shapes.triangle(e.x - r * 0.9f, e.y + r * 0.2f, e.x + r * 0.9f, e.y + r * 0.2f, e.x + flicker, e.y + r * 1.8f)
        shapes.triangle(e.x - r, e.y, e.x, e.y + r * 0.4f, e.x - r * 0.75f - flicker, e.y + r * 1.25f)
        shapes.triangle(e.x + r, e.y, e.x, e.y + r * 0.4f, e.x + r * 0.75f - flicker, e.y + r * 1.25f)
        shapes.circle(e.x, e.y, r)
        shapes.setColor(1f, 0.72f, 0.15f, 1f)
        shapes.circle(e.x, e.y - r * 0.2f, r * 0.65f)
        for (side in intArrayOf(-1, 1)) {
            shapes.color = Color.WHITE
            shapes.circle(e.x + side * r * 0.3f, e.y, r * 0.22f)
            shapes.color = Color.BLACK
            shapes.circle(e.x + side * r * 0.3f, e.y - r * 0.05f, r * 0.11f)
            shapes.rectLine(e.x + side * r * 0.55f, e.y + r * 0.38f, e.x + side * r * 0.1f, e.y + r * 0.2f, r * 0.09f)
        }
        if (e.kind == Kind.BLAZE) {
            shapes.color = Color.DARK_GRAY
            shapes.rect(e.x - r, e.y - r - 16f, r * 2, 9f)
            shapes.color = Color.ORANGE
            shapes.rect(e.x - r, e.y - r - 16f, r * 2 * (e.hp / e.kind.hp).coerceAtLeast(0f), 9f)
        }
    }

    /** A plastic bottle with a pump nozzle; the water level inside is the ammo gauge. */
    private fun drawBlaster() {
        val angle = MathUtils.atan2(aimY - NOZZLE_Y, aimX - NOZZLE_X) * MathUtils.radiansToDegrees
        val dx = MathUtils.cosDeg(angle)
        val dy = MathUtils.sinDeg(angle)
        fun part(from: Float, to: Float, width: Float) = shapes.rectLine(
            NOZZLE_X + dx * from, NOZZLE_Y + dy * from, NOZZLE_X + dx * to, NOZZLE_Y + dy * to, width,
        )
        shapes.setColor(0.85f, 0.95f, 1f, 1f)
        part(-170f, -46f, 86f)
        shapes.setColor(0.15f, 0.55f, 0.95f, 1f)
        part(-164f, -164f + 112f * world.water / 100f, 72f)
        shapes.color = Color.WHITE
        part(-46f, -22f, 44f)
        shapes.color = if (world.soak > 0f) Color.GOLD else Color.ORANGE
        part(-22f, 8f, 56f)
        part(8f, 30f, 22f)
    }

    private fun drawHud(h: Float) {
        shapes.setColor(0f, 0.15f, 0.3f, 0.5f)
        shapes.rect(160f, 22f, 400f, 26f)
        shapes.color = when {
            world.soak > 0f -> Color.GOLD
            world.dry -> Color.SCARLET
            else -> Color(0.25f, 0.7f, 1f, 1f)
        }
        val level = if (world.soak > 0f) world.soak / 7f else world.water / 100f
        shapes.rect(164f, 26f, 392f * level, 18f)
    }

    private fun drawText(h: Float) {
        batch.projectionMatrix = viewport.camera.combined
        batch.begin()
        text("SCORE ${world.score}   WAVE ${world.wave}", h - 60f, 2.8f)
        if (world.dry && world.soak <= 0f) text("Empty! Refilling...", 75f, 1.8f)
        when (state) {
            State.TITLE -> {
                text("SPLASH PATROL", h * 0.68f, 5f)
                text("Hold to squirt. Lift to refill.", h * 0.55f, 2.4f)
                text("Keep the fire imps off your flowers.", h * 0.50f, 2.4f)
                text("Squirt a gold bubble for a super soak!", h * 0.45f, 2.4f)
                text("Tap to play     Best: $best", h * 0.33f, 2.6f)
            }
            State.PAUSED -> text("Paused. Tap to resume", h * 0.55f, 3f)
            State.OVER -> {
                text("GARDEN SCORCHED!", h * 0.62f, 4f)
                text("Score ${world.score}     Best $best", h * 0.52f, 2.8f)
                text("Tap to play again", h * 0.40f, 2.6f)
            }
            State.PLAY -> if (world.banner > 0f) text("WAVE ${world.wave}", h * 0.6f, 5f)
        }
        batch.end()
    }

    private fun text(value: String, y: Float, scale: Float) {
        font.data.setScale(scale)
        layout.setText(font, value)
        val x = (W - layout.width) / 2
        font.setColor(0f, 0.1f, 0.25f, 0.8f)
        font.draw(batch, value, x + scale, y - scale)
        font.color = Color.WHITE
        font.draw(batch, value, x, y)
    }

    override fun dispose() {
        shapes.dispose()
        batch.dispose()
        font.dispose()
    }
}
