package com.shadow.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.ScreenUtils
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Shared little models (shadows, shuriken, hazard marks, props). */
object Shapes {
    lateinit var blob: Model; lateinit var shuriken: Model; lateinit var disc: Model; lateinit var ring: Model; lateinit var line: Model
    lateinit var gem: Model; lateinit var barrel: Model; lateinit var lantern: Model; lateinit var bambooProp: Model; lateinit var pickup: Model; lateinit var bolt: Model
    fun init() {
        var k = Baker(); k.disc(0f, 0.03f, 0f, 1f, 0x000000, 20); blob = k.end()
        k = Baker(); k.cyl(0f, 0f, 0f, 0.3f, 0.04f, 0xffffff, 4); k.cyl(0f, 0f, 0f, 0.3f, 0.04f, 0xffffff, 4, ry = PIf / 4); shuriken = k.end()
        k = Baker(); k.disc(0f, 0.07f, 0f, 1f, 0xffffff, 40); disc = k.end()
        k = Baker(); k.ring(0f, 0.08f, 0f, 1f, 0.94f, 0xffffff, 40); ring = k.end()
        k = Baker(); k.box(0f, 0.07f, 13f, 1f, 0.02f, 26f, 0xffffff); line = k.end()
        k = Baker(); k.cyl(0f, 0.55f, 0f, 0.55f, 1.1f, 0x6a3a1a, 10); k.cyl(0f, 0.85f, 0f, 0.57f, 0.18f, 0xcc2a2a, 10); k.cyl(0f, 0.25f, 0f, 0.57f, 0.18f, 0xcc2a2a, 10); barrel = k.end()
        k = Baker(); k.cyl(0f, 1.1f, 0f, 0.08f, 2.2f, 0x3a2a1a, 6); k.box(0f, 2.4f, 0f, 0.5f, 0.6f, 0.5f, 0xffc060); lantern = k.end()
        k = Baker(); for ((ox, oz, h) in listOf(Triple(0f, 0f, 1f), Triple(0.3f, 0.2f, 0.85f), Triple(-0.28f, 0.1f, 0.95f))) k.cyl(ox, 1.8f * h, oz, 0.12f, 3.6f * h, 0x3f8a5a, 6); bambooProp = k.end()
        k = Baker(); k.cone(0f, 1.3f, 0f, 0.35f, 0.5f, 0xffd24a, 4); k.cone(0f, 0.9f, 0f, 0.35f, 0.5f, 0xffd24a, 4, rx = PIf); pickup = k.end()
        k = Baker(); k.cyl(0f, 8f, 0f, 0.25f, 16f, 0xcdf3ff, 8); bolt = k.end()
        k = Baker(); k.cone(0f, 0.16f, 0f, 0.16f, 0.32f, 0x6ae6ff, 4); k.cone(0f, -0.16f, 0f, 0.16f, 0.32f, 0x3aaad0, 4, rx = PIf); gem = k.end()
    }
}

/** Draws the 3D world for a [Game]. */
class SceneRenderer(val g: Game) {
    val batch = ModelBatch(); var env = Environment(); private var charEnv = Environment(); private val rim = DirectionalLight()
    private val rimV = Vector3(); val cam = PerspectiveCamera(55f, 1280f, 600f)
    private val sr = ShapeRenderer()
    private val camTarget = Vector3(); private val tmp = Vector3()
    var camDist = 9.5f; private var camPitch = 0.55f
    private val stars = Array(220) { Vector3(Rand.plainRange(-1f, 1f), Rand.plainRange(0.05f, 1f), Rand.plainRange(-1f, 1f)).nor() }
    // screen-space weather
    private val weather = Array(380) { floatArrayOf(Rand.plainRange(-34f, 34f), Rand.plainRange(0f, 22f), Rand.plainRange(-34f, 34f), Rand.plainRange(0f, 6.28f)) }
    private var appliedMap = ""
    private class GhostCopy(val props: List<Prop3>) { var life = 0.28f }
    private val ghosts = ArrayList<GhostCopy>()
    private val bp = Vector3(); private val bq = Vector3()
    private val ground get() = g.world.groundInst

    init { cam.near = 0.3f; cam.far = 130f }

    private fun applyMap() {
        val d = g.world.def; appliedMap = d.id
        val amb = colorOf(d.ambient); env.set(ColorAttribute(ColorAttribute.AmbientLight, amb.r * 0.55f, amb.g * 0.55f, amb.b * 0.55f, 1f))
        val sun = colorOf(d.sun); env.set(ColorAttribute(ColorAttribute.Fog, colorOf(d.horizon)))
        env = Environment(); env.set(ColorAttribute(ColorAttribute.AmbientLight, amb.r * 0.34f, amb.g * 0.34f, amb.b * 0.34f, 1f)); env.set(ColorAttribute(ColorAttribute.Fog, colorOf(d.horizon))); env.add(DirectionalLight().set(sun.r * 0.95f, sun.g * 0.95f, sun.b * 0.95f, d.sunDir.x, d.sunDir.y, d.sunDir.z))
        env.add(DirectionalLight().set(amb.r * 0.25f, amb.g * 0.25f, amb.b * 0.25f, -d.sunDir.x, 0.2f, -d.sunDir.z))
        // Characters get their own lighting: brighter ambient, a camera-facing key light and a cool rim light from behind (set every frame).
        charEnv = Environment(); charEnv.set(ColorAttribute(ColorAttribute.AmbientLight, amb.r * 0.5f, amb.g * 0.5f, amb.b * 0.5f, 1f)); charEnv.set(ColorAttribute(ColorAttribute.Fog, colorOf(d.horizon)))
        charEnv.add(DirectionalLight().set(sun.r * 0.8f, sun.g * 0.8f, sun.b * 0.8f, d.sunDir.x, d.sunDir.y, d.sunDir.z))
        val rc = colorOf(d.discColor).lerp(colorOf(0x9b8bff), 0.45f); rim.set(rc.r * 1.15f, rc.g * 1.15f, rc.b * 1.15f, 0f, -0.4f, 1f); charEnv.add(rim)
        cam.far = d.far
    }

    fun resize(w: Int, h: Int) { cam.viewportWidth = w.toFloat(); cam.viewportHeight = h.toFloat(); cam.fieldOfView = if (w < h) 75f else 55f; camDist = if (w < h) 12f else 9.5f; cam.update() }

    private fun updateCamera(dt: Float) {
        val p = g.p
        if (g.state == "title") g.camYaw += dt * 0.25f
        val ty = p.y * 0.5f + 1.5f
        // frame the nearest enemy gently
        if (g.state == "play" && !g.paused) g.nearestEnemy(16f)?.let { g.camYaw += angDiff(atan2(p.x - it.x, p.z - it.z), g.camYaw) * min(1f, dt * 1.4f * (if (g.ctl.camDrag) 0f else 1f)) }
        val title = g.state == "title"; val cp = if (title) 0.3f else camPitch; val cd = if (title) camDist * 1.8f else camDist      // title: wide, low orbit so no prop fills the screen
        val dx = sin(g.camYaw) * cos(cp) * cd; val dy = sin(cp) * cd + 0.6f; val dz = cos(g.camYaw) * cos(cp) * cd
        val k = 1f - kotlin.math.exp(-min(dt, 0.05f) * 9f)
        cam.position.x += (p.x + dx - cam.position.x) * k; cam.position.y += (ty + dy - cam.position.y) * k; cam.position.z += (p.z + dz - cam.position.z) * k
        if (g.shake > 0f && g.settings.shake) cam.position.add(rnd(-1f, 1f) * g.shake * 0.012f, rnd(-1f, 1f) * g.shake * 0.012f, rnd(-1f, 1f) * g.shake * 0.012f)
        cam.up.set(0f, 1f, 0f); cam.lookAt(p.x, ty, p.z)
        val base = if (Gdx.graphics.width < Gdx.graphics.height) 75f else 55f; val cz = if (g.cine > 0f) 7f * min(1f, g.cine / 0.5f) else 0f; val fovT = base - (if (g.slowT > 0f) 12f else 0f) + g.fovKick - cz; cam.fieldOfView += (fovT - cam.fieldOfView) * 0.15f
        cam.update()
    }

    // ----- entity pose (ported from the web version's animateNinja) -----
    private fun pose(e: Ent, enemy: Boolean, time: Float, dt: Float) {
        val T = (e as? Enemy)?.T; val st = e.st
        val speed = hypot(e.vx, e.vz); val moving = e.ground && speed > 0.6f && (if (enemy) st == "walk" else (st == "run" || st == "idle"))
        var legA = 0f; var aR = -0.15f; var aL = 0.15f; var aRz = 0f; var lean = 0f; var crouch = if (e.sneak) 0.3f else 0f; var twist = 0f
        if (moving) { e.run += dt * (6f + speed * 1.4f); legA = sin(e.run) * 0.9f; aR = -0.15f + sin(e.run + PIf) * 0.5f; aL = 0.15f + sin(e.run) * 0.7f; lean = 0.12f }
        if (!e.ground) { legA = 0.6f; lean = 0.1f; aL = -1f }
        when {
            st == "attack" -> { val k = ease(clamp(1f - e.atkT / e.atkDur, 0f, 1f))
                when (e.stage) { 1 -> { aR = lerp(-3.4f, -1.2f, k); twist = lerp(0.6f, -0.6f, k) }; 2 -> { aR = lerp(-0.4f, -3f, k); twist = lerp(-0.6f, 0.6f, k) }; else -> { aR = lerp(-3.4f, -1f, k); twist = k * TAU } }
                lean = max(lean, 0.2f); aL = -0.8f }
            st == "dash" || st == "charge" -> { lean = 0.7f; aR = -2.8f; aL = -2.4f; legA = 0.8f }
            st == "special" && e.sp != null -> { val s = e.sp!!; val k = clamp(s.t / s.dur, 0f, 1f)
                when (s.type) { "rise" -> { aR = lerp(-0.2f, -3.3f, ease(k)); aL = -2.5f; twist = k * TAU; legA = 0.6f; lean = -0.1f }
                    "sweep" -> { aR = -1.57f; aL = -1.2f; crouch = 0.4f; twist = k * TAU; lean = 0.25f }
                    "step" -> { aR = lerp(-3f, -1.2f, ease(k)); lean = 0.5f; aL = -0.9f }
                    else -> { aR = -1.57f; lean = 0.9f; aL = -2.4f; legA = 0.8f } } }
            st == "block" -> { aR = -2.5f; aRz = 0.5f; aL = -1.3f; crouch = 0.12f }
            st == "hurt" || st == "stun" -> { lean = -0.5f; aR = -0.8f; aL = -0.8f }
            st == "windup" -> { aR = if (e.shoot) -1.57f else -3.4f; aL = if (e.shoot) -2.2f else -0.9f; lean = if (e.shoot) 0f else -0.15f; crouch = 0.05f }
            st == "strike" -> { aR = lerp(-3.4f, -1.1f, ease(clamp(1f - e.t / 0.14f, 0f, 1f))); lean = 0.35f; aL = -0.7f }
            st == "recover" -> { aR = -1.1f; lean = 0.15f }
        }
        val dead = st == "dead"; var tilt = 0f; var yOff = 0f
        if (dead) { val k = clamp(e.t * 3f, 0f, 1f); tilt = -k * 1.5f; yOff = -k * 0.3f }
        val flap = if (T?.flying == true) sin(time * 8f + e.seed) * 0.45f + (if (st == "windup") 0.6f else 0f) else 0f
        e.rig.pose(e.x, e.y + yOff, e.z, e.face, tilt, legA, aR, aL, aRz, lean, twist, crouch, sin(time * 2.2f + e.seed) * 0.015f,
            0.1f + (if (st == "dash") -0.2f else 0f) + speed * 0.012f, time, e.seed, flap)
        // tint: white flash on hit, red while an enemy winds up
        val flash = (e.hurtT > 0f && floor(time * 30f).toInt() % 2 == 1) || (e.inv > 0f && !enemy && floor(time * 25f).toInt() % 2 == 1)
        if (flash) e.rig.setTint(0.67f, 0.67f, 0.67f) else if (st == "windup") e.rig.setTint(0.47f, 0.07f, 0.07f) else e.rig.setTint(0f, 0f, 0f)
        var op = 1f
        if (dead) op = clamp(1f - e.fade, 0f, 1f) else if (e is Enemy && e.type == "phantom" && e.ab == "blink" && st == "windup") op = 0.15f
        e.rig.setOpacity(op)
    }

    private fun place(pr: Prop3, x: Float, y: Float, z: Float, sx: Float = 1f, sy: Float = 1f, sz: Float = 1f, ry: Float = 0f) {
        pr.inst.transform.idt().translate(x, y, z).rotateRad(0f, 1f, 0f, ry).scale(sx, sy, sz)
    }

    fun render(dt: Float, time: Float) {
        if (appliedMap != g.world.def.id) applyMap()
        updateCamera(dt)
        val d = g.world.def
        // sky + sun + stars (screen space), then the 3D world on top
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        drawSky(d)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        batch.begin(cam)
        batch.render(ground, env); g.world.insts.forEach { batch.render(it, env) }
        // columns fade when they block the view
        for ((c, pr) in g.world.fades) {
            val ax = cam.position.x; val az = cam.position.z; val vx = g.p.x - ax; val vz = g.p.z - az; val l2 = vx * vx + vz * vz
            val u = clamp(((c.x - ax) * vx + (c.z - az) * vz) / (if (l2 == 0f) 1f else l2), 0f, 1f); val dd = hypot(c.x - (ax + vx * u), c.z - (az + vz * u))
            val tgt = if (dd < 2.2f && u < 0.97f) 0.15f else 1f; pr.opacity(lerp(prOpacity[pr] ?: 1f, tgt, min(1f, dt * 8f)).also { prOpacity[pr] = it }); batch.render(pr.inst, env)
        }
        for ((ri, rad, ph) in g.world.ripples) { val t = (time * 0.45f + ph) % 1f; ri.transform.idt().scale(0.2f + t * rad, 1f, 0.2f + t * rad) }
        g.world.water.forEach { batch.render(it, env) }
        // props, pickups
        for (pr in g.props) { val i = pr.inst ?: Prop3(when (pr.type) { "barrel" -> Shapes.barrel; "lantern" -> Shapes.lantern; else -> Shapes.bambooProp }).also { pr.inst = it }; place(i, pr.x, 0f, pr.z); batch.render(i.inst, env) }
        for (pu in g.pickups) { val i = pu.inst ?: Prop3(Shapes.pickup).also { pu.inst = it }; place(i, pu.x, 0.3f + sin(pu.t * 3f) * 0.15f, pu.z, ry = pu.t * 3f); if (pu.life > 4f || floor(pu.t * 8f).toInt() % 2 == 0) batch.render(i.inst, env) }
        // characters
        // rim light travels from behind the character toward the camera, slightly from the side and above, so edges and shoulders catch light
        run { val fx = cam.direction.x; val fz = cam.direction.z; val l = hypot(fx, fz).coerceAtLeast(0.001f); rimV.set(-fx / l * 0.8f + fz / l * 0.55f, -0.45f, -fz / l * 0.8f - fx / l * 0.55f).nor(); rim.direction.set(rimV) }
        val chars = ArrayList<Ent>(); chars.add(g.p); chars.addAll(g.enemies)
        for (e in chars) {
            pose(e, e !== g.p, time, dt)
            if (e === g.p) captureEffects()
            e.rig.all.forEach { batch.render(it.inst, charEnv) }
            val sh = e.shadow ?: Prop3(Shapes.blob).also { e.shadow = it }; val a = if (e.dead() ) 0f else 0.35f * (1f - clamp(e.y / 4f, 0f, 0.8f)); sh.opacity(max(0.02f, a)); place(sh, e.x, 0f, e.z, e.r * 2.2f, 1f, e.r * 2.2f); if (a > 0f) batch.render(sh.inst, env)
        }
        for (q in g.gems) { val i = q.inst ?: Prop3(Shapes.gem).also { it.paint(0x6ae6ff); q.inst = it }; if (q.life > 4f || floor(q.t * 8f).toInt() % 2 == 0) { place(i, q.x, q.y + sin(q.t * 5f) * 0.05f, q.z, 1.4f, 1.4f, 1.4f, q.t * 3f); batch.render(i.inst, env) } }
        // dash afterimages
        for (gh in ghosts) { gh.life -= dt; val a = clamp(gh.life / 0.28f, 0f, 1f) * 0.5f; gh.props.forEach { it.opacity(max(0.03f, a)); batch.render(it.inst, env) } }
        ghosts.removeAll { it.life <= 0f }
        // projectiles, hazards, trails, decals
        for (s in g.projs) { val i = s.inst ?: Prop3(Shapes.shuriken).also { it.paint(s.color); s.inst = it }; val sc = if (s.big) 2.6f else 1f; place(i, s.x, s.y, s.z, sc, 1f, sc, s.spin); batch.render(i.inst, env) }
        for (h in g.hazards) {
            val i = h.inst ?: Prop3(when (h.kind) { "line" -> Shapes.line; else -> Shapes.disc }).also { it.paint(when (h.kind) { "bolt" -> 0x66ccff; "frost" -> 0x88ddff; "dive" -> 0xffd24a; "line" -> 0xff7a3a; else -> 0xff3b3b }); h.inst = it }
            val a = if (!h.fired) 0.12f + 0.3f * (h.t / h.warn) + 0.1f * sin(h.t * 22f) else max(0f, 0.65f - (h.t - h.warn) * 2.2f)
            i.opacity(clamp(a, 0.02f, 0.9f))
            if (h.kind == "line") { i.inst.transform.idt().translate(h.x, 0f, h.z).rotateRad(0f, 1f, 0f, h.ang).scale(h.r * 2f, 1f, 1f) } else place(i, h.x, 0f, h.z, h.r, 1f, h.r)
            batch.render(i.inst, env)
            if (h.fired && h.kind == "bolt" && h.t < h.warn + 0.25f) { val b = Prop3(Shapes.bolt); b.paint(0xcdf3ff); place(b, h.x, 0f, h.z); batch.render(b.inst, env) }
        }
        for (t in g.trails) { val i = t.inst ?: Prop3(Shapes.ring).also { it.paint(t.color); it.additive(); t.inst = it }; val k = t.life / 0.22f; i.opacity(clamp(0.8f * k, 0.02f, 0.8f)); val sc = (if (t.stage == 3) 3f else 2.4f) * (1f + (1f - k) * 0.25f)
            i.inst.transform.idt().translate(t.x, t.y, t.z).rotateRad(0f, 1f, 0f, t.yaw).rotateRad(0f, 0f, 1f, if (t.stage == 2) 0.7f else if (t.stage == 1) -0.5f else 0f).scale(sc, 1f, sc); batch.render(i.inst, env) }
        for (dc in g.decals) { val i = dc.inst ?: Prop3(Shapes.ring).also { it.paint(dc.color); it.additive(); dc.inst = it }; val k = 1f - dc.life / 0.45f; i.opacity(clamp(0.8f * (1f - k), 0.02f, 0.8f)); place(i, dc.x, 0f, dc.z, 0.6f + k * 1.6f, 1f, 0.6f + k * 1.6f); batch.render(i.inst, env) }
        batch.end()
        drawSwordRibbon(dt)
    }
    // glowing streak behind the blade while the player swings (like the web version's ribbon)
    private fun tri(x1: Float, y1: Float, z1: Float, c1: Color, x2: Float, y2: Float, z2: Float, c2: Color, x3: Float, y3: Float, z3: Float, c3: Color) {
        val r = sr.renderer; r.color(c1); r.vertex(x1, y1, z1); r.color(c2); r.vertex(x2, y2, z2); r.color(c3); r.vertex(x3, y3, z3)
    }
    private val rib = ArrayList<FloatArray>(); private val rp = FloatArray(6)
    private fun drawSwordRibbon(dt: Float) {
        val p = g.p
        if (dt > 0f) {
            if (p.st == "attack" || p.st == "special") { p.rig.bladePoints(rp); rib.add(0, floatArrayOf(rp[0], rp[1], rp[2], rp[3], rp[4], rp[5], 1f)) }
            for (h in rib) h[6] -= dt * 5f
            while (rib.isNotEmpty() && rib[rib.size - 1][6] <= 0f) rib.removeAt(rib.size - 1)
            while (rib.size > 14) rib.removeAt(rib.size - 1)
        }
        if (rib.size < 2) return
        val c = colorOf(g.sword()?.color ?: p.rig.look.scarf)
        Gdx.gl.glEnable(GL20.GL_BLEND); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE); Gdx.gl.glDepthMask(false)
        sr.projectionMatrix = cam.combined; sr.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until rib.size - 1) {
            val a = rib[i]; val b = rib[i + 1]; val fa = Color(c.r + 0.25f, c.g + 0.25f, c.b + 0.25f, a[6].coerceIn(0f, 1f) * 0.9f); val fb = Color(c.r, c.g, c.b, b[6].coerceIn(0f, 1f) * 0.9f)
            tri(a[0], a[1], a[2], fa, a[3], a[4], a[5], fa, b[0], b[1], b[2], fb)
            tri(a[3], a[4], a[5], fa, b[3], b[4], b[5], fb, b[0], b[1], b[2], fb)
        }
        sr.end(); Gdx.gl.glDepthMask(true); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }
    private val prOpacity = HashMap<Prop3, Float>()
    /** After the player is posed: leave an afterimage while dashing and sample the blade for the slash swoosh. */
    private fun captureEffects() {
        if (g.wantGhost) { g.wantGhost = false; val list = g.p.rig.all.map { src -> Prop3(src.model).also { it.inst.transform.set(src.inst.transform); it.paint(0x8a7bff) } }; ghosts.add(GhostCopy(list)) }
        val p = g.p
        if (p.st == "attack" || p.st == "special" || p.st == "dash") {
            val m = p.rig.blade.inst.transform; bp.set(0f, -0.525f, 0f).mul(m); bq.set(0f, 0.525f, 0f).mul(m)
            g.ribbon.add(floatArrayOf(bp.x, bp.y, bp.z, bq.x, bq.y, bq.z, 0.24f)); while (g.ribbon.size > 40) g.ribbon.removeAt(0)
        }
    }
    private fun Ent.dead() = st == "dead" && this !== g.p

    // ----- 2D layers drawn around the 3D world -----
    private fun drawSky(d: MapDef) {
        val w = Gdx.graphics.width.toFloat(); val h = Gdx.graphics.height.toFloat()
        // horizon height on screen: project a far point straight ahead at ground level
        tmp.set(cam.direction.x, 0f, cam.direction.z).nor().scl(500f).add(cam.position.x, 0f, cam.position.z); cam.project(tmp)
        val hy = clamp(tmp.y, 0f, h)
        val top = colorOf(d.skyTop); val mid = colorOf(d.skyMid); val hor = colorOf(d.horizon)
        sr.projectionMatrix = Matrix4().setToOrtho2D(0f, 0f, w, h); sr.begin(ShapeRenderer.ShapeType.Filled)
        sr.rect(0f, 0f, w, hy, hor, hor, hor, hor)
        val bandMid = hy + (h - hy) * 0.45f
        sr.rect(0f, hy, w, bandMid - hy, hor, hor, mid, mid); sr.rect(0f, bandMid, w, h - bandMid, mid, mid, top, top)
        if (d.stars) { sr.color = Color(1f, 1f, 1f, 0.9f); for (s in stars) { tmp.set(s).scl(400f).add(cam.position); if (cam.frustum.pointInFrustum(tmp)) { cam.project(tmp); if (tmp.y > hy + 4) sr.rect(tmp.x, tmp.y, 2f, 2f) } } }
        tmp.set(d.discDir).nor().scl(400f).add(cam.position)
        if (cam.frustum.pointInFrustum(tmp)) { cam.project(tmp); val c = colorOf(d.discColor); val rad = h * 0.07f
            for (i in 4 downTo 1) { sr.color = Color(c.r, c.g, c.b, 0.07f); sr.circle(tmp.x, tmp.y, rad * (1f + i * 0.55f), 28) }; sr.color = c; sr.circle(tmp.x, tmp.y, rad, 28) }
        sr.end()
    }
    /** Weather (snow / fireflies) and particles are drawn in screen space after the 3D pass. */
    fun drawParticles(dt: Float, time: Float, toLogical: (Float, Float) -> Unit) {}
    fun projectToScreen(x: Float, y: Float, z: Float, out: Vector3): Boolean { out.set(x, y, z); if (!cam.frustum.pointInFrustum(out)) return false; cam.project(out); return true }
    fun weatherPoints(dt: Float, time: Float): Array<FloatArray>? {
        val kind = g.world.def.particles ?: return null
        for (wp in weather) { if (kind == "snow") { wp[1] -= dt * 2.6f; wp[0] += sin(time * 0.7f + wp[3]) * dt * 0.8f; if (wp[1] < 0f) wp[1] += 22f } else { /* fireflies drift */ wp[3] += dt * 0.4f } }
        return weather
    }
    fun dispose() { batch.dispose(); sr.dispose() }
}
