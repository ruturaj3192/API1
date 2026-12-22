package com.splashpatrol.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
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
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import kotlin.math.sin

/** [demo] names a screen that plays by itself; the desktop build uses it to check the game. */
class SplashGame(private val demo: String? = null) : ApplicationAdapter() {
    private enum class State { TITLE, PLAY, PAUSED, OVER, EXPLORE, BOSSES_MENU, BOSS, SKINS }

    private lateinit var shapes: ShapeRenderer
    private lateinit var batch: SpriteBatch
    private lateinit var font: BitmapFont
    private val viewport = ExtendViewport(W, 1280f)
    private val touch = Vector2()
    private val layout = GlyphLayout()
    private var world = World()
    private lateinit var adventure: Adventure
    private var saveTimer = 0f
    private lateinit var audio: Audio
    private lateinit var blaster: Blaster
    private var shooting = false
    private lateinit var bossArt: BossArt
    private var fight: BossFight? = null
    private var fightOver = 0f
    private var beaten = 0
    private var skinIndex = 0
    private lateinit var wallet: Wallet
    private var lastPrize = 0L
    private var seenSmashed = 0
    private var seenWave = 0
    private var seenBubble = false
    private var seenDry = false
    private var seenReady = false
    private var seenRage = false
    private lateinit var scene: Scene3D
    private val aim = Vector3()
    private val finger = Vector2()
    private var movePointer = -1
    private var lookPointer = -1
    private val moveStart = Vector2()
    private val moveNow = Vector2()
    private val lookLast = Vector2()
    private var fireHeld = false
    private val skin get() = SKINS[skinIndex]
    private val mentos = Mentos()
    private var seenHits = 0
    private var state = State.TITLE
    private var best = 0
    private var time = 0f
    private var overFor = 0f
    private var aimX = NOZZLE_X
    private var aimY = 700f

    override fun create() {
        shapes = ShapeRenderer()
        blaster = Blaster(shapes)
        bossArt = BossArt(shapes)
        scene = Scene3D()
        audio = Audio()
        audio.muted = Gdx.app.getPreferences("splash-patrol").getBoolean("muted", false)
        batch = SpriteBatch()
        font = BitmapFont()
        font.region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        font.setUseIntegerPositions(false)
        best = Gdx.app.getPreferences("splash-patrol").getInteger("best", 0)
        val saved = Gdx.app.getPreferences("splash-patrol")
        adventure = Adventure(saved.getLong("power", 0), saved.getInteger("opened", 0))
        beaten = saved.getInteger("beaten", 0).coerceIn(0, BOSSES.size)
        wallet = Wallet(saved.getLong("cash", 0), saved.getInteger("owned", (1 shl (beaten + 1)) - 1))
        skinIndex = saved.getInteger("skin", 0).coerceIn(0, SKINS.lastIndex)
        if (!wallet.owns(skinIndex)) skinIndex = 0
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        when {
            demo == "demo" -> state = State.EXPLORE
            demo == "skins" -> state = State.SKINS
            demo == "bosses" -> state = State.BOSSES_MENU
            demo?.startsWith("boss") == true -> startFight(demo.removePrefix("boss").toInt())
        }
    }

    private fun save() {
        Gdx.app.getPreferences("splash-patrol")
            .putLong("power", adventure.power)
            .putInteger("opened", adventure.opened)
            .putInteger("beaten", beaten)
            .putInteger("skin", skinIndex)
            .putLong("cash", wallet.cash)
            .putInteger("owned", wallet.owned)
            .flush()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun pause() {
        audio.spray(false)
        save()
        if (state == State.PLAY) state = State.PAUSED
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime.coerceAtMost(1f / 30f)
        time += dt
        viewport.apply()
        world.height = viewport.worldHeight
        fight?.height = viewport.worldHeight
        if (Gdx.input.isKeyJustPressed(Input.Keys.BACK)) goBack()
        update(dt)
        when (state) {
            State.EXPLORE -> drawAdventure()
            State.BOSS -> drawFight()
            State.BOSSES_MENU -> drawBossMenu()
            State.SKINS -> drawSkins()
            else -> draw()
        }
    }

    private fun update(dt: Float) {
        var firing = Gdx.input.isTouched
        if (firing) {
            viewport.unproject(touch.set(Gdx.input.x.toFloat(), Gdx.input.y.toFloat()))
            aimX = touch.x
            aimY = touch.y
        }
        var tapped = Gdx.input.justTouched()
        shooting = false
        if (firing && onSound()) {
            if (tapped) {
                audio.muted = !audio.muted
                Gdx.app.getPreferences("splash-patrol").putBoolean("muted", audio.muted).flush()
                audio.click()
            }
            firing = false
            tapped = false
        }
        when (state) {
            State.TITLE -> if (tapped) {
                val picked = (0..3).firstOrNull { aimY in button(it) } ?: return
                audio.click()
                when (picked) {
                    0 -> { resetPower(); state = State.EXPLORE }
                    1 -> state = State.BOSSES_MENU
                    2 -> startDefense()
                    else -> state = State.SKINS
                }
            }
            State.PAUSED -> if (tapped) { audio.click(); state = State.PLAY }
            State.OVER -> {
                overFor += dt
                if (overFor > 1f && tapped) startDefense()
            }
            State.PLAY -> {
                if (tapped && onMenu()) { goBack(); return }
                // With the cola bottle, the gold bubble drops Mentos in.
                if (skin.isCola && world.soak > 0f) pourMentos(free = true)
                if (mentosButton(tapped)) firing = false
                world.strength = strength()
                world.geyser = mentos.erupting > 0f
                world.update(dt, firing, aimX, aimY)
                charge(world.hits)
                shooting = world.geyser || firing && (world.soak > 0f || !world.dry)
                audio.play(world.sounds, dt)
                if (world.over) {
                    state = State.OVER
                    overFor = 0f
                    shooting = false
                    audio.gameOver()
                    lastPrize = world.score / 10L
                    wallet.earn(lastPrize)
                    save()
                    if (world.score > best) {
                        best = world.score
                        Gdx.app.getPreferences("splash-patrol").putInteger("best", best).flush()
                    }
                }
            }
            State.EXPLORE -> {
                if (tapped && onMenu()) { goBack(); return }
                explore(dt, tapped)
            }
            State.BOSSES_MENU -> if (tapped) {
                if (onMenu()) { goBack(); return }
                val picked = BOSSES.indices.firstOrNull { inCard(bossCard(it)) }
                if (picked != null && picked <= beaten) { audio.click(); startFight(picked) }
            }
            State.SKINS -> if (tapped) {
                if (onMenu()) { goBack(); return }
                val picked = SKINS.indices.firstOrNull { inCard(skinCard(it)) }
                if (picked != null) {
                    // Tap an owned skin to use it, or a priced one to buy and use it.
                    val bought = wallet.buy(picked)
                    if (wallet.owns(picked)) {
                        skinIndex = picked
                        audio.play(if (bought) Cue.BUY else Cue.CLICK)
                        save()
                    } else audio.locked()
                }
            }
            State.BOSS -> updateFight(dt, firing, tapped)
        }
        if (mentos.update(if (playing()) dt else 0f)) audio.geyserStart()
        audio.spray(shooting)
        cues()
    }

    /** Sounds for things that just changed, plus the right music for the screen. */
    private fun cues() {
        val f = fight
        val dry = when (state) {
            State.PLAY -> world.dry
            State.EXPLORE -> adventure.dry
            State.BOSS -> f?.dry == true
            else -> false
        }
        if (seenDry && !dry && playing()) audio.play(Cue.REFILL)
        seenDry = dry
        if (state == State.PLAY) {
            if (world.wave > seenWave) audio.play(Cue.WAVE)
            if (world.bubble != null && !seenBubble) audio.play(Cue.BUBBLE)
            seenWave = world.wave
            seenBubble = world.bubble != null
        }
        if (mentos.ready && !seenReady && playing()) audio.play(Cue.READY)
        seenReady = mentos.ready
        val rage = state == State.BOSS && f != null && f.enraged && !f.won
        if (rage && !seenRage) audio.play(Cue.RAGE)
        seenRage = rage
        audio.music(
            when (state) {
                State.TITLE, State.BOSSES_MENU, State.SKINS -> "menu"
                State.PLAY, State.EXPLORE -> "play"
                State.BOSS -> if (f == null || f.won || f.lost) null else "boss"
                State.PAUSED, State.OVER -> null
            },
        )
    }

    /** Left thumb walks, right thumb looks around, and the big button sprays. */
    private fun explore(dt: Float, tapped: Boolean) {
        val a = adventure
        val h = viewport.worldHeight
        var fire = false
        var moveSeen = false
        var lookSeen = false
        for (pointer in 0 until 5) {
            if (!Gdx.input.isTouched(pointer)) continue
            viewport.unproject(finger.set(Gdx.input.getX(pointer).toFloat(), Gdx.input.getY(pointer).toFloat()))
            val onFire = finger.dst(FIRE_X, FIRE_Y) < 110f
            val onMentos = skin.isCola && finger.dst(MENTOS_X, MENTOS_Y_3D) < 75f
            when {
                pointer == movePointer -> { moveNow.set(finger); moveSeen = true }
                pointer == lookPointer -> {
                    // Dragging the fire button aims while spraying.
                    a.yaw -= (finger.x - lookLast.x) * 0.0055f
                    a.pitch = (a.pitch + (finger.y - lookLast.y) * 0.004f).coerceIn(-0.6f, 0.6f)
                    lookLast.set(finger)
                    lookSeen = true
                    if (fireHeld) fire = true
                }
                onMentos -> pourMentos(free = false)
                finger.x < W / 2 && finger.y < h * 0.55f && !onFire -> {
                    movePointer = pointer
                    moveStart.set(finger)
                    moveNow.set(finger)
                    moveSeen = true
                }
                finger.y < h - 90f -> {
                    lookPointer = pointer
                    lookLast.set(finger)
                    lookSeen = true
                    fireHeld = onFire
                    if (onFire) fire = true
                }
            }
        }
        if (!moveSeen) movePointer = -1
        if (!lookSeen) { lookPointer = -1; fireHeld = false }

        var forward = 0f
        var right = 0f
        if (movePointer >= 0) {
            right = ((moveNow.x - moveStart.x) / 90f).coerceIn(-1f, 1f)
            forward = ((moveNow.y - moveStart.y) / 90f).coerceIn(-1f, 1f)
        }
        // Keyboard for trying the game on a computer.
        if (Gdx.input.isKeyPressed(Input.Keys.W)) forward = 1f
        if (Gdx.input.isKeyPressed(Input.Keys.S)) forward = -1f
        if (Gdx.input.isKeyPressed(Input.Keys.A)) right = -1f
        if (Gdx.input.isKeyPressed(Input.Keys.D)) right = 1f
        if (Gdx.input.isKeyPressed(Input.Keys.SPACE)) fire = true
        if (skin.isCola && Gdx.input.isKeyJustPressed(Input.Keys.M)) pourMentos(free = false)
        if (demo != null) {
            // Spray the far bullseye, then walk on.
            val b = a.bullseyes[2]
            if (time < 9f) {
                a.yaw = MathUtils.atan2(a.x - b.x, a.z - b.z) + 0.02f
                fire = true
            } else { a.yaw = 0f; forward = 1f; fire = !a.dry }
        }

        a.walk(dt, forward, right)
        scene.aimCamera(a, viewport.screenWidth.toFloat(), viewport.screenHeight.toFloat())
        scene.aimPoint(a, aim)
        val opened = a.opened
        a.strength = strength()
        a.geyser = mentos.erupting > 0f
        a.update(dt, fire, aim.x, aim.y, aim.z)
        charge(a.hits)
        // Cash for each crate smashed and a bigger payout for each wall, more in later worlds.
        wallet.earn((a.smashed - seenSmashed) * 5L * (a.area.coerceAtLeast(0) / AREAS_PER_PLACE + 1))
        seenSmashed = a.smashed
        if (a.opened > opened) wallet.earn(a.opened * 100L)
        shooting = a.geyser || fire && !a.dry
        audio.play(a.sounds, dt)
        saveTimer += dt
        if (saveTimer > 5f || a.opened != opened) { saveTimer = 0f; save() }
    }

    private fun updateFight(dt: Float, touching: Boolean, tapped: Boolean) {
        val f = fight ?: return
        var firing = touching
        if (tapped && onMenu()) { goBack(); return }
        if (f.won || f.lost) {
            fightOver += dt
            if (tapped && fightOver > 1.2f) {
                audio.click()
                if (f.lost) startFight(f.index) else { fight = null; state = State.BOSSES_MENU }
            }
            return
        }
        if (mentosButton(tapped)) firing = false
        if (demo != null) {
            val threat = f.shots.minByOrNull { it.y }
            firing = !f.dry
            aimX = threat?.x ?: f.x
            aimY = threat?.y ?: f.y
        }
        f.strength = strength()
        f.geyser = mentos.erupting > 0f
        f.update(dt, firing, aimX, aimY)
        charge(f.hits)
        shooting = f.geyser || firing && !f.dry
        audio.play(f.sounds, dt)
        if (f.won || f.lost) {
            fightOver = 0f
            shooting = false
            mentos.reset()
            if (f.lost) audio.gameOver()
            else {
                val first = f.index == beaten
                if (first) {
                    beaten++
                    adventure.reward(f.info.reward)
                }
                lastPrize = bossPrize(f.index, first)
                wallet.earn(lastPrize)
                save()
            }
        }
    }

    private fun startFight(index: Int) {
        resetPower()
        fight = BossFight(index, adventure.power).also { it.height = viewport.worldHeight }
        state = State.BOSS
    }

    private fun startDefense() {
        resetPower()
        seenWave = 0
        seenBubble = false
        world = World()
        state = State.PLAY
    }

    private fun resetPower() {
        mentos.reset()
        seenHits = 0
        adventure.hits = 0
    }

    private fun strength() = skin.strength * if (mentos.erupting > 0f) 2f else 1f

    /** Feeds new hits into the Mentos meter. */
    private fun charge(hits: Int) {
        if (skin.isCola) mentos.addHits(hits - seenHits)
        seenHits = hits
    }

    private fun pourMentos(free: Boolean) {
        if (mentos.pour(free)) audio.pour()
    }

    private fun mentosButton(tapped: Boolean): Boolean {
        if (!skin.isCola) return false
        if (demo != null && mentos.ready) pourMentos(free = false)
        val on = (aimX - MENTOS_X) * (aimX - MENTOS_X) + (aimY - MENTOS_Y) * (aimY - MENTOS_Y) < 70f * 70f
        if (!on || !Gdx.input.isTouched) return false
        if (tapped) pourMentos(free = false)
        return true
    }

    private fun playing() = state == State.PLAY || state == State.EXPLORE || state == State.BOSS

    private fun goBack() {
        audio.spray(false)
        audio.click()
        if (state == State.TITLE) { Gdx.app.exit(); return }
        if (state == State.EXPLORE) save()
        mentos.reset()
        state = if (state == State.BOSS) State.BOSSES_MENU else State.TITLE
        fight = null
    }

    private fun onSound() = aimX > W - 150f && aimY > viewport.worldHeight - 90f
    private fun onMenu() = aimX < 130f && aimY > viewport.worldHeight - 90f
    private fun onArrow(left: Boolean) =
        aimY in 300f..420f && if (left) aimX < 110f else aimX > W - 110f

    private fun button(i: Int): ClosedFloatingPointRange<Float> {
        val bottom = viewport.worldHeight * (0.56f - i * 0.11f)
        return bottom..bottom + 112f
    }

    // Menu cards are given as centre x, centre y.
    private fun bossCard(i: Int) = Vector2(190f + i % 2 * 340f, viewport.worldHeight - 300f - i / 2 * 235f)
    private fun skinCard(i: Int) = Vector2(130f + i % 3 * 230f, viewport.worldHeight - 330f - i / 3 * 290f)
    private fun inCard(c: Vector2) = kotlin.math.abs(aimX - c.x) < 110f && kotlin.math.abs(aimY - c.y) < 110f

    private fun drawAdventure() {
        val a = adventure
        val h = viewport.worldHeight
        scene.aimCamera(a, viewport.screenWidth.toFloat(), viewport.screenHeight.toFloat())
        scene.draw(a, skin, time, shooting, mentos.pouring)

        viewport.apply()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.projectionMatrix = viewport.camera.combined
        shapes.begin(ShapeType.Filled)
        shapes.setColor(0f, 0.08f, 0.18f, 0.5f)
        shapes.rect(-200f, h - 215f, W + 400f, 215f)
        // Crosshair where the camera is looking: the middle of the screen.
        shapes.setColor(1f, 1f, 1f, 0.9f)
        shapes.rect(W / 2 - 18f, h / 2 - 2f, 36f, 4f)
        shapes.rect(W / 2 - 2f, h / 2 - 18f, 4f, 36f)
        // Walking stick.
        val cx = if (movePointer >= 0) moveStart.x else 130f
        val cy = if (movePointer >= 0) moveStart.y else 190f
        shapes.setColor(1f, 1f, 1f, 0.2f)
        shapes.circle(cx, cy, 95f)
        shapes.setColor(1f, 1f, 1f, 0.6f)
        val knob = finger.set(0f, 0f)
        if (movePointer >= 0) knob.set(moveNow).sub(moveStart).limit(90f)
        shapes.circle(cx + knob.x, cy + knob.y, 40f)
        shapes.setColor(0.1f, 0.5f, 0.95f, if (shooting) 0.95f else 0.7f)
        shapes.circle(FIRE_X, FIRE_Y, 100f)
        drawBar(a.water / 100f, if (a.dry) Color.SCARLET else Color(0.25f, 0.7f, 1f, 1f), 26f)
        if (a.wall >= 0) drawBar(
            (a.power.toFloat() / a.need).coerceAtMost(1f),
            if (a.strongEnough) Color.LIME else Color.GOLD, h - 205f,
        )
        drawMentosButton(MENTOS_Y_3D)
        shapes.end()

        batch.projectionMatrix = viewport.camera.combined
        batch.begin()
        menuText(h)
        soundText(h)
        val area = a.area
        val title = if (area < 0) "TRAINING YARD"
        else "${PLACES[area / AREAS_PER_PLACE].name}: ${PLACES[area / AREAS_PER_PLACE].areas[area % AREAS_PER_PLACE]}"
        text(title, h - 30f, 1.9f)
        text("POWER ${a.power}", h - 75f, 3f)
        val gate = a.wall >= 0 && a.wall % AREAS_PER_PLACE == AREAS_PER_PLACE - 1
        val wallName = if (gate) "world gate" else "wall"
        text(
            when {
                a.wall < 0 -> "Every wall is broken"
                a.strongEnough -> "Walk ahead and blast the $wallName!"
                else -> "Next $wallName needs ${a.need}"
            },
            h - 130f, 1.7f,
        )
        val extra = if (area < 0) "   Target score ${a.trainingScore}" else ""
        text("Cash $${wallet.cash}$extra", h - 230f, 1.6f)
        if (a.messageTime > 0f) text(a.message, h * 0.66f, 2.4f)
        if (a.dry) text("Empty! Refilling...", 75f, 1.8f)
        cardText("SPRAY", FIRE_X, FIRE_Y + 14f, 2.2f)
        cardText("MOVE", 130f, 80f, 1.4f)
        mentosText(MENTOS_Y_3D)
        batch.end()
    }

    private fun drawBottle(water: Float, tier: Int, soaking: Boolean) {
        blaster.draw(aimX, aimY, water, tier, soaking, shooting, time, skin, mentos.pouring)
    }

    /** The lettering on the cola label, turned to lie along the bottle. */
    private fun bottleLabel(
        x: Float = NOZZLE_X, y: Float = NOZZLE_Y, scale: Float = 0.75f,
        angle: Float = MathUtils.atan2(aimY - NOZZLE_Y, aimX - NOZZLE_X) * MathUtils.radiansToDegrees,
        cola: Boolean = skin.isCola,
    ) {
        if (!cola) return
        batch.transformMatrix.idt().translate(x, y, 0f).rotate(0f, 0f, 1f, angle).scale(scale, scale, 1f)
        batch.transformMatrix = batch.transformMatrix
        font.data.setScale(1.35f)
        font.color = Color.WHITE
        layout.setText(font, "Coca-Cola")
        font.draw(batch, layout, -110f - layout.width / 2, layout.height / 2)
        batch.transformMatrix = batch.transformMatrix.idt()
    }

    private fun drawMentosButton(y: Float = MENTOS_Y) {
        if (!skin.isCola) return
        shapes.setColor(0f, 0.1f, 0.2f, 0.7f)
        shapes.circle(MENTOS_X, MENTOS_Y, 66f)
        shapes.color = if (mentos.ready) Color.valueOf("e41e26") else Color.GRAY
        shapes.circle(MENTOS_X, MENTOS_Y, 56f + if (mentos.ready) sin(time * 8f) * 5f else 0f)
        shapes.color = Color.WHITE
        shapes.circle(MENTOS_X, y + 12f, 20f)
        shapes.setColor(0f, 0f, 0f, 0.5f)
        shapes.rect(MENTOS_X - 55f, y - 90f, 110f, 14f)
        shapes.color = Color.WHITE
        val level = if (mentos.erupting > 0f) mentos.erupting / GEYSER_TIME else mentos.charge
        shapes.rect(MENTOS_X - 55f, y - 90f, 110f * level, 14f)
    }

    private fun mentosText(y: Float = MENTOS_Y) {
        if (!skin.isCola || !playing()) return
        font.data.setScale(1.4f)
        font.color = Color.WHITE
        font.draw(batch, "MENTOS", MENTOS_X - 40f, y - 18f)
    }

    private fun drawFight() {
        val f = fight ?: return
        val h = viewport.worldHeight
        ScreenUtils.clear(Color.valueOf(BOSS_SKIES[f.index]))
        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.projectionMatrix = viewport.camera.combined
        shapes.begin(ShapeType.Filled)
        shapes.setColor(0f, 0f, 0f, 0.35f)
        shapes.rect(-200f, 0f, W + 400f, GARDEN_Y)
        if (!f.won) bossArt.draw(f.index, f.x, f.y, f.info.radius, time, f.hit > 0f && (time * 14f).toInt() % 3 == 0, f.enraged)
        for (s in f.shots) {
            shapes.setColor(1f, 0.35f, 0.1f, 0.6f)
            shapes.circle(s.x, s.y, SHOT_RADIUS + sin(time * 20f) * 4f)
            shapes.setColor(1f, 0.85f, 0.2f, 1f)
            shapes.circle(s.x, s.y, SHOT_RADIUS * 0.6f)
        }
        for (d in f.drops) drawDrop(d, 9f)
        for (p in f.puffs) {
            if (p.steam) shapes.setColor(1f, 0.85f, 0.5f, p.life * 2f) else shapes.setColor(1f, 1f, 1f, p.life * 3f)
            shapes.circle(p.x, p.y, 5f + p.life * 14f, 10)
        }
        drawBottle(f.water, 0, false)
        drawBar(f.water / 100f, if (f.dry) Color.SCARLET else Color(0.25f, 0.7f, 1f, 1f), 26f)
        drawBar((f.hp / f.info.hp).coerceAtLeast(0f), if (f.enraged) Color.SCARLET else Color.LIME, h - 150f)
        shapes.color = Color.SCARLET
        for (i in 0 until f.hearts) {
            val x = 50f + i * 58f
            shapes.circle(x - 11f, 352f, 14f)
            shapes.circle(x + 11f, 352f, 14f)
            shapes.triangle(x - 24f, 347f, x + 24f, 347f, x, 318f)
        }
        drawMentosButton()
        if (f.won || f.lost) {
            shapes.setColor(0f, 0.05f, 0.15f, 0.7f)
            shapes.rect(-200f, 0f, W + 400f, h)
        }
        shapes.end()

        batch.projectionMatrix = viewport.camera.combined
        batch.begin()
        if (!f.won && !f.lost) { bottleLabel(); mentosText() }
        menuText(h)
        soundText(h)
        text(f.info.name, h - 80f, 3f)
        if (f.age < 2f) text("BOSS ${f.index + 1}: ${f.info.name}!", h * 0.42f, 3f)
        if (f.dry) text("Empty! Refilling...", 75f, 1.8f)
        if (f.won) {
            text("YOU BEAT ${f.info.name.uppercase()}!", h * 0.62f, 3.4f)
            text("You got $$lastPrize", h * 0.52f, 2.8f)
            text("Tap to continue", h * 0.40f, 2.4f)
        }
        if (f.lost) {
            text("SOAKED OUT!", h * 0.6f, 4f)
            text("Tap to try again", h * 0.45f, 2.6f)
        }
        batch.end()
    }

    private fun drawBossMenu() {
        val h = viewport.worldHeight
        startMenu()
        for (i in BOSSES.indices) {
            val c = bossCard(i)
            if (i < beaten) shapes.color = Color.valueOf("2f7d4f") else shapes.color = Color.valueOf(if (i == beaten) "2a63a8" else "333a4d")
            shapes.rect(c.x - 150f, c.y - 110f, 300f, 220f)
            if (i <= beaten) bossArt.draw(i, c.x, c.y + 8f, 52f, time, false, false)
        }
        shapes.end()
        batch.begin()
        menuText(h)
        soundText(h)
        text("BOSS BATTLES", h - 80f, 3.4f)
        for (i in BOSSES.indices) {
            val c = bossCard(i)
            cardText(if (i <= beaten) BOSSES[i].name else "LOCKED", c.x, c.y - 72f, 1.8f)
            if (i < beaten) cardText("BEATEN", c.x, c.y + 100f, 1.4f)
        }
        batch.end()
    }

    private fun drawSkins() {
        val h = viewport.worldHeight
        startMenu()
        for (i in SKINS.indices) {
            val c = skinCard(i)
            shapes.color = if (i == skinIndex) Color.GOLD else Color.valueOf("333a4d")
            shapes.rect(c.x - 108f, c.y - 135f, 216f, 270f)
            shapes.color = Color.valueOf(if (i <= beaten) "2a4a78" else "20242f")
            shapes.rect(c.x - 100f, c.y - 127f, 200f, 254f)
            blaster.draw(c.x, h, 100f, 0, false, false, time, SKINS[i], 0f, c.x, c.y + 82f, 0.62f)
        }
        shapes.end()
        batch.begin()
        menuText(h)
        soundText(h)
        text("BOTTLE SKINS", h - 80f, 3.4f)
        text("Cash $${wallet.cash}  (pretend money)", h - 140f, 1.8f)
        for (i in SKINS.indices) {
            val c = skinCard(i)
            bottleLabel(c.x, c.y + 82f, 0.62f, 90f, SKINS[i].isCola)
            cardText(SKINS[i].name, c.x, c.y - 62f, 1.6f)
            cardText("x${SKINS[i].strength} damage", c.x, c.y - 86f, 1.2f)
            val tag = when {
                i == skinIndex -> "IN USE"
                wallet.owns(i) -> "OWNED"
                else -> "$${SKINS[i].price}"
            }
            cardText(tag, c.x, c.y - 106f, 1.4f)
        }
        batch.end()
    }

    private fun startMenu() {
        ScreenUtils.clear(0.07f, 0.1f, 0.2f, 1f)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.projectionMatrix = viewport.camera.combined
        batch.projectionMatrix = viewport.camera.combined
        shapes.begin(ShapeType.Filled)
    }

    private fun cardText(value: String, centre: Float, y: Float, scale: Float) {
        font.data.setScale(scale)
        font.color = Color.WHITE
        layout.setText(font, value)
        font.draw(batch, layout, centre - layout.width / 2, y)
    }

    private fun drawBar(level: Float, color: Color, y: Float) {
        shapes.setColor(0f, 0.15f, 0.3f, 0.5f)
        shapes.rect(160f, y - 4f, 400f, 26f)
        shapes.color = color
        shapes.rect(164f, y, 392f * level, 18f)
    }

    private fun soundText(h: Float) {
        font.data.setScale(1.5f)
        font.color = Color.WHITE
        font.draw(batch, if (audio.muted) "SOUND OFF" else "SOUND ON", W - 138f, h - 27f)
    }

    private fun menuText(h: Float) {
        font.data.setScale(1.8f)
        font.color = Color.WHITE
        font.draw(batch, "< MENU", 20f, h - 25f)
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
        for (d in world.drops) drawDrop(d, 8f)
        for (p in world.puffs) {
            if (p.steam) shapes.setColor(1f, 1f, 1f, p.life * 2f) else shapes.setColor(0.2f, 0.6f, 1f, p.life * 2f)
            shapes.circle(p.x, p.y, 6f + p.life * 16f, 12)
        }
        drawBottle(world.water, 0, world.soak > 0f)
        drawHud(h)
        if (state == State.PLAY) drawMentosButton()
        if (state != State.PLAY) {
            shapes.setColor(0f, 0.1f, 0.25f, 0.65f)
            shapes.rect(-200f, 0f, W + 400f, h)
        }
        if (state == State.TITLE) {
            shapes.setColor(0.15f, 0.55f, 0.95f, 1f)
            for (i in 0..3) shapes.rect(100f, button(i).start, W - 200f, 112f)
        }
        shapes.end()
        drawText(h)
    }

    private fun drawDrop(d: Drop, size: Float) {
        val stream = Color.valueOf(skin.stream)
        shapes.setColor(stream.r, stream.g, stream.b, 0.45f)
        shapes.rectLine(d.x - d.vx * 0.022f, d.y - d.vy * 0.022f, d.x, d.y, size * 1.3f)
        shapes.setColor(stream.r, stream.g, stream.b, 0.95f)
        shapes.circle(d.x, d.y, size, 12)
        shapes.setColor(0.85f, 0.96f, 1f, 0.9f)
        shapes.circle(d.x - size * 0.3f, d.y + size * 0.3f, size * 0.35f, 8)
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
        if (state != State.TITLE) {
            bottleLabel()
            mentosText()
            text("SCORE ${world.score}   WAVE ${world.wave}", h - 90f, 2.8f)
            if (state == State.PLAY) menuText(h)
        }
        soundText(h)
        if (world.dry && world.soak <= 0f) text("Empty! Refilling...", 75f, 1.8f)
        when (state) {
            State.TITLE -> {
                text("SPLASH PATROL", h * 0.82f, 5f)
                text("Hold to squirt. Lift to refill.", h * 0.74f, 2.4f)
                val titles = listOf("3D WORLD", "BOSS BATTLES", "GARDEN DEFENSE", "BOTTLE SKINS")
                val notes = listOf("Power ${adventure.power}", "Beaten $beaten of ${BOSSES.size}", "Best $best", "${skin.name}  |  $${wallet.cash}")
                for (i in 0..3) {
                    text(titles[i], button(i).start + 90f, 2.8f)
                    text(notes[i], button(i).start + 38f, 1.8f)
                }
            }
            State.EXPLORE, State.BOSS, State.BOSSES_MENU, State.SKINS -> Unit
            State.PAUSED -> text("Paused. Tap to resume", h * 0.55f, 3f)
            State.OVER -> {
                text("GARDEN SCORCHED!", h * 0.62f, 4f)
                text("Score ${world.score}     Best $best", h * 0.52f, 2.8f)
                text("You got $$lastPrize", h * 0.46f, 2.4f)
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
        audio.dispose()
        scene.dispose()
    }
}

private const val MENTOS_X = W - 80f
private const val MENTOS_Y = 170f
private const val MENTOS_Y_3D = 390f
private const val FIRE_X = W - 130f
private const val FIRE_Y = 190f

private val BOSS_SKIES = listOf("5a2b26", "1f4a3a", "7fa6d6", "5b4a3a", "2c3350", "4a1414", "33405c", "150a2e")
