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
    val stars: Boolean, val far: Float, val slippery: Boolean = false, val particles: String? = null, val arena: Float = ARENA,
)
class Platform(val x: Float, val z: Float, val hw: Float, val hd: Float, val top: Float)

val MAP_ORDER = listOf("bamboo", "mountain", "castle", "reeds", "city", "village", "dojo", "xmas")
val MAPS: Map<String, MapDef> = listOf(
    MapDef("bamboo", "Bamboo Courtyard", "Lantern-lit courtyard — the classic", 0x070716, 0x261b45, 0x4a3560, 0x8a86c0, 0xb8c0ff, Vector3(0.45f, -0.7f, 0.5f), 0xfff1cf, Vector3(-0.3f, 0.45f, -1f), "courtyard", 0x7d6bff, 6.5f, true, 130f),
    MapDef("mountain", "Mountain Pass", "Snow: slippery footing · boulders give cover", 0x0b1530, 0x35557f, 0xb8a0b0, 0xa8bcd8, 0xffe0cc, Vector3(0.6f, -0.6f, 0.4f), 0xfff0e0, Vector3(-0.55f, 0.22f, -1f), "snow", 0x8fd0ff, 5.2f, false, 150f, slippery = true, particles = "snow"),
    MapDef("castle", "Castle Keep", "Stone columns block shots & sight · torch-lit", 0x120810, 0x4a1a2a, 0x8a3a30, 0xb08878, 0xffb890, Vector3(-0.4f, -0.5f, 0.7f), 0xffa060, Vector3(0.3f, 0.2f, -1f), "castle", 0xff7a4a, 8f, false, 130f),
    MapDef("reeds", "Reed Marsh", "Shallow water slows you · tall reeds hide you", 0x061a20, 0x1a4a4a, 0x4a6a58, 0x90c0a8, 0xcfffe8, Vector3(-0.4f, -0.7f, 0.5f), 0xf0ffd0, Vector3(0.4f, 0.4f, -1f), "marsh", 0x6aff9a, 5.5f, true, 80f, particles = "fireflies"),
    MapDef("city", "Neon City", "Open streets · hop crates, containers and rooftops to dodge", 0x050818, 0x1a1840, 0x6a3a6a, 0x9a9ac8, 0x9890d8, Vector3(0.4f, -0.7f, 0.5f), 0xff9ae0, Vector3(-0.3f, 0.4f, -1f), "asphalt", 0xff4ad0, 9f, true, 150f, arena = 30f),
    MapDef("village", "Moonlit Village", "Sleeping houses · market stalls and a well to hide behind", 0x080c20, 0x1c2a58, 0x5a6490, 0x9aa8d8, 0xc8d4ff, Vector3(0.4f, -0.7f, 0.4f), 0xe8f0ff, Vector3(-0.35f, 0.5f, -1f), "cobble", 0xffc870, 7f, true, 120f, particles = "fireflies"),
    MapDef("dojo", "Dragon Dojo", "Polished wood floor · a great pagoda watches the fight", 0x1a0a20, 0x5a2a4a, 0xc0705a, 0xd8a8a0, 0xffd0a8, Vector3(-0.5f, -0.45f, 0.6f), 0xffb070, Vector3(0.2f, 0.18f, -1f), "wood", 0xffa860, 7.5f, false, 130f),
    MapDef("xmas", "Frosty Festival", "Christmas event · snow, gifts, snowmen and glowing trees", 0x08182a, 0x1c4a5a, 0x7a9ab0, 0xb0c8e0, 0xe8f0ff, Vector3(0.5f, -0.65f, 0.4f), 0xfff0d8, Vector3(-0.4f, 0.4f, -1f), "snow", 0xff6a6a, 6.5f, true, 130f, particles = "snow"),
).associateBy { it.id }

/** Everything that makes up a map: baked scenery meshes, obstacles, zones and light spots. */
class MapWorld(val def: MapDef, perf: Boolean) {
    val models = ArrayList<Model>(); val insts = ArrayList<ModelInstance>(); val water = ArrayList<ModelInstance>()
    val colliders = ArrayList<Collider>(); val platforms = ArrayList<Platform>(); val zones = ArrayList<Zone>(); val lamps = ArrayList<FloatArray>()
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
        // no painted borders: the arena simply fades into the scenery
        when (def.id) { "bamboo" -> bamboo(k, glow); "mountain" -> mountain(k, glow); "castle" -> castle(k, glow); "reeds" -> reeds(k, glow); "village" -> village(k, glow); "dojo" -> dojo(k, glow); "xmas" -> xmas(k, glow); "city" -> city(k, glow) }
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
            "asphalt" -> { rep = 10f; pm.setColor(colorOf(0x23232e)); pm.fill(); repeat(900) { val v = 36 + r.nextInt(18); fillCircle((v shl 16) or (v shl 8) or (v + 10), 0.35f, rnd256(), rnd256(), 1 + r.nextInt(3)) }; pm.setColor(colorOf(0x6a6a50)); for (i in 0 until 4) pm.fillRectangle(i * 64 + 20, 124, 24, 8); pm.setColor(colorOf(0x1a1a22)); pm.drawLine(0, 0, 256, 0); pm.drawLine(0, 255, 256, 255) }
            "cobble" -> { rep = 12f; pm.setColor(colorOf(0x23212a)); pm.fill(); repeat(420) { val v = 46 + r.nextInt(22); pm.setColor(colorOf((v shl 16) or ((v - 3) shl 8) or (v + 8))); val w = 9 + r.nextInt(10); val h = 8 + r.nextInt(9); pm.fillRectangle(rnd256() - w / 2, rnd256() - h / 2, w, h) }; repeat(40) { fillCircle(0x14131a, 0.35f, rnd256(), rnd256(), 2 + r.nextInt(5)) } }
            "wood" -> { rep = 10f; pm.setColor(colorOf(0x2a1a12)); pm.fill(); for (j in 0 until 8) { val v = 70 + r.nextInt(30); pm.setColor(colorOf((v shl 16) or ((v * 6 / 10) shl 8) or (v * 3 / 10))); pm.fillRectangle(0, j * 32 + 2, 256, 28); repeat(5) { pm.setColor(colorOf(0x1e120c)); pm.drawLine(rnd256(), j * 32 + 4 + r.nextInt(24), rnd256(), j * 32 + 4 + r.nextInt(24)) } } }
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

    /** A little house: walls, a pyramid roof and glowing windows facing the arena. */
    private fun house(k: Baker, g: Baker, x: Float, z: Float, w: Float, d: Float, h: Float, wall: Int, roof: Int, lit: Boolean = true) {
        val ry = atan2(-x, -z); val fx = -x / hyp(x, z); val fz = -z / hyp(x, z)
        k.box(x, h / 2, z, w, h, d, wall, ry); k.box(x, h + 0.12f, z, w + 0.5f, 0.24f, d + 0.5f, 0x2a1c14, ry)
        k.cone(x, h + 0.24f + h * 0.32f, z, hyp(w, d) * 0.62f, h * 0.64f, roof, 4, ry + PIf / 4)
        k.box(x - fx * 0f + fz * w * 0.25f, h * 0.35f, z + fz * 0f - fx * w * 0.25f, w * 0.22f, h * 0.7f, d + 0.04f, 0x3a2418, ry)
        if (lit) { val ox = fx * (d / 2 + 0.03f); val oz = fz * (d / 2 + 0.03f)
            for (s in floatArrayOf(-0.28f, 0.28f)) g.box(x + ox - fz * w * s, h * 0.6f, z + oz + fx * w * s, w * 0.18f, h * 0.25f, 0.06f, 0xffc060, ry) }
    }
    private fun pagoda(k: Baker, g: Baker, x: Float, z: Float, tiers: Int, base: Float, wall: Int, roof: Int) {
        var y = 0f; var s = base
        k.box(x, 0.4f, z, base * 1.5f, 0.8f, base * 1.5f, 0x3a3640); y = 0.8f
        for (t in 0 until tiers) {
            val th = 3.2f; k.box(x, y + th / 2, z, s, th, s, wall); g.box(x, y + th * 0.55f, z, s * 0.4f, th * 0.35f, s + 0.06f, 0xffc060); g.box(x, y + th * 0.55f, z, s + 0.06f, th * 0.35f, s * 0.4f, 0xffc060)
            k.cone(x, y + th + 0.9f, z, s * 1.2f, 1.8f, roof, 4, PIf / 4); y += th + 1.2f; s *= 0.8f
        }
        k.cyl(x, y + 1.4f, z, 0.15f, 2.8f, 0xd8b040, 6); g.sphere(x, y + 2.9f, z, 0.35f, 0xffd060)
    }
    private fun torii(k: Baker, x: Float, z: Float, w: Float, h: Float, color: Int) {
        val ry = atan2(-x, -z); val ax = kotlin.math.cos(ry); val az = -kotlin.math.sin(ry)
        for (s in floatArrayOf(-1f, 1f)) k.cyl(x + ax * w / 2 * s, h / 2, z + az * w / 2 * s, 0.3f, h, color, 8)
        k.box(x, h - 0.3f, z, w + 1.6f, 0.35f, 0.6f, 0x1a1218, ry); k.box(x, h - 1.2f, z, w + 0.4f, 0.3f, 0.4f, color, ry)
    }

    private fun xmasTree(k: Baker, g: Baker, x: Float, z: Float, s: Float) {
        k.cyl(x, 0.6f * s, z, 0.35f * s, 1.2f * s, 0x4a2e1a, 6)
        for (t in 0 until 4) { val ty = (1.6f + t * 1.5f) * s; val rad = (2.3f - t * 0.5f) * s; k.cone(x, ty + 0.9f * s, z, rad, 2.4f * s, 0x1d6a3a, 9); k.cone(x, ty + 1.5f * s, z, rad * 0.55f, 1.2f * s, 0xeef4ff, 9) }
        g.sphere(x, 8.3f * s, z, 0.4f * s, 0xffe060)
        val cols = intArrayOf(0xff4a4a, 0xffd24a, 0x4aa8ff, 0x6aff8a)
        for (i in 0 until 14) { val a = i * 2.4f; val t = (i % 4) * 1.5f + 1.2f; val rad = (2.0f - (i % 4) * 0.5f) * s * 0.85f; g.sphere(x + cos(a) * rad, (t + 0.9f) * s, z + sin(a) * rad, 0.17f * s, cols[i % 4]) }
    }
    private fun giftBox(k: Baker, x: Float, z: Float, s: Float, color: Int, ribbon: Int) {
        val ry = rr(0f, 1.5f); k.box(x, s / 2, z, s, s, s, color, ry); k.box(x, s / 2, z, s * 1.04f, s * 1.04f, s * 0.2f, ribbon, ry); k.box(x, s / 2, z, s * 0.2f, s * 1.04f, s * 1.04f, ribbon, ry); k.box(x, s + 0.05f, z, s * 0.25f, 0.2f * s, s * 0.25f, ribbon, ry)
    }
    private fun xmas(k: Baker, g: Baker) {
        for (i in 0 until 10) { val a = i / 10f * TAU + 0.15f; val rad = rr(21f, 24f); house(k, g, cos(a) * rad, sin(a) * rad, rr(5f, 7f), rr(4.5f, 5.5f), rr(3f, 4.2f), if (i % 2 == 0) 0x8a5a4a else 0x6a7a8a, 0xf2f6ff) }
        for (i in 0 until 16) { val a = i / 16f * TAU + 0.35f; val rad = rr(29f, 40f); xmasTree(k, g, cos(a) * rad, sin(a) * rad, rr(1.3f, 2.1f)) }
        // the big tree in the middle: the arena's landmark and a pillar of cover
        xmasTree(k, g, 0f, -1.5f, 1.35f); colliders.add(Collider(0f, -1.5f, 1.5f))
        val gc = intArrayOf(0xc23a3a, 0x2a8a4a, 0x3a6ac2, 0xd8a030); val rc = intArrayOf(0xffd24a, 0xff5a5a, 0xffffff, 0x2a8a4a)
        for (i in 0 until 6) { val a = i / 6f * TAU + 0.3f; giftBox(k, cos(a) * 3.4f, -1.5f + sin(a) * 3.4f, rr(0.8f, 1.2f), gc[i % 4], rc[i % 4]) }
        for (i in 0 until 4) { val a = PIf / 4 + i * PIf / 2; val x = cos(a) * 10f; val z = sin(a) * 10f; giftBox(k, x, z, 2.0f, gc[i], rc[i]); colliders.add(Collider(x, z, 1.35f)) }
        for (i in 0 until 5) { val a = i / 5f * TAU + 0.9f; val x = cos(a) * 13.5f; val z = sin(a) * 13.5f
            k.sphere(x, 0.75f, z, 0.9f, 0xf4f8ff); k.sphere(x, 1.9f, z, 0.65f, 0xf4f8ff); k.sphere(x, 2.8f, z, 0.45f, 0xf4f8ff); k.cone(x + sin(a + PIf) * 0.1f, 2.8f, z, 0.1f, 0.6f, 0xff8a2a, 5, rx = 1.5707f)
            k.cyl(x, 3.35f, z, 0.45f, 0.5f, 0x1a1a22, 8); g.sphere(x + 0.15f, 2.9f, z + 0.3f, 0.05f, 0x101018); colliders.add(Collider(x, z, 1.0f)) }
        for (i in 0 until 12) { val a = i / 12f * TAU; val x = cos(a) * 16.2f; val z = sin(a) * 16.2f
            for (b in 0 until 6) k.cyl(x, 0.3f + b * 0.4f, z, 0.1f, 0.4f, if (b % 2 == 0) 0xd02a2a else 0xffffff, 6); k.cyl(x, 2.55f, z, 0.1f, 0.4f, 0xd02a2a, 6, rx = 1.2f); lamp(g, x, z, 2.7f, if (i % 2 == 0) 0xff6a6a else 0x6aff9a) }
        farCones(k, 12, 0f, 18f, 50f, 100f, 0x7a8aac, 35f, 60f, 92f, snow = true)
    }

    /** A solid, standable block: draws a box and registers it as a platform the player can jump onto. */
    private fun plat(k: Baker, x: Float, z: Float, w: Float, d: Float, h: Float, color: Int, trim: Int = 0) {
        k.box(x, h / 2, z, w, h, d, color); if (trim != 0) k.box(x, h - 0.2f, z, w + 0.1f, 0.14f, d + 0.1f, trim)
        platforms.add(Platform(x, z, w / 2, d / 2, h))
    }
    /** Four steps (0.8 → 3.2 high) along one axis: crate, box, container, shop roof. Each is within jump reach of the last. */
    private fun stairs(k: Baker, g: Baker, x: Float, z: Float, alongX: Boolean, dir: Float, tone: Int) {
        val sizes = floatArrayOf(2f, 2.4f, 3.4f, 6.5f); val tops = floatArrayOf(0.8f, 1.6f, 2.4f, 3.2f)
        val cols = intArrayOf(0x7a5a3a, tone, 0x3a5a8a, 0x2c2c3a); var off = 0f
        for (i in 0 until 4) { val half = sizes[i] / 2; off += if (i == 0) 0f else (sizes[i - 1] / 2 + half - 0.15f) * dir
            val px = if (alongX) x + off else x; val pz = if (alongX) z else z + off; val w = if (alongX) sizes[i] else 2.6f; val d = if (alongX) 2.6f else sizes[i]
            plat(k, px, pz, if (i == 3) (if (alongX) sizes[i] else 6.5f) else w, if (i == 3) (if (alongX) 6.5f else sizes[i]) else d, tops[i], cols[i], if (i == 3) 0xff4ad0 else 0)
            if (i == 3) g.box(px, 3.0f, pz, (if (alongX) sizes[i] else 6.5f) + 0.15f, 0.07f, (if (alongX) 6.5f else sizes[i]) + 0.15f, 0xff4ad0)
            if (i == 2) { for (r in 0 until 5) k.box(px + (if (alongX) (r - 2) * 0.62f else 0f), 1.2f, pz + (if (alongX) 0f else (r - 2) * 0.62f), if (alongX) 0.1f else 2.62f, 2.3f, if (alongX) 2.62f else 0.1f, 0x2e4a74) } }
    }
    private fun city(k: Baker, g: Baker) {
        k.disc(0f, 0.03f, 0f, 13f, 0x2c2c3c, 40)
        // a ring of tall buildings closes in the streets: the edge of the map is simply a wall of city
        val n = 30
        for (i in 0 until n) { val a = i.toFloat() / n * TAU + rr(-0.05f, 0.05f); val rad = 35f + rr(0f, 5f); val x = cos(a) * rad; val z = sin(a) * rad; val ry = atan2(-x, -z)
            val w = rr(9f, 13f); val d = rr(8f, 12f); val h = rr(16f, 44f); val tone = 0x1c1c30 + (r.nextInt(5) shl 16) + (r.nextInt(5) shl 8)
            k.box(x, h / 2, z, w, h, d, tone, ry)
            val fx = -x / rad; val fz = -z / rad; val rows = (h / 3.2f).toInt().coerceAtMost((7 * q).toInt() + 2)
            for (row in 0 until rows) for (c in -2..2) if (r.nextFloat() < 0.65f) { val ox = fx * (d / 2 + 0.04f) + (-fz) * c * w * 0.17f; val oz = fz * (d / 2 + 0.04f) + fx * c * w * 0.17f
                g.box(x + ox, 3f + row * (h - 5f) / rows.coerceAtLeast(1), z + oz, 1.3f, 1.2f, 0.06f, if (r.nextFloat() < 0.8f) 0xffd890 else 0x8ae0ff, ry) }
            if (i % 3 == 0) g.box(x + fx * (d / 2 + 0.06f), h * 0.78f, z + fz * (d / 2 + 0.06f), w * 0.7f, 1.2f, 0.1f, if (i % 2 == 0) 0xff4ad0 else 0x4affd8, ry) }
        // mid-distance rooftops you can see (but not reach) and a few towers
        for (i in 0 until 14) { val a = i / 14f * TAU + 0.12f; val rad = 54f + rr(0f, 14f); k.box(cos(a) * rad, 12f, sin(a) * rad, rr(10f, 16f), rr(20f, 40f), rr(10f, 16f), 0x14142a, a) }
        // parkour lines, one in each quarter of the plaza: crate → box → container → shop roof
        stairs(k, g, 13f, -9f, false, 1f, 0x8a6a3a); stairs(k, g, -13f, 9f, false, -1f, 0x6a4a2a)
        stairs(k, g, 9f, 13f, true, -1f, 0x8a3a3a); stairs(k, g, -9f, -13f, true, 1f, 0x3a6a4a)
        // plaza fountain with a wide basin to hop around
        plat(k, 0f, 0f, 4.4f, 4.4f, 0.7f, 0x4a4a5c, 0x6a6a82); k.cyl(0f, 1.4f, 0f, 0.5f, 1.4f, 0x6a6a82, 10); g.sphere(0f, 2.3f, 0f, 0.4f, 0x6affe8)
        // stand-alone hop pieces: crates, dumpsters, benches, cars
        val crate = intArrayOf(0x7a5a3a, 0x6a4a30, 0x8a6a46)
        for ((x, z) in listOf(5f to -8f, -6f to -6f, 7f to 7f, -7f to 8f, 0f to 11f, 1f to -14f, 20f to 2f, -21f to -3f, 17f to 14f, -17f to -15f)) plat(k, x, z, 1.8f, 1.8f, 0.8f + (if ((x + z).toInt() % 2 == 0) 0.8f else 0f), crate[(x.toInt() and 3) % 3])
        for ((x, z) in listOf(-12f to -2f, 11f to 3f, 3f to 17f, -2f to -20f)) { plat(k, x, z, 4.4f, 2.2f, 1.0f, 0x2a6a4a, 0x1a3a2a); k.box(x, 1.12f, z, 4.5f, 0.12f, 2.3f, 0x1a3a2a) }          // dumpsters / cars
        for ((x, z) in listOf(-4f to 6f, 4f to -5f, 12f to -16f, -12f to 16f)) plat(k, x, z, 3.0f, 0.8f, 0.5f, 0x6a5a40)                                                       // benches
        for (i in 0 until 12) { val a = i / 12f * TAU + 0.3f; val x = cos(a) * 20f; val z = sin(a) * 20f; k.cyl(x, 2.4f, z, 0.1f, 4.8f, 0x2c2c3c, 6); lamp(g, x, z, 4.9f, if (i % 2 == 0) 0xff9ae0 else 0x9affea) }
        farCones(k, 0, 0f, 0f, 1f, 1f, 0, 1f, 1f, 1f)
    }

    private fun village(k: Baker, g: Baker) {
        for (i in 0 until 16) { val a = i / 16f * TAU + rr(-0.08f, 0.08f); val rad = rr(23f, 27f); house(k, g, cos(a) * rad, sin(a) * rad, rr(5f, 7.5f), rr(4.5f, 6f), rr(3f, 4.6f), if (i % 3 == 0) 0x7a6650 else 0x6a5a4a, if (i % 2 == 0) 0x3a2a4a else 0x2a3a4a, lit = i % 5 != 2) }
        for (i in 0 until 12) { val a = i / 12f * TAU + 0.2f; val rad = rr(31f, 40f); house(k, g, cos(a) * rad, sin(a) * rad, rr(6f, 9f), rr(5f, 7f), rr(4f, 6f), 0x5a4c40, 0x2a2438, lit = i % 2 == 0) }
        pagoda(k, g, 0f, -44f, 4, 9f, 0x6a3a2a, 0x2a2438)
        torii(k, 0f, 19f, 7f, 7f, 0xc23a2a)
        // the well, in the middle of the square — gives cover
        k.cyl(0f, 0.55f, 0f, 1.6f, 1.1f, 0x6a6672, 14); k.cyl(0f, 0.9f, 0f, 1.25f, 0.4f, 0x14131a, 14); colliders.add(Collider(0f, 0f, 1.7f))
        k.cyl(-1.35f, 2f, 0f, 0.1f, 2.6f, 0x4a3018, 6); k.cyl(1.35f, 2f, 0f, 0.1f, 2.6f, 0x4a3018, 6); k.box(0f, 3.4f, 0f, 3.3f, 0.15f, 1.6f, 0x4a2a1a)
        // market stalls: low, solid, hide-behind
        for (i in 0 until 4) { val a = PIf / 4 + i * PIf / 2; val x = cos(a) * 9.5f; val z = sin(a) * 9.5f; val ry = atan2(-x, -z)
            k.box(x, 0.55f, z, 2.6f, 1.1f, 1.4f, 0x6a4a2a, ry); k.box(x, 2.6f, z, 3.0f, 0.12f, 2.0f, if (i % 2 == 0) 0xa83a3a else 0x3a6aa8, ry, rx = 0.25f)
            for (s in floatArrayOf(-1.3f, 1.3f)) k.cyl(x + cos(ry) * s, 1.4f, z - sin(ry) * s, 0.06f, 2.8f, 0x3a2418, 5)
            colliders.add(Collider(x, z, 1.5f)); lamp(g, x, z, 3.0f, 0xffc060) }
        for (i in 0 until 12) { val a = i / 12f * TAU; lamp(g, cos(a) * 15f, sin(a) * 15f, 2.4f, 0xffc870); val x = cos(a) * 15f; val z = sin(a) * 15f; k.cyl(x, 1.2f, z, 0.07f, 2.4f, 0x2c2a3c, 5) }
        farCones(k, 10, 0f, 14f, 30f, 60f, 0x141a3a, 35f, 60f, 95f)
    }

    private fun dojo(k: Baker, g: Baker) {
        pagoda(k, g, 0f, -38f, 5, 12f, 0x7a2a2a, 0x2a1a22)
        for (s in floatArrayOf(-1f, 1f)) { pagoda(k, g, s * 30f, -26f, 3, 7f, 0x6a2a2a, 0x2a1a22) }
        for (i in 0 until 10) { val a = PIf * 0.15f + i / 9f * PIf * 0.7f; val rad = rr(22f, 24f); val x = -cos(a) * rad; val z = -sin(a) * rad; house(k, g, x, z, rr(7f, 9f), rr(5f, 6f), rr(3.6f, 4.4f), 0xd8c8a8, 0x2a1a22) }
        torii(k, 0f, 18.5f, 9f, 8f, 0xb82a2a); torii(k, -18f, 4f, 7f, 6.5f, 0xb82a2a); torii(k, 18f, 4f, 7f, 6.5f, 0xb82a2a)
        // four wooden pillars to dodge around, banners hanging between them
        for (i in 0 until 4) { val a = PIf / 4 + i * PIf / 2; val x = cos(a) * 8.5f; val z = sin(a) * 8.5f
            val cb = Baker(); cb.cyl(0f, 2.6f, 0f, 0.6f, 5.2f, 0x6a2a1a, 10); cb.box(0f, 0.2f, 0f, 1.7f, 0.4f, 1.7f, 0x2a1a12); cb.box(0f, 5.3f, 0f, 1.7f, 0.4f, 1.7f, 0x2a1a12)
            val m = cb.end(); models.add(m); val pr = Prop3(m); pr.inst.transform.setToTranslation(x, 0f, z); val col = Collider(x, z, 0.8f); colliders.add(col); fades.add(col to pr); lamp(g, x * 0.85f, z * 0.85f, 2.2f, 0xff9a40) }
        for (i in 0 until 8) { val a = i / 8f * TAU + 0.2f; val x = cos(a) * 14.5f; val z = sin(a) * 14.5f; k.cyl(x, 0.6f, z, 0.3f, 1.2f, 0x3a2418, 7); lamp(g, x, z, 1.5f, 0xffb050) }
        for (i in 0 until 14) { val a = i / 14f * TAU; val x = cos(a) * 20f; val z = sin(a) * 20f; k.box(x, 3.4f, z, 1.1f, 3.2f, 0.06f, if (i % 2 == 0) 0x8a1a1a else 0xd8b040, atan2(-x, -z)) }
        farCones(k, 10, 0f, 12f, 40f, 80f, 0x3a1a30, 35f, 60f, 90f)
    }

    private fun bamboo(k: Baker, g: Baker) {
        // a shrine and two tea houses watching from beyond the lanterns
        pagoda(k, g, -30f, -22f, 3, 6f, 0x5a3a2a, 0x2a2440); house(k, g, 28f, -14f, 7f, 5f, 3.4f, 0x6a5a48, 0x2a2440); house(k, g, 22f, 24f, 6f, 5f, 3.2f, 0x6a5a48, 0x2a2440); torii(k, 0f, -24f, 6f, 6.5f, 0xb03a30)
        for (i in 0 until 12) {
            val a = i / 12f * TAU; val px = cos(a) * (ARENA + 1.4f); val pz = sin(a) * (ARENA + 1.4f)
            k.box(px, 1.2f, pz, 0.8f, 2.4f, 0.8f, 0x2c2a3c); lamp(g, px, pz, 2.8f, 0xffc060)
        }
        for (i in 0 until (110 * q).toInt()) { val a = rr(0f, TAU); val rad = rr(ARENA + 3.5f, 48f); val h = rr(10f, 24f); k.cyl(cos(a) * rad, h / 2, sin(a) * rad, 0.13f, h, 0x1f4a35, 5) }
        farCones(k, 14, -8f, 8f, 40f, 90f, 0x1d1538, 30f, 55f, 88f)
    }

    private fun mountain(k: Baker, g: Baker) {
        house(k, g, -26f, -16f, 7f, 5.5f, 3.6f, 0x6a5a4a, 0xdfe9f5); house(k, g, 24f, 18f, 6f, 5f, 3.2f, 0x6a5a4a, 0xdfe9f5); pagoda(k, g, 34f, -22f, 3, 5.5f, 0x5a4a40, 0xdfe9f5)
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
        for ((hx, hz) in listOf(-24f to -14f, 26f to 6f, 12f to -26f)) { house(k, g, hx, hz, 5.5f, 4.5f, 2.6f, 0x5a4a38, 0x3a4a2a); for (s in listOf(-1f, 1f)) k.cyl(hx + s * 2.2f, -0.4f, hz, 0.12f, 1.6f, 0x3a2a18, 5) }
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
