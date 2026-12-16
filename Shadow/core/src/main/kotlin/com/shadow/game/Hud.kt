package com.shadow.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.math.Vector3
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

const val LW = 900f; const val LH = 600f

class UiHit(val x: Float, val y: Float, val w: Float, val h: Float, val fn: (() -> Unit)?, val drag: ((Float) -> Unit)?)

class TouchBtn(val a: String, val ex: Float, val ey: Float, val r: Float, val t: String)
val TOUCH_BTNS = listOf(
    TouchBtn("attack", 88f, 88f, 54f, "SLASH"), TouchBtn("jump", 70f, 205f, 36f, "JUMP"), TouchBtn("dash", 195f, 62f, 36f, "DASH"), TouchBtn("skill", 205f, 158f, 34f, "SKILL"),
    TouchBtn("star", 312f, 72f, 30f, "STAR"), TouchBtn("block", 308f, 168f, 32f, "BLOCK"), TouchBtn("special", 190f, 240f, 30f, "SHADOW"), TouchBtn("sneak", 310f, 250f, 28f, "SNEAK"),
)

/** All 2D drawing: HUD, menus and the on-screen controls, in a 900x600 "design space" like the web version. */
class Hud(val g: Game, val scene: SceneRenderer) {
    val sb = SpriteBatch(); private val cam = OrthographicCamera()
    private lateinit var font: BitmapFont; private val layout = GlyphLayout()
    private lateinit var pxR: TextureRegion; private lateinit var glowT: Texture; private lateinit var px: Texture; private lateinit var circ: Texture; private lateinit var ringT: Texture
    var scale = 1f; var offX = 0f; var offY = 0f; var EL = 0f; var ER = LW; var ET = 0f; var EB = LH; var CX = LW / 2; var hudK = 1f; var bsc = 1f; var JR = 50f
    val ui = ArrayList<UiHit>()
    // joystick (design-space coordinates)
    var joyOx = 0f; var joyOy = 0f; var joyX = 0f; var joyY = 0f; var joyId = -1
    private val tmp = Vector3()
    private var pw = 1; private var ph = 1

    init {
        val gen = FreeTypeFontGenerator(Gdx.files.internal("font/Inter-Bold.otf"))
        val par = FreeTypeFontGenerator.FreeTypeFontParameter().apply { size = 72; flip = true; minFilter = Texture.TextureFilter.Linear; magFilter = Texture.TextureFilter.Linear; characters = FreeTypeFontGenerator.DEFAULT_CHARS + "←→↑↓★☆♪×—·►◄‖⛶◆" }
        font = gen.generateFont(par); gen.dispose(); font.setUseIntegerPositions(false)
        val pm = Pixmap(2, 2, Pixmap.Format.RGBA8888); pm.setColor(Color.WHITE); pm.fill(); px = Texture(pm).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }; pm.dispose()
        pxR = TextureRegion(px)
        val gp = Pixmap(128, 128, Pixmap.Format.RGBA8888); for (r in 62 downTo 1) { val k = 1f - r / 62f; gp.setColor(1f, 1f, 1f, (k * k).coerceIn(0.02f, 1f)); gp.fillCircle(64, 64, r) }; glowT = Texture(gp).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }; gp.dispose()
        val c = Pixmap(128, 128, Pixmap.Format.RGBA8888); c.setColor(Color.WHITE); c.fillCircle(64, 64, 62); circ = Texture(c).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }; c.dispose()
        val rp = Pixmap(128, 128, Pixmap.Format.RGBA8888); rp.setColor(Color.WHITE); for (i in 0 until 8) rp.drawCircle(64, 64, 62 - i); ringT = Texture(rp).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }; rp.dispose()
    }

    fun resize(w: Int, h: Int) {
        pw = w; ph = h; scale = min(w / LW, h / LH); offX = (w - LW * scale) / 2; offY = (h - LH * scale) / 2
        val dens = max(1f, Gdx.graphics.density); val cs = scale / dens
        EL = -offX / scale; ER = (w - offX) / scale; ET = -offY / scale; EB = (h - offY) / scale; CX = (EL + ER) / 2
        hudK = (0.9f / cs).coerceIn(1f, 1.5f); bsc = (0.95f / cs).coerceIn(1f, 1.3f); JR = 50f * bsc
        cam.setToOrtho(true, w / scale, h / scale); cam.position.set(w / scale / 2 - offX / scale, h / scale / 2 - offY / scale, 0f); cam.update()
    }
    fun toDesign(sx: Float, sy: Float) = floatArrayOf((sx - offX) / scale, (sy - offY) / scale)

    // ----- primitives -----
    private fun c(hex: Int, a: Float = 1f) = sb.setColor(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, a)
    fun rect(x: Float, y: Float, w: Float, h: Float, hex: Int, a: Float = 1f) { c(hex, a); sb.draw(px, x, y, w, h) }
    fun frame(x: Float, y: Float, w: Float, h: Float, hex: Int, t: Float = 2f, a: Float = 1f) { c(hex, a); sb.draw(px, x, y, w, t); sb.draw(px, x, y + h - t, w, t); sb.draw(px, x, y, t, h); sb.draw(px, x + w - t, y, t, h) }
    fun disc(cx: Float, cy: Float, r: Float, hex: Int, a: Float = 1f) { c(hex, a); sb.draw(circ, cx - r, cy - r, r * 2, r * 2) }
    fun ring(cx: Float, cy: Float, r: Float, hex: Int, a: Float = 1f) { c(hex, a); sb.draw(ringT, cx - r, cy - r, r * 2, r * 2) }
    fun bar(x: Float, y: Float, w: Float, h: Float, frac: Float, hex: Int) { rect(x, y, w, h, 0, 0.6f); rect(x, y, w * clamp(frac, 0f, 1f), h, hex); frame(x, y, w, h, 0xffffff, 1f, 0.3f) }
    /** align: -1 left, 0 centre, 1 right. y is the text baseline. */
    fun text(t: String, x: Float, y: Float, size: Float, hex: Int = 0xffffff, align: Int = 0, a: Float = 1f) {
        val s = size / 72f; font.data.setScale(s); font.setColor(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, a)
        layout.setText(font, t); val w = layout.width
        val tx = if (align < 0) x else if (align == 0) x - w / 2 else x - w; val ty = y - font.capHeight * 1.0f
        val o = maxOf(1f, size / 22f); font.setColor(0f, 0f, 0f, a * 0.55f); font.draw(sb, t, tx + o, ty - o)        // soft drop shadow keeps text readable on snow and sky
        font.setColor(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, a); font.draw(sb, t, tx, ty)
    }
    /** A line of a given thickness (design units). */
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, hex: Int, a: Float) {
        val dx = x2 - x1; val dy = y2 - y1; val len = kotlin.math.sqrt(dx * dx + dy * dy); if (len < 0.01f) return
        c(hex, a); sb.draw(pxR, x1, y1 - w / 2, 0f, w / 2, len, w, 1f, 1f, Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat())
    }
    private fun glow(x: Float, y: Float, r: Float, hex: Int, a: Float) { c(hex, a); sb.draw(glowT, x - r, y - r, r * 2, r * 2) }
    private inline fun additive(block: () -> Unit) { sb.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE); block(); sb.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA) }
    fun dimAll(a: Float) { rect(EL - 2, ET - 2, ER - EL + 4, EB - ET + 4, 0x05040f, a) }

    private fun hit(x: Float, y: Float, w: Float, h: Float, fn: (() -> Unit)?, drag: ((Float) -> Unit)? = null) { ui.add(UiHit(x, y, w, h, fn, drag)) }
    fun uiBtn(x: Float, y: Float, w: Float, h: Float, label: String, bg: Int = 0x251f40, line: Int = 0x7d6bff, size: Float = 20f, fn: () -> Unit) {
        rect(x - w / 2, y - h / 2, w, h, bg); frame(x - w / 2, y - h / 2, w, h, line, 2f); if (label.isNotEmpty()) text(label, x, y + size * 0.35f, size); hit(x, y, w, h, fn)
    }
    private fun uiToggle(x: Float, y: Float, w: Float, label: String, on: Boolean, fn: () -> Unit) {
        text(label, x - w / 2, y + 6, 18f, 0xdddddd, -1); val bx = x + w / 2 - 44
        rect(bx - 4, y - 14, 88f, 28f, if (on) 0x3a8a52 else 0x3a2f50); frame(bx - 4, y - 14, 88f, 28f, if (on) 0x8fe3a0 else 0x7d6bff, 2f); text(if (on) "ON" else "OFF", bx + 40, y + 6, 16f); hit(x, y, w, 34f, fn)
    }
    private fun uiSlider(x: Float, y: Float, w: Float, label: String, v: Float, mn: Float, mx: Float, fmt: (Float) -> String, set: (Float) -> Unit) {
        text(label, x - w / 2, y - 12, 16f, 0xdddddd, -1); text(fmt(v), x + w / 2, y - 12, 16f, 0xcfc8ff, 1)
        val t = (v - mn) / (mx - mn); rect(x - w / 2, y, w, 8f, 0x2a2445); rect(x - w / 2, y, w * t, 8f, 0x7d6bff); disc(x - w / 2 + w * t, y + 4, 11f, 0xffffff)
        hit(x, y + 4, w + 30, 32f, null) { lx -> set(mn + (mx - mn) * clamp((lx - (x - w / 2)) / w, 0f, 1f)) }
    }

    // ----- project 3D points to design space (for markers, floaters, particles) -----
    private fun proj(x: Float, y: Float, z: Float): FloatArray? {
        if (!scene.projectToScreen(x, y, z, tmp)) return null
        return floatArrayOf((tmp.x - offX) / scale, (ph - tmp.y - offY) / scale)
    }
    private fun bpos(b: TouchBtn): FloatArray = floatArrayOf(if (g.settings.lefty) EL + b.ex * bsc else ER - b.ex * bsc, EB - b.ey * bsc, b.r * bsc)
    fun btnAt(dx: Float, dy: Float): TouchBtn? { for (b in TOUCH_BTNS) { val q = bpos(b); if (kotlin.math.hypot(dx - q[0], dy - q[1]) < q[2] + 10) return b }; return null }
    fun stickSide(dx: Float) = if (g.settings.lefty) dx > CX else dx < CX

    // ----- frame -----
    fun render(dt: Float, time: Float) {
        ui.clear(); sb.projectionMatrix = cam.combined; sb.begin(); sb.enableBlending()
        if (g.state == "title") {
            when (g.screen) { "swords" -> drawSwords(); "shop" -> drawShop(); "story" -> drawStory(); "help" -> drawHelp(); "settings" -> drawSettings(); "profile" -> drawProfile(); else -> drawTitle(time) }
            drawToasts(); sb.end(); return
        }
        drawWorldFx(time)
        drawWeatherAndParticles(dt, time)
        drawGameHud(time)
        drawScreenFx(time)
        when {
            g.screen == "swords" -> drawSwords(); g.screen == "shop" -> drawShop(); g.screen == "story" -> drawStory(); g.screen == "perk" -> drawPerks(); g.screen == "settings" -> drawSettings(); g.screen == "help" -> drawHelp(); g.screen == "profile" -> drawProfile()
            g.paused -> drawPause(); g.state == "over" -> drawOver()
        }
        drawToasts(); sb.end()
    }

    private val lampColor = mapOf("bamboo" to 0xffc060, "mountain" to 0xff9a40, "castle" to 0xff9a30, "reeds" to 0xffd070, "village" to 0xffc870, "dojo" to 0xffb050, "xmas" to 0xffc060, "city" to 0xff9ae0)
    /** Glowing lamps, boss auras, gems and the sword swoosh (all additive, so they look like light). */
    private fun drawWorldFx(time: Float) {
        additive {
            val lc = lampColor[g.curMap] ?: 0xffc060
            for ((i, l) in g.world.lamps.withIndex()) { val q = proj(l[0], if (g.curMap == "mountain") 0.9f else 2.8f, l[1]) ?: continue; val fl = 0.85f + 0.15f * sin(time * 7f + i * 1.7f); glow(q[0], q[1], 46f * fl, lc, 0.45f) }
            for (e in g.enemies) if (e.T.boss && !e.dead) { val q = proj(e.x, e.y + 1.5f * e.T.scale, e.z) ?: continue; glow(q[0], q[1], (110f + 18f * sin(time * 3f)) * e.T.scale, e.T.scarf, if (e.phase2) 0.42f else 0.26f) }
            for (q in g.gems) { val s = proj(q.x, q.y, q.z) ?: continue; glow(s[0], s[1], 16f, 0x6ae6ff, 0.55f) }
            for (s in g.projs) { val q = proj(s.x, s.y, s.z) ?: continue; glow(q[0], q[1], if (s.big) 40f else 18f, s.color, 0.6f) }
            if (g.p.alive) { val q = proj(g.p.x, g.p.y + 1.2f, g.p.z); if (q != null) glow(q[0], q[1], 70f, g.scarfColor, 0.16f) }
            val rb = g.ribbon                                                   // sword swoosh: a fan of glowing lines between the blade's base and tip
            for (i in 0 until rb.size - 1) { val a = rb[i]; val b = rb[i + 1]; val life = clamp(a[6] / 0.24f, 0f, 1f)
                val t1 = proj(a[0], a[1], a[2]); val t2 = proj(b[0], b[1], b[2]); val b1 = proj(a[3], a[4], a[5]); val b2 = proj(b[3], b[4], b[5]); if (t1 == null || t2 == null || b1 == null || b2 == null) continue
                for (k in 0..3) { val f = k / 3f; line(lerp(b1[0], t1[0], f), lerp(b1[1], t1[1], f), lerp(b2[0], t2[0], f), lerp(b2[1], t2[1], f), 5f, g.scarfColor, 0.22f * life) }
                line(t1[0], t1[1], t2[0], t2[1], 4.5f * life + 1f, 0xffffff, 0.8f * life) }
        }
    }
    /** Full-screen feel: flash, danger vignette, speed lines, boss-intro letterbox, combo callouts. */
    private fun drawScreenFx(time: Float) {
        val p = g.p
        if (g.darken > 0f) dimAll(min(0.5f, g.darken * 0.5f))
        if (g.flash > 0f) rect(EL - 2, ET - 2, ER - EL + 4, EB - ET + 4, 0xffffff, g.flash * 0.45f)
        // danger vignette (low health) + red edge flash when hit
        val danger = if (p.alive) clamp(1f - p.hp / (p.maxHp * 0.35f), 0f, 1f) else 0f; val hitF = if (p.hurtT > 0.15f) (p.hurtT - 0.15f) / 0.2f else 0f
        val va = max(danger * (0.28f + 0.14f * sin(time * 7f)), hitF * 0.5f)
        if (va > 0.01f) additiveFree { for (i in 0 until 6) { val t = 26f * (i + 1); val a = va * (1f - i / 6f) * 0.55f; rect(EL, ET, ER - EL, t - 26f * i, 0xff1a1a, a * 0.5f); rect(EL, EB - (t - 26f * i), ER - EL, t - 26f * i, 0xff1a1a, a * 0.5f); rect(EL, ET, t - 26f * i, EB - ET, 0xff1a1a, a * 0.5f); rect(ER - (t - 26f * i), ET, t - 26f * i, EB - ET, 0xff1a1a, a * 0.5f) } }
        // speed lines while dashing
        if (p.dashT > 0f || (p.sp?.type == "cres")) additive { val cx = CX; val cy = (ET + EB) / 2f; for (i in 0 until 26) { val ang = rnd(0f, TAU); val r0 = rnd(150f, 260f); val r1 = r0 + rnd(110f, 260f); line(cx + kotlin.math.cos(ang) * r0 * 1.5f, cy + sin(ang) * r0, cx + kotlin.math.cos(ang) * r1 * 1.5f, cy + sin(ang) * r1, 2f, 0xffffff, 0.35f) } }
        // boss-intro letterbox
        if (g.cine > 0f) { val k = ease(min(1f, min((2.6f - g.cine) / 0.4f, g.cine / 0.5f))); val h = 62f * k; rect(EL - 2, ET - 2, ER - EL + 4, h + 2, 0x000000); rect(EL - 2, EB - h, ER - EL + 4, h + 2, 0x000000)
            val b = g.enemies.firstOrNull { it.T.boss }; if (b != null && k > 0.6f) { text(b.name, CX, EB - h + 40, 22f + 6f * k, b.T.scarf, 0, k) } }
        // combo callouts
        if (g.combo >= 5 && g.state == "play") {
            val tier = when { g.combo >= 40 -> "LEGENDARY" to 0xffffff; g.combo >= 25 -> "UNREAL" to 0xff6af0; g.combo >= 15 -> "AWESOME" to 0xffd24a; g.combo >= 10 -> "GREAT" to 0x6ae6ff; else -> "NICE" to 0x8fe3a0 }
            val s = 1f + 0.45f * g.comboPulse; text(tier.first + "!", CX, 150f + ET, 26f * hudK * s, tier.second, 0, clamp(g.comboPulse * 2f + 0.55f, 0f, 1f))      // centred like the web version, clear of the hit counter
        }
    }
    private inline fun additiveFree(block: () -> Unit) = block()
    private fun drawWeatherAndParticles(dt: Float, time: Float) {
        scene.weatherPoints(dt, time)?.let { pts ->
            val kind = g.world.def.particles
            for (w in pts) { val q = proj(w[0], w[1] + (if (kind == "fireflies") 0.6f + sin(time * 0.9f + w[3] * 2) * 0.5f else 0f), w[2]) ?: continue
                if (kind == "snow") rect(q[0], q[1], 2.2f, 2.2f, 0xffffff, 0.85f) else { val gl = 0.5f + 0.5f * sin(time * 2f + w[3] * 5f); disc(q[0], q[1], 2.2f, 0xd8ff7a, 0.35f + gl * 0.6f) } }
        }
        for (q in g.parts) { val s = proj(q.x, q.y, q.z) ?: continue; val k = clamp(q.life / q.max, 0f, 1f); val sz = 3.5f * (0.4f + k); rect(s[0] - sz / 2, s[1] - sz / 2, sz, sz, q.color, k) }
    }

    private fun drawPlayerBars(x: Float, y: Float) {
        val p = g.p
        text("◆ ${g.profile.gems}", x + 232, y + 12, 13f, 0x6ae6ff, -1)
        text("P1", x, y + 10, 12f, 0xaaaaaa, -1); bar(x + 24, y, 200f, 14f, p.hp / p.maxHp, if (p.hp < p.maxHp * 0.3f) 0xff4a4a else g.scarfColor)
        val low = p.lowFlash > 0f && floor(g.time * 14).toInt() % 2 == 0
        text("EN", x, y + 29, 10f, 0xffd24a, -1); bar(x + 24, y + 20, 200f, 9f, p.energy / g.maxEnergy, if (low) 0xff5a4a else if (p.energy < 25f) 0xffa040 else 0xffd24a)
        bar(x + 54, y + 33, 170f, 7f, p.meter / 100f, if (p.meter >= 100f && floor(g.time * 6).toInt() % 2 == 0) 0xffffff else 0x5ad1ff)
        val mx = 5 + 2 * g.pk("stars"); for (i in 0 until mx) disc(x + 30 + i * 14, y + 54, 4.5f, if (i < p.ammo) 0xcfd8ff else 0x2a2a3a)
        val pl = PERKS.filter { g.pk(it.id) > 0 }.joinToString(" · ") { it.name.split(" ")[0] + g.pk(it.id) }
        text(weapon(p.weapon).name + (if (pl.isNotEmpty()) "  |  $pl" else ""), x, y + 72, 10f, 0xbbbbbb, -1)
    }

    private fun drawGameHud(time: Float) {
        val p = g.p
        // enemy markers & floating text
        for (e in g.enemies) if (!e.dead) {
            val s = proj(e.x, e.y + 2.5f * e.T.scale, e.z) ?: continue
            if (!e.T.boss && e.type != "dummy") bar(s[0] - 18, s[1], 36f, 4f, e.hp / e.maxHp, 0xff5a5a)
            if (e.expose > 0f) text("EXPOSED ×1.6", s[0], s[1] - 30, 13f, 0xffd24a)
            if (e.unaware) text("?", s[0], s[1] - 8, 24f, 0xffd24a) else if (e.st == "windup") text(if (e.shoot) "»" else "!", s[0], s[1] - 8, 28f, 0xff3b3b)
        }
        for (pu in g.pickups) proj(pu.x, 2.4f, pu.z)?.let { text(weapon(pu.weapon).name, it[0], it[1], 13f, 0xffd24a) }
        for (f in g.floaters) { val s = proj(f.x, f.y, f.z) ?: continue; text(f.text, s[0], s[1], f.size, f.color, 0, min(1f, f.life * 1.5f)) }
        // top-left bars (scaled up on small screens)
        val k = hudK; sb.projectionMatrix = cam.combined.cpy().translate(EL, ET, 0f).scale(k, k, 1f); sb.setProjectionMatrix(sb.projectionMatrix)
        drawPlayerBars(10f, 14f)
        val anyUnaware = g.enemies.any { it.unaware && !it.dead }
        if (anyUnaware && p.alive) { val lit = g.inLight(p.x, p.z); val msg = if (g.zoneAt(p.x, p.z) == "reeds") "HIDDEN IN THE REEDS" else if (p.sneak) "SNEAKING" else if (lit) "EXPOSED — in the light" else "IN SHADOW"; text(msg, 246f, 76f, 11f, if (p.sneak || !lit) 0x8fe38f else 0xffb84d, 1) }
        sb.projectionMatrix = cam.combined; sb.setProjectionMatrix(sb.projectionMatrix)
        // top centre / right
        if (g.mode == "tutorial") text("TUTORIAL  ${minOf(g.tutStep + 1, TUT_STEPS.size)} / ${TUT_STEPS.size}", CX, 30 + ET, 18f * hudK, 0xffd77a)
        else if (g.training) text("TRAINING GROUND · LEVEL ${g.trainLevel}", CX, 30 + ET, 18f * hudK, 0x8fe3a0)
        else {
            text(if (g.mode == "rush") "BOSS ${g.wave}" else if (g.mode == "survival") "DANGER ${g.wave}" else "WAVE ${g.wave}", CX, 30 + ET, 18f * hudK, 0xe0dcff); text("SCORE ${g.score}", ER - 12, 30 + ET, 22f * hudK, 0xffffff, 1)
            val tm = if (g.mode == "survival") g.surviveT else g.time
            text(MAPS[g.curMap]!!.name + "  ·  " + (if (g.mode == "daily" && g.dailyMod != null) g.dailyMod!!.name + "  ·  " else "") + (tm / 60).toInt() + ":" + (tm % 60).toInt().toString().padStart(2, '0'), CX, 50 + ET + (hudK - 1) * 12, 12f * hudK, 0xc8c8d8)
            drawXpStrip(CX, 66f + ET + (hudK - 1) * 12)
        }
        if (g.combo > 1) text("${g.combo} HIT", ER - 12, (if (g.training) 30f else 30f + 30f * hudK) + ET, (22 + min(g.combo, 10)) * hudK, 0xffd77a, 1)
        val boss = g.enemies.firstOrNull { it.T.boss && !it.dead }
        if (boss != null) { bar(CX - 200, 58 + ET, 400f, 12f, boss.hp / boss.maxHp, if (boss.phase2) 0xff5a3a else 0xffcf3a); text(boss.name, CX, 88 + ET, 12f, if (boss.phase2) 0xff5a3a else 0xffcf3a) }
        if (g.banner > 0f && g.bannerSub.isNotEmpty()) text(g.bannerSub, CX, 248f, 18f, 0xb9adff, 0, min(1f, g.banner))
        if (g.banner > 0f) { val t = g.bannerText; text(t, CX, 210f, if (t.length > 40) 24f else if (t.length > 26) 32f else if (t.length > 12) 44f else 70f, 0xcfc8ff, 0, min(1f, g.banner)) }
        if (g.mode == "training") drawTrainPanel()
        if (g.mode == "tutorial") drawTutorial()
        // pause button
        run { val r = 22 * hudK; val x = ER - 8 - r; val y = ET + (if (g.training) 34 else 70) * hudK + r; disc(x, y, r, 0x1c1830, 0.55f); ring(x, y, r, 0x7d6bff); val u = r / 22
            rect(x - 7 * u, y - 8 * u, 5 * u, 16 * u, 0xffffff); rect(x + 2 * u, y - 8 * u, 5 * u, 16 * u, 0xffffff); if (!g.paused && g.screen == null && g.state == "play") hit(x, y, r * 2 + 8, r * 2 + 8, { g.togglePause() }) }
        if (g.state == "play" && !g.paused && g.screen == null) drawTouchControls()
    }

    private fun drawTutorial() {
        if (g.tutComplete) {
            rect(CX - 300, 120f, 600f, 300f, 0x0c0a1c, 0.82f); frame(CX - 300, 120f, 600f, 300f, 0x8fe3a0, 2f)
            text("TUTORIAL COMPLETE", CX, 190f, 40f, 0x8fe3a0); text("Sensei: \"You are ready, Ren. Now bring the lantern home.\"", CX, 232f, 17f, 0xcfc8ff)
            uiBtn(CX, 290f, 300f, 46f, "START FIGHT", 0x3a2f78, 0x9b8cff) { g.startRun("fight") }
            uiBtn(CX - 150, 360f, 270f, 42f, "TRAINING GROUND", 0x1f4a35, 0x6ad17a, 17f) { g.startRun("training") }; uiBtn(CX + 150, 360f, 270f, 42f, "MAIN MENU", 0x2a2a40, 0x9a96c0, 17f) { g.goTitle() }
            return
        }
        val s = TUT_STEPS[g.tutStep]; val y0 = 58f + ET
        rect(CX - 310, y0, 620f, 100f, 0x0c0a1c, 0.7f); frame(CX - 310, y0, 620f, 100f, 0xffd77a, 2f, 0.8f)
        text(s.title, CX, y0 + 24, 18f, 0xffd77a); paragraph(s.text, CX - 290, y0 + 32, 17f, 0xffffff, 580f); text(s.hint, CX, y0 + 92, 12f, 0x9a96c0)
        for (k in TUT_STEPS.indices) disc(CX - (TUT_STEPS.size - 1) * 7 + k * 14, y0 + 112, if (k == g.tutStep) 4f else 3f, if (k < g.tutStep) 0x8fe38f else if (k == g.tutStep) 0xffd77a else 0x444455)
        uiBtn(CX + 250, y0 + 126, 120f, 26f, "SKIP STEP", 0x1c1830, 0x7d6bff, 12f) { g.tutSkip() }; uiBtn(CX - 250, y0 + 126, 120f, 26f, "EXIT", 0x1c1830, 0xff8a8a, 12f) { g.goTitle() }
    }

    private fun drawTrainPanel() {
        val st = g.stats; val dps = st.log.filter { it.first > g.time - 3f }.sumOf { it.second } / 3f
        text("HITS ${st.hits}   LAST ${st.last}   DPS ${dps.toInt()}   TOTAL ${st.total}   BEST COMBO ${st.maxCombo}", CX, 100f, 14f, 0xccffee)
        if (g.paused || g.screen != null) return
        val items = listOf("dummy" to "Dummy", "grunt" to "Grunt", "fast" to "Fast", "brute" to "Brute", "ronin" to "Ronin", "shade" to "Shade", "jugg" to "Juggernaut", "boss" to "Next Boss", "sneaker" to "Unaware foe", "clear" to "Clear all", "lvlDown" to "Level -", "lvlUp" to "Level +",
            "god" to "God mode", "inf" to "Infinite", "weapon" to "Weapon", "perk" to "Max perks", "reset" to "Reset")
        for ((i, it) in items.withIndex()) {
            val on = when (it.first) { "god" -> g.god; "inf" -> g.inf; else -> null }; val x = EL + 12; val y = 124f + i * 26
            rect(x, y, 112f, 24f, if (on == null) 0x1c2a22 else if (on) 0x1f5a35 else 0x3a2230, 0.78f); frame(x, y, 112f, 24f, 0x6ad17a, 1f)
            text(it.second + (if (on == null) "" else if (on) "  ON" else "  OFF"), x + 8, y + 17, 12f, 0xffffff, -1); val id = it.first; hit(x + 56, y + 12, 112f, 24f, { g.trainAction(id) })
        }
    }

    private fun drawTouchControls() {
        val p = g.p
        for (b in TOUCH_BTNS) { val q = bpos(b); val on = g.ctl.isHeld(b.a)
            disc(q[0], q[1], q[2], if (b.a == "special" && p.meter >= 100f) 0x5ad1ff else 0x7d6bff, if (on) 0.6f else 0.3f); ring(q[0], q[1], q[2], 0xcfc8ff, if (on) 0.9f else 0.5f)
            text(b.t, q[0], q[1] + 5 * bsc, (if (b.t.length > 4) 11f else 14f) * bsc, 0xffffff, 0, 0.95f) }
        if (joyId >= 0) { ring(joyOx, joyOy, JR, 0xffffff, 0.4f); disc(joyOx + clamp(joyX - joyOx, -JR, JR), joyOy + clamp(joyY - joyOy, -JR, JR), 22 * bsc, 0xffffff, 0.8f) }
        else { val jx = if (g.settings.lefty) ER - 130 * bsc else EL + 130 * bsc; val jy = EB - 110 * bsc; disc(jx, jy, JR, 0xffffff, 0.12f); text("MOVE", jx, jy + 5, 13f * bsc, 0xffffff, 0, 0.5f) }
    }

    private fun drawToasts() { g.toasts.forEachIndexed { i, t -> val a = min(1f, t.life * 2); val y = 104f + i * 34; rect(CX - 190, y - 20, 380f, 28f, 0x2a2250, a); frame(CX - 190, y - 20, 380f, 28f, 0xffd24a, 2f, a); text(t.text, CX, y, 15f, 0xffd77a, 0, a) } }

    // ----- menus -----
    private fun drawTitle(time: Float) {
        // vignette: darker top and bottom, clear middle, so the orbiting arena shows through behind the menu
        val bands = 48; val bh = (EB - ET) * 0.3f / bands
        for (i in 0 until bands) { val a = 0.62f * (1f - i / bands.toFloat()) * (1f - i / bands.toFloat()); rect(EL, ET + i * bh, ER - EL, bh, 0x05040f, a); rect(EL, EB - (i + 1) * bh, ER - EL, bh, 0x05040f, a) }
        dimAll(0.22f)
        val pulse = 0.5f + 0.5f * kotlin.math.sin(time * 1.6f)
        for (i in 2 downTo 1) disc(CX, 118f, 150f + i * 90f, 0x7d6bff, 0.035f + 0.03f * pulse)      // soft glow behind the title
        text("SHADOW", CX, 150f, 100f, 0xe4deff); text("A 3D NINJA FIGHTING GAME", CX, 190f, 18f, 0x9a96c0); drawRankBar(CX, 222f, 300f)
        if (xmasOn()) {
            for (i in 0 until 46) { val fx = EL + ((i * 97 + 31) % 900) * (ER - EL) / 900f; val fy = ET + ((time * (18f + (i % 5) * 7f) + i * 61f) % (EB - ET)); disc(fx, fy, 1.5f + (i % 3), 0xffffff, 0.55f) }
            val bx = CX; rect(bx - 250, ET + 12f, 500f, 30f, 0x7a1a22, 0.9f); frame(bx - 250, ET + 12f, 500f, 30f, 0xffd24a, 2f)
            text("MERRY CHRISTMAS EVENT  ·  gift drops, event gear & the Frosty Festival", bx, ET + 33f, 12f, 0xffffff)
            uiBtn(EL + 90f, ET + 34f + 28f, 150f, 30f, "FROSTY FESTIVAL", 0x14502a, 0xff6a6a, 12f) { g.settings.map = "xmas"; titleAction("fight") }
        }
        uiBtn(ER - 96f, ET + 34f, 168f, 36f, "THE FORGE", 0x3a2a14, 0xffd24a, 15f) { g.screen = "swords" }
        val items = listOf(Triple("FIGHT", "fight", 0x3a2f78 to 0x9b8cff), Triple("TRAINING GROUND", "training", 0x1f4a35 to 0x6ad17a), Triple("BOSS RUSH", "rush", 0x6a2a2a to 0xff8a8a), Triple("SURVIVAL", "survival", 0x6a4a1f to 0xffc46a),
            Triple("DAILY CHALLENGE", "daily", 0x4a3a78 to 0xd0b0ff), Triple("PROFILE", "profile", 0x2a2a40 to 0x9a96c0), Triple("SETTINGS", "settings", 0x2a2a40 to 0x9a96c0))
        items.forEachIndexed { i, (label, id, cols) ->
            val full = i == 0; val x = if (full) CX else if (i % 2 == 1) CX - 150 else CX + 150; val y = 258f + (if (full) 0 else ((i + 1) / 2)) * 58f; val w = if (full) 440f else 290f
            uiBtn(x, y, w, 46f, label, cols.first, cols.second) { titleAction(id) }
        }
        val sel = g.settings.map; val mapName = if (sel == "random") "Random map" else MAPS[sel]?.name ?: "Bamboo Courtyard"; val twist = if (sel == "random") "A different map every run" else MAPS[sel]?.twist ?: ""
        uiBtn(CX - 210, 482f, 46f, 34f, "◄", 0x1c1830, size = 18f) { g.cycleMap(-1) }; uiBtn(CX + 210, 482f, 46f, 34f, "►", 0x1c1830, size = 18f) { g.cycleMap(1) }
        text("MAP: $mapName", CX, 481f, 19f); text(twist, CX, 501f, 11f, 0x9a96c0)
        val tn = !g.profile.tutorialDone; uiBtn(CX - 230, 534f, 210f, 30f, if (tn) "► TUTORIAL (start here)" else "TUTORIAL", if (tn) 0x3a3a1f else 0x1c1830, 0xffd77a, size = 14f) { g.startRun("tutorial") }
        uiBtn(CX, 534f, 210f, 30f, "BACKSTORY", 0x1c1830, 0xb9adff, size = 14f) { titleAction("story") }; uiBtn(CX + 230, 534f, 210f, 30f, "HOW TO PLAY", 0x1c1830, size = 14f) { g.screen = "help" }
        val dm = DAILY_MODS[dailyNum() % DAILY_MODS.size]; text("Today's daily: ${dm.name} — ${dm.desc} · map: ${MAPS[MAP_ORDER[dailyNum() % MAP_ORDER.size]]!!.name}", CX, 563f, 12f, 0xd0b0ff)
        text(BUILD_TAG, ER - 8, EB - 8, 10f, 0x8a86a0, 1)
        val best = g.profile.board["fight"]?.firstOrNull()?.s ?: 0; text(if (best > 0) "Best fight score: $best   ·   Best wave: ${g.profile.bestWave}" else "Pick a mode to begin", CX, 581f, 13f, 0x9a96c0)
    }
    /** Rank name + progress bar to the next rank, centred on x. */
    private fun drawRankBar(x: Float, y: Float, w: Float) {
        val xp = g.profile.xp; val i = rankIndex(xp); val r = RANKS[i]; val nxt = RANKS.getOrNull(i + 1)
        for (k in 0 until 9) rect(x - w / 2 + k * (w / 9) + 1, y - 24, w / 9 - 2, 4f, if (k < r.stripes) r.color else 0x2a2a3a)
        text(r.name.uppercase(), x, y - 4, 16f, r.color)
        if (nxt != null) { bar(x - w / 2, y + 2, w, 7f, (xp - r.xp).toFloat() / (nxt.xp - r.xp), r.color); text("$xp / ${nxt.xp} XP  →  ${nxt.name}", x, y + 22, 11f, 0x9a96c0) }
        else text("$xp XP — highest rank reached", x, y + 18, 11f, 0x9a96c0)
    }
    fun titleAction(id: String) { when (id) { "profile", "settings", "help" -> g.screen = id; "story" -> { g.storyPage = 0; g.screen = "story" }; else -> g.startRun(id) } }

    /** Wrapped paragraph; y is the top of the first line. */
    private fun paragraph(t: String, x: Float, y: Float, size: Float, hex: Int, w: Float, a: Float = 1f) {
        font.data.setScale(size / 72f); font.setColor(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, a)
        layout.setText(font, t, font.color, w, com.badlogic.gdx.utils.Align.left, true); font.draw(sb, layout, x, y)
    }
    /** Slim XP bar for the in-game HUD: progress toward the next rank, plus the XP you can spend. */
    private fun drawXpStrip(x: Float, y: Float) {
        val xp = g.profile.xp; val i = rankIndex(xp); val r = RANKS[i]; val nxt = RANKS.getOrNull(i + 1); val w = 230f
        val frac = if (nxt != null) (xp - r.xp).toFloat() / (nxt.xp - r.xp) else 1f
        rect(x - w / 2, y, w, 6f, 0x000000, 0.55f); rect(x - w / 2, y, w * clamp(frac, 0f, 1f), 6f, r.color); frame(x - w / 2, y, w, 6f, 0xffffff, 1f, 0.25f)
        text(r.name.uppercase() + (if (nxt != null) "  ·  $xp / ${nxt.xp} XP" else "  ·  $xp XP"), x, y + 21f, 10f, r.color)
    }

    private fun swordStatBar(x: Float, y: Float, w: Float, frac: Float, hex: Int) { rect(x, y, w, 5f, 0x222233); rect(x, y, w * clamp(frac, 0f, 1f), 5f, hex) }

    /** One row of the forge: swords and gear share it. [stats] draws the little damage/reach bars (swords only). */
    private fun forgeRow(y: Float, name: String, desc: String, color: Int, owned: Boolean, equipped: Boolean, xp: Int, gems: Int, equipLabel: Boolean,
                         onXp: () -> Unit, onGem: () -> Unit, onEquip: () -> Unit, stats: (() -> Unit)? = null) {
        val pr = g.profile
        rect(CX - 360, y - 34, 720f, 72f, 0x14102a); frame(CX - 360, y - 34, 720f, 72f, if (equipped) 0xffffff else if (owned) color else 0x4a4470, if (equipped) 3f else 2f)
        if (equipLabel) { rect(CX - 346, y - 26, 10f, 56f, color, 0.9f); rect(CX - 349, y + 18, 16f, 5f, 0xffd24a); disc(CX - 341, y - 30, 7f, color, 0.35f) }
        else { disc(CX - 340, y + 2, 20f, color, 0.25f); disc(CX - 340, y + 2, 13f, color, 0.95f); ring(CX - 340, y + 2, 20f, 0xffffff, 0.5f) }
        text(name, CX - 322, y - 8, 20f, color, -1); text(desc, CX - 322, y + 14, 12f, 0xaaaacc, -1)
        stats?.invoke()
        if (owned) {
            if (equipLabel) uiBtn(CX + 270, y, 150f, 42f, if (equipped) "EQUIPPED" else "EQUIP", if (equipped) 0x3a6a3a else 0x251f40, if (equipped) 0x8fe38f else color, 16f) { onEquip() }
            else { rect(CX + 195, y - 21, 150f, 42f, 0x1c3a28); frame(CX + 195, y - 21, 150f, 42f, 0x8fe38f, 2f); text("OWNED", CX + 270, y + 6, 16f, 0x8fe38f) }
        } else {
            val canXp = pr.spendableXp >= xp; val canGem = pr.gems >= gems
            uiBtn(CX + 205, y, 120f, 42f, "$xp XP", if (canXp) 0x2a3a6a else 0x1c1830, if (canXp) 0x9bb0ff else 0x444455, 15f) { onXp() }
            uiBtn(CX + 335, y, 120f, 42f, "◆ $gems", if (canGem) 0x14504a else 0x1c1830, if (canGem) 0x6ae6ff else 0x444455, 15f) { onGem() }
        }
    }

    private fun sl0(pr: Profile) = forgeSwords(pr).size to forgeGear(pr).size
    private fun drawSwords() {
        val pr = g.profile; dimAll(0.94f); text("THE FORGE", CX, 40f, 34f, 0xffd24a)
        drawRankBar(CX, 88f, 380f)
        text("Spendable XP: ${pr.spendableXp}      ◆ Gems: ${pr.gems}", CX, 140f, 17f, 0xffffff)
        text("Buy with XP or gems. Spending XP never lowers your rank. Every item costs more than the last.", CX, 158f, 11f, 0x9a96c0)
        // tabs
        for ((i, nm) in listOf("SWORDS  (${pr.swords.size}/${sl0(pr).first})", "GEAR  (${pr.gear.size}/${sl0(pr).second})").withIndex()) {
            val on = g.forgeTab == i; uiBtn(CX - 130 + i * 260f, 188f, 250f, 32f, nm, if (on) 0x3a2a14 else 0x1c1830, if (on) 0xffd24a else 0x444455, 15f) { g.forgeTab = i; g.forgePage = 0 }
        }
        val per = 4; val sl = forgeSwords(pr); val gl = forgeGear(pr); val total = if (g.forgeTab == 0) sl.size else gl.size; val pages = (total + per - 1) / per; g.forgePage = g.forgePage.coerceIn(0, pages - 1)
        val from = g.forgePage * per; val top = SWORDS.last().dmg; val topReach = SWORDS.last().reach
        for (n in 0 until per) {
            val idx = from + n; if (idx >= total) break; val y = 258f + n * 80
            if (g.forgeTab == 0) { val s = sl[idx]
                forgeRow(y, s.name, s.desc, s.color, pr.swords.contains(s.key), pr.sword == s.key, s.xpCost, s.gemCost, true, { g.buySword(s, true) }, { g.buySword(s, false) }, { g.equipSword(s.key) }) {
                    text("DMG +${Math.round((s.dmg - 1f) * 100)}%", CX - 322, y + 32, 10f, 0xdddddd, -1); swordStatBar(CX - 236, y + 26, 80f, (s.dmg - 1f) / (top - 1f), s.color)
                    text("REACH +${"%.1f".format(s.reach)}", CX - 140, y + 32, 10f, 0xdddddd, -1); swordStatBar(CX - 76, y + 26, 80f, s.reach / SWORDS.last().reach, s.color) }
            } else { val it = gl[idx]
                forgeRow(y, it.name, it.desc, it.color, pr.gear.contains(it.key), false, it.xpCost, it.gemCost, false, { g.buyGear(it, true) }, { g.buyGear(it, false) }, {}) }
        }
        if (pages > 1) {
            uiBtn(CX - 220, 574f, 120f, 34f, "◄ PREV", if (g.forgePage > 0) 0x251f40 else 0x14121f, if (g.forgePage > 0) 0x7d6bff else 0x333344, 14f) { if (g.forgePage > 0) g.forgePage-- }
            text("PAGE ${g.forgePage + 1} / $pages", CX - 80, 580f, 13f, 0x9a96c0)
            uiBtn(CX + 60, 574f, 120f, 34f, "NEXT ►", if (g.forgePage < pages - 1) 0x251f40 else 0x14121f, if (g.forgePage < pages - 1) 0x7d6bff else 0x333344, 14f) { if (g.forgePage < pages - 1) g.forgePage++ }
        }
        uiBtn(CX + 250, 574f, 160f, 34f, "BACK", size = 16f) { g.screen = null; g.save() }
    }
    private fun drawShop() {
        val pr = g.profile; dimAll(0.93f); text("GEM SHOP", CX, 60f, 38f, 0x6ae6ff); text("◆ ${pr.gems}", CX, 96f, 24f, 0xffffff)
        text("Gems drop from enemies and bosses. Upgrades are permanent.", CX, 120f, 13f, 0x9a96c0)
        UPGRADES.forEachIndexed { i, u ->
            val y = 190f + i * 78; val lv = pr.upgrade(u.id); val maxed = lv >= u.max; val cost = u.cost(lv); val can = !maxed && pr.gems >= cost
            rect(CX - 330, y - 30, 660f, 64f, 0x14102a); frame(CX - 330, y - 30, 660f, 64f, if (maxed) 0xffd24a else 0x4a4470, 2f)
            text(u.name, CX - 312, y - 6, 20f, 0xffffff, -1); text(u.desc, CX - 312, y + 18, 13f, 0xaaaacc, -1)
            for (k in 0 until u.max) disc(CX + 30 + k * 18, y + 2, 6f, if (k < lv) 0x6ae6ff else 0x333344)
            if (maxed) text("MAX", CX + 235, y + 8, 18f, 0xffd24a, 0) else uiBtn(CX + 240, y + 2, 140f, 40f, "◆ $cost", if (can) 0x14504a else 0x1c1830, if (can) 0x6ae6ff else 0x444455, 18f) {
                if (pr.gems >= u.cost(pr.upgrade(u.id)) && pr.upgrade(u.id) < u.max) { pr.gems -= u.cost(pr.upgrade(u.id)); pr.upg[u.id] = pr.upgrade(u.id) + 1; g.sfx.play("gem"); g.save() } }
        }
        uiBtn(CX, 560f, 200f, 38f, "BACK") { g.screen = "profile" }
    }
    private fun drawStory() {
        val i = g.storyPage.coerceIn(0, STORY.size - 1); val pg = STORY[i]
        dimAll(0.93f); text(HERO_NAME.uppercase(), CX, 46f, 30f, 0xcfc8ff); text(HERO_TITLE, CX, 70f, 15f, 0x9a96c0)
        text(pg.title, CX, 130f, 30f, 0xffd77a); rect(CX - 60, 142f, 120f, 2f, 0xffd77a, 0.6f)
        paragraph(pg.text, CX - 330, 168f, 19f, 0xe6e6f0, 660f)
        for (k in STORY.indices) disc(CX - (STORY.size - 1) * 9 + k * 18, 520f, if (k == i) 5f else 3.5f, if (k == i) 0xffd77a else 0x444455)
        if (i > 0) uiBtn(CX - 230, 560f, 150f, 38f, "◄ BACK", size = 16f) { g.storyPage-- }
        if (i < STORY.size - 1) uiBtn(CX + 230, 560f, 150f, 38f, "NEXT ►", 0x3a2f78, 0x9b8cff, 16f) { g.storyPage++ } else uiBtn(CX + 230, 560f, 150f, 38f, "BEGIN", 0x3a6a3a, 0x8fe38f, 16f) { closeStory() }
        uiBtn(CX, 560f, 120f, 34f, "SKIP", 0x1c1830, size = 14f) { closeStory() }
    }
    private fun closeStory() { g.screen = null; g.profile.storySeen = true; val first = !g.profile.tutorialDone && !g.profile.tutorialOffered; g.profile.tutorialOffered = true; g.save(); if (first) g.startRun("tutorial") }
    private fun drawHelp() {
        dimAll(0.9f); text("TOUCH CONTROLS", CX, 60f, 36f, 0xcfc8ff)
        val l = listOf("MOVE" to "Touch and drag anywhere on the left half — the stick appears under your thumb", "CAMERA" to "Drag on empty space on the right to turn the camera",
            "SLASH" to "Tap 3 times for a combo  ·  JUMP  ·  DASH to dodge  ·  STAR throws a shuriken", "BLOCK" to "Hold to guard. Tap it right before a hit lands = PARRY",
            "SKILL" to "Hold the stick ↑ Rising Dragon · ↓ Ground Sweep · ← Shadow Step · → Crescent Dash, then tap SKILL", "SHADOW" to "Shadow Strike once the blue meter is full  ·  SNEAK: hold to creep for stealth kills",
            "STEALTH" to "Unaware enemies patrol (?). Sneak in the dark and strike from behind for an instant Shadow Kill", "ENERGY" to "Every move costs energy (the gold bar) and blocking drains it. It refills when you stop. Pause: ‖ button")
        var y = 118f; for ((k, v) in l) { text(k, 40f, y, 17f, 0xffd77a, -1); text(v, 40f, y + 22, 14f, 0xdddddd, -1); y += 55f }
        uiBtn(CX, 570f, 200f, 38f, "BACK") { g.screen = null }
    }
    private fun drawSettings() {
        val s = g.settings; dimAll(0.9f); text("SETTINGS", CX, 70f, 40f, 0xcfc8ff)
        uiSlider(CX, 130f, 420f, "Music volume", s.music, 0f, 1f, { (it * 100).toInt().toString() + "%" }) { s.music = it; g.music.volume = it }
        uiSlider(CX, 192f, 420f, "Sound effects volume", s.sfx, 0f, 1f, { (it * 100).toInt().toString() + "%" }) { s.sfx = it; g.sfx.volume = it }
        uiSlider(CX, 254f, 420f, "Camera sensitivity", s.cam, 0.4f, 2.2f, { String.format("%.1fx", it) }) { s.cam = it }
        uiToggle(CX, 318f, 420f, "Left-handed touch layout", s.lefty) { s.lefty = !s.lefty }
        uiToggle(CX, 364f, 420f, "Performance mode", s.perf) { s.perf = !s.perf; g.setMap(g.curMap, true) }
        uiToggle(CX, 410f, 420f, "Screen shake", s.shake) { s.shake = !s.shake }
        uiToggle(CX, 456f, 420f, "Vibration", s.haptics) { s.haptics = !s.haptics; g.buzz(40) }
        text("Performance mode thins out scenery and particles for older phones.", CX, 492f, 12f, 0x888888)
        uiBtn(CX, 548f, 200f, 40f, "BACK") { g.screen = null; g.save() }
    }
    private fun drawProfile() {
        val pr = g.profile; dimAll(0.92f); text("PROFILE", 40f, 44f, 34f, 0xcfc8ff, -1); drawRankBar(CX + 130, 44f, 360f); text("STATS", 40f, 82f, 14f, 0xffd77a, -1)
        listOf("Runs played" to pr.runs, "Enemies defeated" to pr.kills, "Best wave" to pr.bestWave, "Best combo" to pr.maxCombo, "Perfect parries" to pr.parries, "Shadow kills" to pr.stealthKills, "Bosses beaten" to pr.bossKills.values.sum(), "Gems" to pr.gems)
            .forEachIndexed { i, (k, v) -> text(k, 40f, 108f + i * 24, 13f, 0xbbbbbb, -1); text("$v", 250f, 108f + i * 24, 13f, 0xffffff, 1) }
        text("SKINS (tap to equip)", 310f, 82f, 14f, 0xffd77a, -1)
        SKINS.forEachIndexed { i, s -> val x = 310f + (i % 2) * 150 + 70; val y = 106f + (i / 2) * 62 + 24; val ok = s.need(pr); val sel = pr.skin == s.id
            rect(x - 70, y - 24, 140f, 52f, if (ok) s.scarf else 0x1a1a24, if (ok) 0.2f else 1f); frame(x - 70, y - 24, 140f, 52f, if (sel) 0xffffff else if (ok) s.scarf else 0x444444, if (sel) 3f else 1f)
            text((if (ok) "" else "🔒 ") + s.name, x, y - 4, 14f, if (ok) 0xffffff else 0x777777); text(if (ok && sel) "EQUIPPED" else s.desc, x, y + 14, 10f, if (ok) 0xaaaaaa else 0x8a7a5a)
            if (ok) hit(x, y, 140f, 52f, { pr.skin = s.id; g.rebuildPlayerLook(); g.save() }) }
        text("LEADERBOARDS (this device)", 640f, 82f, 14f, 0xffd77a, -1); var ly = 106f
        for ((key, nm) in listOf("fight" to "Fight", "rush" to "Boss Rush", "survival" to "Survival", "daily" to "Daily")) { text(nm, 640f, ly, 12f, 0x9a96c0, -1); val b = pr.board[key] ?: arrayListOf()
            if (b.isEmpty()) text("—", 740f, ly, 12f, 0x555555, -1); b.take(2).forEachIndexed { i, r -> text("${r.s}  (${r.w})", 740f, ly + i * 14, 12f, 0xffffff, -1) }; ly += if (b.size > 1) 36f else 24f }
        text("ACHIEVEMENTS  ${pr.ach.size} / ${ACHS.size}", 40f, 300f, 14f, 0xffd77a, -1)
        ACHS.forEachIndexed { i, a -> val x = 40f + (i % 2) * 430; val y = 328f + (i / 2) * 34; val on = pr.ach.contains(a.id)
            text(if (on) "★" else "☆", x, y, 16f, if (on) 0xffd24a else 0x555555, -1); text(a.name, x + 24, y, 13f, if (on) 0xffffff else 0x888888, -1); text(a.desc, x + 24, y + 14, 10f, if (on) 0xaaaaaa else 0x666666, -1) }
        uiBtn(CX - 230, 572f, 180f, 34f, "BACK", size = 17f) { g.screen = null; g.save() }; uiBtn(CX, 572f, 200f, 34f, "GEM SHOP  ◆ ${pr.gems}", 0x143a44, 0x6ae6ff, 16f) { g.screen = "shop" }; uiBtn(CX + 230, 572f, 180f, 34f, "BACKSTORY", 0x251f40, 0xffd77a, 17f) { g.storyPage = 0; g.screen = "story" }; uiBtn(CX + 230, 530f, 180f, 34f, "THE FORGE", 0x3a2a14, 0xffd24a, 16f) { g.screen = "swords" }
    }
    private fun drawPerks() {
        dimAll(0.85f); text(if (g.mode == "survival") "POWER UP" else "WAVE ${g.wave} CLEARED", CX, 90f, 44f, 0xcfc8ff); text("Choose a perk", CX, 125f, 18f, 0x9a96c0)
        g.perkChoices.forEachIndexed { i, c -> val x = CX - 290 + i * 290; val y = 330f; val lv = g.pk(c.id)
            uiBtn(x, y, 250f, 300f, "", 0x1f1a3a, 0x9b8cff) { g.pickPerk(i) }
            text(c.name, x, y - 70, 24f, 0xffd77a); text("Level $lv → ${lv + 1}", x, y - 40, 14f, 0x8fe3a0)
            var line = ""; var ly = y + 10; for (w in c.desc.split(" ")) { if ((line + " " + w).length > 24) { text(line, x, ly, 16f, 0xdddddd); line = w; ly += 22 } else line = if (line.isEmpty()) w else "$line $w" }; text(line, x, ly, 16f, 0xdddddd)
            for (k in 0 until c.max) disc(x - 24 + k * 24, y + 110, 7f, if (k < lv) 0xffd24a else if (k == lv) 0x8fe3a0 else 0x333333) }
        text("Perks last for the rest of the run", CX, 520f, 13f, 0x888888)
    }
    private fun drawPause() {
        dimAll(0.72f); text("PAUSED", CX, 150f, 64f, 0xcfc8ff)
        uiBtn(CX, 205f, 280f, 46f, "RESUME") { g.togglePause() }; uiBtn(CX, 260f, 280f, 46f, "RESTART") { val m = g.mode; g.paused = false; g.startRun(m) }
        uiBtn(CX, 315f, 280f, 46f, "SETTINGS") { g.screen = "settings" }; uiBtn(CX, 370f, 280f, 46f, "BACKSTORY", 0x251f40, 0xffd77a) { g.storyPage = 0; g.screen = "story" }; uiBtn(CX, 425f, 280f, 46f, "MAIN MENU") { g.goTitle() }
    }
    private fun drawOver() {
        dimAll(0.62f); text("DEFEATED", CX, 150f, 60f, 0xff6a6a)
        text("Score ${g.score}  ·  " + (if (g.mode == "survival") "Survived ${g.surviveT.toInt()}s" else if (g.mode == "rush") "Bosses ${g.bossesDown}" else "Wave ${g.wave}") + "  ·  Defeated ${g.kills}", CX, 205f, 22f)
        val key = g.mode; val b = g.profile.board[key] ?: arrayListOf()
        run { val rk = RANKS[rankIndex(g.profile.xp)]; if (!g.training) text("+${g.runXp} XP   ·   ${rk.name}   ·   +${g.runGems} ◆", CX, 262f, 15f, rk.color) }
        text(if (g.lastRank == 0) "★ NEW BEST ★" else if (g.lastRank > 0) "Rank #${g.lastRank + 1} on this device" else "", CX, 238f, 18f, 0xffd24a)
        text("TOP SCORES — ${key.uppercase()}", CX, 285f, 13f, 0x9a96c0); b.take(5).forEachIndexed { i, r -> text("${i + 1}.  ${r.s}   (${r.w})   ${r.d}", CX, 312f + i * 22, 15f, if (i == g.lastRank) 0xffd24a else 0xdddddd) }
        uiBtn(CX - 110, 480f, 200f, 44f, "RETRY") { if (g.overT > 0.4f) g.startRun(g.mode) }; uiBtn(CX + 110, 480f, 200f, 44f, "MAIN MENU") { g.goTitle() }
    }
    fun dispose() { sb.dispose(); font.dispose(); glowT.dispose(); px.dispose(); circ.dispose(); ringT.dispose() }
}
