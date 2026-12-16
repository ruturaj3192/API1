package com.shadow.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.utils.ScreenUtils
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Development-only helper used by the desktop test launcher: plays the game with a simple bot and saves screenshots,
 * so the real game code can be run and checked without a phone. Does nothing unless SHADOW_BOT is set.
 */
class DebugBot(private val g: Game, private val script: List<String>, private val outDir: String) {
    private var t = 0f; private var frame = 0; private var step = 0; private var wantShot: String? = null; private var done = false
    private var stepStart = 0f
    companion object {
        fun fromEnv(g: Game): DebugBot? { val s = System.getenv("SHADOW_BOT") ?: return null; return DebugBot(g, s.split(";"), System.getenv("SHADOW_OUT") ?: "/tmp") }
    }
    /** Script commands: xp:N  gems:N  buy:KEY/xp|gem  equip:KEY  screen:NAME  start:MODE  map:ID  wait:SECONDS  play:SECONDS  shot:NAME  quit  give:perks  spawn:TYPE  wave:N  kill  log */
    fun update(dt: Float) {
        t += dt; frame++
        if (done || step >= script.size) return
        val cmd = script[step]; val arg = cmd.substringAfter(":", "")
        when (cmd.substringBefore(":")) {
            "start" -> { g.startRun(arg); step++ }
            "map" -> { g.settings.map = arg; g.setMap(arg); step++ }
            "wait" -> { if (t - stepStart >= arg.toFloat()) { step++; stepStart = t } }
            "play" -> { bot(); if (t - stepStart >= arg.toFloat()) { step++; stepStart = t; g.ctl.stickX = 0f; g.ctl.stickY = 0f } }
            "shot" -> { wantShot = arg; step++ }
            "spawn" -> { g.trainSpawn(arg); step++ }
            "wave" -> { g.wave = arg.toInt() - 1; g.enemies.clear(); g.spawnQ.clear(); g.startWaveForTest(); step++ }
            "kill" -> { g.spawnQ.clear(); for (e in g.enemies.toList()) g.damageEnemy(e, 999f, 0f, 0f, 0f); step++ }
            "perks" -> { for (x in PERKS) g.p.perks[x.id] = 3; step++ }
            "tap" -> { g.ctl.down(arg); step++ }
            "release" -> { g.ctl.up(arg); step++ }
            "pick" -> { g.pickPerk(arg.toInt()); step++ }
            "ylog" -> { Gdx.app.log("BOT", "p=${g.p.x},${g.p.y},${g.p.z} ground=${g.p.ground}"); step++ }
            "log" -> { Gdx.app.log("BOT", "state=${g.state} wave=${g.wave} hp=${g.p.hp.toInt()} en=${g.p.energy.toInt()} gems=${g.profile.gems}/${g.gems.size} score=${g.score} enemies=${g.enemies.count { !it.dead }} tut=${g.tutStep} done=${g.tutComplete} screen=${g.screen} map=${g.curMap}"); step++ }
            "story" -> { g.goTitle(); g.storyPage = arg.toInt(); g.screen = "story"; step++ }
            "tutskip" -> { g.tutSkip(); step++ }
            "stick" -> { val a = arg.split(","); g.ctl.stickX = a[0].toFloat(); g.ctl.stickY = a[1].toFloat(); step++ }
            "cam" -> { g.camYaw += arg.toFloat(); step++ }
            "pause" -> { g.togglePause(); step++ }
            "energy" -> { g.p.energy = arg.toFloat(); step++ }
            "gems" -> { g.profile.gems = arg.toInt(); step++ }
            "shop" -> { g.goTitle(); g.screen = "shop"; step++ }
            "xp" -> { g.profile.xp = arg.toInt(); step++ }
            "title" -> { g.goTitle(); step++ }
            "die" -> { g.p.inv = 0f; g.hurtPlayer(9999f, g.p.x + 1f, g.p.z, hazard = true); step++ }
            "profile" -> { g.goTitle(); g.screen = "profile"; step++ }
            "xp" -> { g.profile.xp += arg.toInt(); step++ }
            "gems" -> { g.profile.gems += arg.toInt(); step++ }
            "buy" -> { val (k, how) = arg.split("/"); g.buySword(swordByKey(k)!!, how == "xp"); step++ }
            "pos" -> { val a = arg.split(","); g.p.x = a[0].toFloat(); g.p.z = a[1].toFloat(); g.p.y = 0f; step++ }
            "face" -> { g.p.face = arg.toFloat(); step++ }
            "gear" -> { val (k, how) = arg.split("/"); g.buyGear(GEARS.first { it.key == k }, how == "xp"); step++ }
            "tab" -> { g.forgeTab = arg.toInt(); g.forgePage = 0; step++ }
            "page" -> { g.forgePage = arg.toInt(); step++ }
            "equip" -> { g.equipSword(arg); step++ }
            "screen" -> { g.screen = arg.ifEmpty { null }; step++ }
            "quit" -> { done = true; Gdx.app.exit() }
        }
    }
    /** Walk toward the nearest enemy and attack; block when something winds up. */
    private fun bot() {
        if (g.state != "play" || g.screen != null) { if (g.screen == "perk") g.pickPerk(0); return }
        val e = g.nearestEnemy(60f) ?: run { g.ctl.stickX = 0f; g.ctl.stickY = 0f; return }
        val dx = e.x - g.p.x; val dz = e.z - g.p.z; val d = hypot(dx, dz)
        // move in world space toward the enemy: convert to the camera-relative stick
        val fx = -sin(g.camYaw); val fz = -cos(g.camYaw); val rx = cos(g.camYaw); val rz = -sin(g.camYaw)
        if (d > 2.4f) { g.ctl.stickX = (dx * rx + dz * rz) / d; g.ctl.stickY = (dx * fx + dz * fz) / d } else { g.ctl.stickX = 0f; g.ctl.stickY = 0f; g.ctl.down("attack"); g.ctl.up("attack") }
        if (frame % 90 == 0) { g.ctl.down("star"); g.ctl.up("star") }
        if (frame % 140 == 0) { g.ctl.down("dash"); g.ctl.up("dash") }
        if (g.p.meter >= 100f) { g.ctl.down("special"); g.ctl.up("special") }
    }
    fun afterRender() {
        val n = wantShot ?: return; wantShot = null
        val pm = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight)
        PixmapIO.writePNG(Gdx.files.absolute("$outDir/$n.png"), pm, 6, true); pm.dispose(); Gdx.app.log("BOT", "saved $n")
    }
}
