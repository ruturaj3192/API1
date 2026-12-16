package com.shadow.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class Collider(val x: Float, val z: Float, val r: Float)
class Zone(val type: String, val x: Float, val z: Float, val r: Float)

class MapDef(
    val id: String, val name: String, val twist: String,
    val skyTop: Int, val skyMid: Int, val horizon: Int,        // sky gradient; the horizon colour is also the fog colour
    val ambient: Int, val sun: Int, val sunDir: Vector3,
    val discColor: Int, val discDir: Vector3, val ground: String, val ring: Int, val lightR: Float,
    val stars: Boolean, val far: Float, val slippery: Boolean = false, val particles: String? = null,
)

val MAP_ORDER = listOf("bamboo", "mountain", "castle", "reeds")
val MAPS: Map<String, MapDef> = listOf(
    MapDef("bamboo", "Bamboo Courtyard", "Lantern-lit courtyard — the classic", 0x070716, 0x261b45, 0x4a3560, 0x8a86c0, 0xb8c0ff, Vector3(0.45f, -0.7f, 0.5f), 0xfff1cf, Vector3(-0.3f, 0.45f, -1f), "courtyard", 0x7d6bff, 6.5f, true, 130f),
    MapDef("mountain", "Mountain Pass", "Snow: slippery footing · boulders give cover", 0x0b1530, 0x35557f, 0xb8a0b0, 0xa8bcd8, 0xffe0cc, Vector3(0.6f, -0.6f, 0.4f), 0xfff0e0, Vector3(-0.55f, 0.22f, -1f), "snow", 0x8fd0ff, 5.2f, false, 150f, slippery = true, particles = "snow"),
    MapDef("castle", "Castle Keep", "Stone columns block shots & sight · torch-lit", 0x120810, 0x4a1a2a, 0x8a3a30, 0xb08878, 0xffb890, Vector3(-0.4f, -0.5f, 0.7f), 0xffa060, Vector3(0.3f, 0.2f, -1f), "castle", 0xff7a4a, 8f, false, 130f),
    MapDef("reeds", "Reed Marsh", "Shallow water slows you · tall reeds hide you", 0x061a20, 0x1a4a4a, 0x4a6a58, 0x90c0a8, 0xcfffe8, Vector3(-0.4f, -0.7f, 0.5f), 0xf0ffd0, Vector3(0.4f, 0.4f, -1f), "marsh", 0x6aff9a, 5.5f, true, 80f, particles = "fireflies"),
).associateBy { it.id }

/** Everything that makes up a map: baked scenery meshes, obstacles, zones and light spots. */
class MapWorld(val def: MapDef, perf: Boolean) {
    val models = ArrayList<Model>(); val insts = ArrayList<ModelInstance>(); val water = ArrayList<ModelInstance>()
    val colliders = ArrayList<Collider>(); val zones = ArrayList<Zone>(); val lamps = ArrayList<FloatArray>()
    val fades = ArrayList<Pair<Collider, Prop3>>(); val ripples = ArrayList<Triple<ModelInstance, Float, Float>>()
    lateinit var groundInst: ModelInstance; private lateinit var groundTex: Texture
    private val q = if (perf) 0.7f else 1f
    private val glowPool = Baker(emissive = true, alpha = 0.06f, emissiveColor = 0xc8782a)
    private val r = java.util.Random(1234)
    private fun rr(a: Float, b: Float) = a + r.nextFloat() * (b - a)

    private fun add(m: Model): ModelInstance { models.add(m); val i = ModelInstance(m); insts.add(i); return i }

    init {
        makeGround()
        val k = Baker(); val glow = Baker(emissive = true)
        // arena boundary ring is on every map
        k.ring(0f, 0.04f, 0f, ARENA + 0.4f, ARENA, def.ring); k.ring(0f, 0.04f, 0f, 8f, 7.8f, def.ring)
        when (def.id) { "bamboo" -> bamboo(k, glow); "mountain" -> mountain(k, glow); "castle" -> castle(k, glow); "reeds" -> reeds(k, glow) }
        add(k.end()); add(glow.end()); add(glowPool.end())
    }

    private fun makeGround() {
        val pm = Pixmap(256, 256, Pixmap.Format.RGBA8888); var rep = 20f
        fun fillCircle(c: Int, a: Float, x: Int, y: Int, rad: Int) { pm.setColor(colorOf(c, a)); pm.fillCircle(x, y, rad) }
        fun rnd256() = r.nextInt(256)
        when (def.ground) {
            "courtyard" -> { pm.setColor(colorOf(0x2a2540)); pm.fill(); for (i in 0 until 4) for (j in 0 until 4) { val v = 50 + r.nextInt(16); pm.setColor(colorOf((v shl 16) or ((v - 2) shl 8) or (v + 22))); pm.fillRectangle(i * 64 + 3, j * 64 + 3, 58, 58) } }
            "snow" -> { rep = 14f; pm.setColor(colorOf(0xb8c6dc)); pm.fill(); repeat(700) { val v = 200 + r.nextInt(55); fillCircle((v shl 16) or (minOf(v + 4, 255) shl 8) or 255, 0.15f + r.nextFloat() * 0.3f, rnd256(), rnd256(), 1 + r.nextInt(7)) }; repeat(50) { fillCircle(0x788caa, 0.25f, rnd256(), rnd256(), 6 + r.nextInt(14)) } }
            "castle" -> { rep = 12f; pm.setColor(colorOf(0x2a2830)); pm.fill(); for (j in 0 until 4) { var px = if (j % 2 == 1) -32 else 0; while (px < 256) { val w = 60 + r.nextInt(40); val v = 62 + r.nextInt(20); pm.setColor(colorOf((v shl 16) or ((v - 2) shl 8) or (v + 6))); pm.fillRectangle(px + 2, j * 64 + 2, w - 4, 60); px += w } } }
            else -> { rep = 16f; pm.setColor(colorOf(0x26361f)); pm.fill(); repeat(260) { val g = 40 + r.nextInt(28); fillCircle(((g * 7 / 10) shl 16) or ((g + 12) shl 8) or (g / 2), 0.12f + r.nextFloat() * 0.25f, rnd256(), rnd256(), 3 + r.nextInt(11)) }; repeat(100) { fillCircle(0x3c301c, 0.4f, rnd256(), rnd256(), 3 + r.nextInt(9)) } }
        }
        groundTex = Texture(pm, true).apply { setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat); setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear) }
        pm.dispose()
        val mb = ModelBuilder(); mb.begin()
        val ta = TextureAttribute.createDiffuse(groundTex)
        val part = mb.part("g", GL20.GL_TRIANGLES, (Usage.Position or Usage.Normal or Usage.TextureCoordinates).toLong(), Material(ta, ColorAttribute.createDiffuse(Color.WHITE), com.badlogic.gdx.graphics.g3d.attributes.IntAttribute.createCullFace(GL20.GL_NONE)))
        // Fog is computed per vertex in libGDX, so the floor must be a fine polar grid (a single quad would be fogged flat).
        val h = def.far * 1.05f; val tile = 180f / rep; val rings = 16; val segs = 56
        val vi = com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder.VertexInfo(); val idx = ShortArray((rings * segs) + 1)
        fun vert(x: Float, z: Float): Short = part.vertex(vi.set(null, null, null, null).setPos(x, 0f, z).setNor(0f, 1f, 0f).setUV(x / tile, z / tile))
        val center = vert(0f, 0f); val ringStart = IntArray(rings + 1)
        var n = 1
        for (rg in 1..rings) { val rad = h * (rg.toFloat() / rings).let { it * it }; ringStart[rg] = n; for (s in 0 until segs) { val a = s.toFloat() / segs * TAU; vert(cos(a) * rad, sin(a) * rad); n++ } }
        for (s in 0 until segs) part.triangle(center, (ringStart[1] + (s + 1) % segs).toShort(), (ringStart[1] + s).toShort())
        for (rg in 1 until rings) for (s in 0 until segs) {
            val a = (ringStart[rg] + s).toShort(); val b = (ringStart[rg] + (s + 1) % segs).toShort(); val c = (ringStart[rg + 1] + s).toShort(); val d = (ringStart[rg + 1] + (s + 1) % segs).toShort()
            part.triangle(a, b, c); part.triangle(b, d, c)
        }
        val m = mb.end(); models.add(m); groundInst = ModelInstance(m)
    }

    private fun lamp(g: Baker, x: Float, z: Float, y: Float, color: Int) { g.sphere(x, y, z, 0.3f, color); lamps.add(floatArrayOf(x, z)); for ((i, rad) in floatArrayOf(4.6f, 3.8f, 3.0f, 2.2f, 1.4f, 0.7f).withIndex()) glowPool.disc(x, 0.06f + i * 0.004f, z, rad, color, 28) }
    private fun farCones(k: Baker, n: Int, rMin: Float, rMax: Float, hMin: Float, hMax: Float, color: Int, wMin: Float, wMax: Float, radius: Float, snow: Boolean = false) {
        for (i in 0 until n) {
            val a = i.toFloat() / n * TAU + rr(-0.1f, 0.1f); val h = rr(hMin, hMax); val w = rr(wMin, wMax); val d = radius + rr(rMin, rMax)
            val px = cos(a) * d; val pz = sin(a) * d; k.cone(px, h / 2 - 4, pz, w, h, color, 7)
            if (snow) { val ch = h * 0.4f; k.cone(px, h - 4 - ch / 2, pz, w * 0.4f, ch, 0xeef4ff, 7) }
        }
    }

    private fun bamboo(k: Baker, g: Baker) {
        for (i in 0 until 12) {
            val a = i / 12f * TAU; val px = cos(a) * (ARENA + 1.4f); val pz = sin(a) * (ARENA + 1.4f)
            k.box(px, 1.2f, pz, 0.8f, 2.4f, 0.8f, 0x2c2a3c); lamp(g, px, pz, 2.8f, 0xffc060)
        }
        for (i in 0 until (110 * q).toInt()) { val a = rr(0f, TAU); val rad = rr(ARENA + 3.5f, 48f); val h = rr(10f, 24f); k.cyl(cos(a) * rad, h / 2, sin(a) * rad, 0.13f, h, 0x1f4a35, 5) }
        farCones(k, 14, -8f, 8f, 40f, 90f, 0x1d1538, 30f, 55f, 88f)
    }

    private fun mountain(k: Baker, g: Baker) {
        farCones(k, 13, 0f, 20f, 70f, 130f, 0x6a7a9c, 35f, 60f, 95f, snow = true)
        for (i in 0 until (80 * q).toInt()) {
            val a = rr(0f, TAU); val rad = rr(ARENA + 3f, 46f); val s = rr(0.8f, 1.8f); val x = cos(a) * rad; val z = sin(a) * rad
            k.cyl(x, 0.7f * s, z, 0.17f * s, 1.4f * s, 0x4a3a2a, 6); k.cone(x, 2.5f * s, z, 1.5f * s, 2.6f * s, 0x1d3a38, 7); k.cone(x, 3.9f * s, z, 1.15f * s, 2.2f * s, 0x1d3a38, 7); k.cone(x, 5.1f * s, z, 0.8f * s, 1.8f * s, 0xdfe9f5, 7)
        }
        for ((bx, bz, br) in listOf(Triple(8f, -4f, 1.5f), Triple(-9f, 2f, 1.3f), Triple(3f, -10f, 1.8f), Triple(-4f, -8f, 1.2f), Triple(11f, 6f, 1.4f), Triple(-11f, -5f, 1.6f))) {
            k.sphere(bx, br * 0.6f, bz, br, 0x7a8494, 0.8f, 8); k.sphere(bx, br * 1.15f, bz, br * 0.7f, 0xeef4ff, 0.4f, 8); colliders.add(Collider(bx, bz, br * 0.95f))
        }
        for (i in 0 until 3) { val a = i / 3f * TAU + 0.5f; val x = cos(a) * 13; val z = sin(a) * 13; g.cone(x, 0.6f, z, 0.4f, 1.0f, 0xff9a30, 7); k.cyl(x, 0.1f, z, 0.55f, 0.2f, 0x3a2a1a); lamps.add(floatArrayOf(x, z)) }
    }

    private fun castle(k: Baker, g: Baker) {
        val n = 48; val rad = 20.5f
        for (i in 0 until n) { val a = i.toFloat() / n * TAU; val x = cos(a) * rad; val z = sin(a) * rad; val ry = -a - PIf / 2; k.box(x, 1.7f, z, 2.8f, 3.4f, 1.6f, 0x5a5662, ry); k.box(x, 3.85f, z, 1.2f, 0.9f, 1.6f, 0x5a5662, ry) }
        for (c in 0 until 4) {
            val a = PIf / 4 + c * PIf / 2; val x = cos(a) * 24; val z = sin(a) * 24
            k.cyl(x, 5.5f, z, 3.4f, 11f, 0x5a5662, 12); k.cone(x, 13.3f, z, 4.2f, 4.6f, 0x7a2a2a, 12); lamp(g, x - cos(a) * 3.5f, z - sin(a) * 3.5f, 6f, 0xff9a30)
        }
        k.disc(0f, 0.03f, 0f, 5.6f, 0x6a6672, 40); k.ring(0f, 0.05f, 0f, 5.9f, 5.6f, 0xc8a060, 40)
        for (c in 0 until 6) {
            val a = c * PIf / 3 + 0.35f; val x = cos(a) * 9.5f; val z = sin(a) * 9.5f
            val cb = Baker(); cb.cyl(0f, 3f, 0f, 0.85f, 6f, 0x5a5662, 12); cb.box(0f, 0.25f, 0f, 2.1f, 0.5f, 2.1f, 0x3a3640); cb.box(0f, 6.25f, 0f, 2.1f, 0.5f, 2.1f, 0x3a3640)
            val m = cb.end(); models.add(m); val pr = Prop3(m); pr.inst.transform.setToTranslation(x, 0f, z); val col = Collider(x, z, 1.05f); colliders.add(col); fades.add(col to pr)
            lamp(g, x * 0.9f, z * 0.9f, 3.3f, 0xff9a30)
        }
        for (c in 0 until 12) { val a = c / 12f * TAU + 0.26f; val x = cos(a) * 19.5f; val z = sin(a) * 19.5f; k.box(x, 3.0f, z, 1.4f, 3.4f, 0.06f, if (c % 2 == 1) 0x8a1a1a else 0x1a2a6a, atan2(-x, -z)) }
        farCones(k, 12, 0f, 14f, 22f, 40f, 0x3a1a2a, 40f, 70f, 100f)
        k.box(20f, 20f, -110f, 26f, 40f, 22f, 0x2a1220); for (dx in floatArrayOf(-14f, 14f)) { k.cyl(20f + dx, 26f, -110f, 5f, 52f, 0x2a1220, 8); k.cone(20f + dx, 58f, -110f, 6.5f, 12f, 0x34182a, 8) }
    }

    private fun reeds(k: Baker, g: Baker) {
        val pools = listOf(Triple(5f, -3f, 3f), Triple(-7f, -5f, 3.5f), Triple(-2f, -11f, 3f), Triple(9f, 6f, 2.8f), Triple(-10f, 5f, 3f))
        val wb = Baker(alpha = 0.78f); for ((x, z, rad) in pools) { wb.disc(x, 0.05f, z, rad, 0x2a6a7a, 28); zones.add(Zone("water", x, z, rad)) }
        val wm = wb.end(); models.add(wm); water.add(ModelInstance(wm))
        for ((i, p) in pools.withIndex()) { val rb = Baker(alpha = 0.5f); rb.ring(p.first, 0.07f, p.second, 1f, 0.9f, 0xcff6ff, 24); val rm = rb.end(); models.add(rm); val ri = ModelInstance(rm); ripples.add(Triple(ri, p.third, i * 0.37f)); water.add(ri) }
        val clumps = listOf(-5f to -1f, 6f to 3f, 0f to -6f, -8f to 9f, 8f to -9f)
        for ((cx, cz) in clumps) { zones.add(Zone("reeds", cx, cz, 2.6f)); for (i in 0 until (26 * q).toInt()) { val a = rr(0f, TAU); val rad = sqrt(r.nextFloat()) * 2.4f; val h = rr(2.2f, 3.0f); val x = cx + cos(a) * rad; val z = cz + sin(a) * rad; k.cyl(x, h / 2, z, 0.05f, h, 0x6a8a3a, 4); if (i % 3 == 0) k.cyl(x, h - 0.2f, z, 0.09f, 0.5f, 0x4a3018, 6) } }
        for (i in 0 until (230 * q).toInt()) { val a = rr(0f, TAU); val rad = rr(ARENA + 2f, 44f); val h = rr(3f, 6.5f); val x = cos(a) * rad; val z = sin(a) * rad; k.cyl(x, h / 2, z, 0.05f, h, 0x6a8a3a, 4); if (i % 3 == 0) k.cyl(x, h - 0.2f, z, 0.09f, 0.5f, 0x4a3018, 6) }
        for (i in 0 until 4) { val a = i / 4f * TAU + 0.4f; val x = cos(a) * (ARENA + 1.3f); val z = sin(a) * (ARENA + 1.3f); k.cyl(x, 1.5f, z, 0.1f, 3f, 0x4a3a28, 6); lamp(g, x, z, 3.1f, 0xffd070) }
        farCones(k, 12, 0f, 10f, 12f, 26f, 0x1f3a30, 40f, 70f, 70f)
    }

    fun zoneAt(x: Float, z: Float): String? { for (q in zones) if (hyp(q.x - x, q.z - z) < q.r) return q.type; return null }
    fun dispose() { models.forEach { it.dispose() }; groundTex.dispose() }
}
