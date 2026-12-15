package com.shadow.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.GL20
import kotlin.math.hypot

class ShadowGame : ApplicationAdapter() {
    private lateinit var settings: Settings; private lateinit var profile: Profile
    private val sfx = Sfx(); private val music = MusicEngine(); private val ctl = Controls()
    private lateinit var game: Game; private lateinit var scene: SceneRenderer; private lateinit var hud: Hud
    private val prefs by lazy { Gdx.app.getPreferences("shadow") }
    private var time = 0f; private var emaDt = 0.016f; private var slowFrames = 0; private var autoPerfDone = false
    private var debug: DebugBot? = null

    override fun create() {
        settings = Settings().also { it.load(prefs) }; profile = Profile().also { it.load(prefs) }
        if (Gdx.app.type == com.badlogic.gdx.Application.ApplicationType.Android && !prefs.contains("perf")) settings.perf = true       // phones start in performance mode
        Themes.init(); sfx.volume = settings.sfx; sfx.load(); music.volume = settings.music
        Shapes.init()
        game = Game(settings, profile, sfx, music, ctl) { profile.save(prefs); settings.save(prefs) }
        game.setMap(if (settings.map == "random") "bamboo" else settings.map)
        scene = SceneRenderer(game); hud = Hud(game, scene)
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = Touch()
        music.start(); music.paused = false
        if (!profile.storySeen && System.getenv("SHADOW_BOT") == null) { game.storyPage = 0; game.screen = "story" }      // first launch: tell the backstory
        debug = DebugBot.fromEnv(game)
        resize(Gdx.graphics.width, Gdx.graphics.height)
    }

    override fun resize(width: Int, height: Int) { if (width > 0 && height > 0) { scene.resize(width, height); hud.resize(width, height) } }
    override fun pause() { if (game.state == "play" && !game.paused && game.screen == null) game.togglePause(); music.paused = true; game.save() }
    override fun resume() { music.paused = false }

    override fun render() {
        val raw = Gdx.graphics.deltaTime.coerceAtMost(0.05f)
        emaDt += (raw - emaDt) * 0.05f
        if (game.state == "play" && !game.paused && game.screen == null && game.time > 4f && !settings.perf && !autoPerfDone) {      // slow device? switch to performance mode once
            if (emaDt > 0.034f && ++slowFrames > 180) { autoPerfDone = true; settings.perf = true; game.setMap(game.curMap, true); game.toast("Low frame rate — Performance mode turned on") } else if (emaDt <= 0.034f) slowFrames = maxOf(0, slowFrames - 1)
        }
        game.noParticles = settings.perf && game.parts.size > 120
        keyboardStick(); debug?.update(raw)
        if (game.slowT > 0f) game.slowT -= raw
        val dt = raw * (if (game.slowT > 0f) 0.3f else 1f) * game.tScale
        game.toasts.forEach { it.life -= raw }; game.toasts.removeAll { it.life <= 0f }
        time += raw
        music.mode = musicMode(); music.volume = settings.music
        if (game.state == "title") { game.time += raw }
        else if (!game.paused && game.screen == null) { if (game.hitStop > 0f) game.hitStop -= raw else game.update(dt) }
        scene.render(if (game.paused || game.screen != null) 0f else raw, time)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST); Gdx.gl.glEnable(GL20.GL_BLEND)
        hud.render(raw, time)
        debug?.afterRender()
    }

    private fun musicMode(): String {
        if (game.state != "play") return "normal"
        val b = game.enemies.firstOrNull { it.T.boss && !it.dead } ?: return "normal"
        return if (System.currentTimeMillis() < b.musicAt) "intro" else b.type
    }

    // desktop testing: WASD + J K L ...
    private val keys = HashSet<Int>(); private var keysWereDown = false
    private fun keyboardStick() {
        if (hud.joyId >= 0) return
        var x = 0f; var y = 0f
        if (keys.contains(Input.Keys.A)) x -= 1f; if (keys.contains(Input.Keys.D)) x += 1f; if (keys.contains(Input.Keys.W)) y += 1f; if (keys.contains(Input.Keys.S)) y -= 1f
        if (x != 0f || y != 0f || keysWereDown) { ctl.stickX = x; ctl.stickY = y }; keysWereDown = x != 0f || y != 0f
        if (keys.contains(Input.Keys.Q)) game.camYaw += 0.04f; if (keys.contains(Input.Keys.E)) game.camYaw -= 0.04f
    }

    override fun dispose() { music.stop(); sfx.dispose(); hud.dispose(); scene.dispose(); RigCache.clear(); game.save() }

    private inner class Touch : InputAdapter() {
        private val roles = HashMap<Int, String>(); private val lastX = HashMap<Int, Float>()
        private fun hitAt(d: FloatArray): UiHit? { for (i in hud.ui.indices.reversed()) { val b = hud.ui[i]; if (kotlin.math.abs(d[0] - b.x) <= b.w / 2 && kotlin.math.abs(d[1] - b.y) <= b.h / 2) return b }; return null }
        private var dragHit: UiHit? = null; private var dragPtr = -1
        override fun touchDown(sx: Int, sy: Int, pointer: Int, button: Int): Boolean {
            val d = hud.toDesign(sx.toFloat(), sy.toFloat())
            hitAt(d)?.let { if (it.drag != null) { dragHit = it; dragPtr = pointer; it.drag.invoke(d[0]) } else it.fn?.invoke(); return true }
            if (game.state == "title") return true
            if (game.state == "over") { if (game.overT > 0.6f) game.startRun(game.mode); return true }
            if (game.paused || game.screen != null) return true
            val b = hud.btnAt(d[0], d[1])
            if (b != null) { roles[pointer] = "btn:" + b.a; ctl.down(b.a); return true }
            if (hud.stickSide(d[0]) && hud.joyId < 0) { hud.joyId = pointer; hud.joyOx = d[0]; hud.joyOy = d[1]; hud.joyX = d[0]; hud.joyY = d[1]; ctl.stickActive = true; roles[pointer] = "stick"; return true }
            roles[pointer] = "cam"; lastX[pointer] = sx.toFloat(); ctl.camDrag = true; return true
        }
        override fun touchDragged(sx: Int, sy: Int, pointer: Int): Boolean {
            if (pointer == dragPtr) { dragHit?.drag?.invoke(hud.toDesign(sx.toFloat(), sy.toFloat())[0]); return true }
            when (roles[pointer]) {
                "stick" -> { val d = hud.toDesign(sx.toFloat(), sy.toFloat()); hud.joyX = d[0]; hud.joyY = d[1]
                    val dx = d[0] - hud.joyOx; val dy = d[1] - hud.joyOy; val m = hypot(dx, dy); if (m > 6f) { val k = minOf(1f, m / hud.JR) / m; ctl.stickX = dx * k; ctl.stickY = -dy * k } else { ctl.stickX = 0f; ctl.stickY = 0f } }
                "cam" -> { val lx = lastX[pointer] ?: sx.toFloat(); game.camYaw -= (sx - lx) / maxOf(1f, Gdx.graphics.density) * 0.006f * settings.cam; lastX[pointer] = sx.toFloat() }
            }
            return true
        }
        override fun touchUp(sx: Int, sy: Int, pointer: Int, button: Int): Boolean {
            if (pointer == dragPtr) { dragHit = null; dragPtr = -1; game.save() }
            val r = roles.remove(pointer) ?: return true; lastX.remove(pointer)
            if (r.startsWith("btn:")) ctl.up(r.substring(4))
            if (r == "stick") { hud.joyId = -1; ctl.stickX = 0f; ctl.stickY = 0f; ctl.stickActive = false }
            if (r == "cam") ctl.camDrag = roles.containsValue("cam")
            return true
        }
        private fun action(k: Int) = when (k) { Input.Keys.SPACE -> "jump"; Input.Keys.J -> "attack"; Input.Keys.K -> "dash"; Input.Keys.L -> "star"; Input.Keys.B -> "block"; Input.Keys.U -> "special"; Input.Keys.H -> "sneak"; Input.Keys.I -> "skill"; else -> null }
        override fun keyDown(k: Int): Boolean {
            keys.add(k)
            if (k == Input.Keys.BACK || k == Input.Keys.P || k == Input.Keys.ESCAPE) { if (game.state == "play") game.togglePause() else if (game.screen != null) game.screen = null }
            if (game.state == "title" && k == Input.Keys.ENTER) game.startRun("fight")
            if (game.state == "over" && game.overT > 0.6f) game.startRun(game.mode)
            action(k)?.let { ctl.down(it) }; return true
        }
        override fun keyUp(k: Int): Boolean { keys.remove(k); action(k)?.let { ctl.up(it) }; return true }
    }
}
