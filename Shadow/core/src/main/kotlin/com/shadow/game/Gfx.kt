package com.shadow.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.ConeShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.EllipseShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.SphereShapeBuilder
import com.badlogic.gdx.math.Matrix4
import kotlin.math.cos
import kotlin.math.sin

/** Bakes simple coloured shapes (boxes, cones, ...) into ONE mesh, so a whole forest or castle is a single draw call. */
class Baker(emissive: Boolean = false, alpha: Float = 1f, emissiveColor: Int = 0xffa040) {
    private val mb = ModelBuilder()
    private val mpb: MeshPartBuilder
    private val m = Matrix4()
    init {
        mb.begin()
        val mat = Material(ColorAttribute.createDiffuse(Color.WHITE))
        if (emissive) mat.set(ColorAttribute.createEmissive(colorOf(emissiveColor)))
        if (alpha < 1f) mat.set(BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, alpha))
        mpb = mb.part("p", GL20.GL_TRIANGLES, (Usage.Position or Usage.Normal or Usage.ColorPacked).toLong(), mat)
    }
    private fun xf(x: Float, y: Float, z: Float, ry: Float, rx: Float, rz: Float, color: Int) {
        m.idt().translate(x, y, z)
        if (ry != 0f) m.rotateRad(0f, 1f, 0f, ry); if (rx != 0f) m.rotateRad(1f, 0f, 0f, rx); if (rz != 0f) m.rotateRad(0f, 0f, 1f, rz)
        mpb.setVertexTransform(m); mpb.setColor(colorOf(color))
    }
    fun box(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, color: Int, ry: Float = 0f, rx: Float = 0f, rz: Float = 0f) { xf(x, y, z, ry, rx, rz, color); BoxShapeBuilder.build(mpb, sx, sy, sz) }
    fun cyl(x: Float, y: Float, z: Float, radius: Float, h: Float, color: Int, div: Int = 8, ry: Float = 0f, rx: Float = 0f, rz: Float = 0f) { xf(x, y, z, ry, rx, rz, color); CylinderShapeBuilder.build(mpb, radius * 2, h, radius * 2, div) }
    fun cone(x: Float, y: Float, z: Float, radius: Float, h: Float, color: Int, div: Int = 8, ry: Float = 0f, rx: Float = 0f, rz: Float = 0f) { xf(x, y, z, ry, rx, rz, color); ConeShapeBuilder.build(mpb, radius * 2, h, radius * 2, div) }
    fun sphere(x: Float, y: Float, z: Float, radius: Float, color: Int, sy: Float = 1f, div: Int = 10) { xf(x, y, z, 0f, 0f, 0f, color); SphereShapeBuilder.build(mpb, radius * 2, radius * 2 * sy, radius * 2, div, div * 3 / 4) }
    fun disc(x: Float, y: Float, z: Float, radius: Float, color: Int, div: Int = 32) { xf(0f, 0f, 0f, 0f, 0f, 0f, color); EllipseShapeBuilder.build(mpb, radius, div, x, y, z, 0f, 1f, 0f) }
    fun ring(x: Float, y: Float, z: Float, rOut: Float, rIn: Float, color: Int, div: Int = 48) { xf(0f, 0f, 0f, 0f, 0f, 0f, color); EllipseShapeBuilder.build(mpb, rOut * 2, rOut * 2, rIn * 2, rIn * 2, div, x, y, z, 0f, 1f, 0f) }
    fun end(): Model { mpb.setVertexTransform(null); return mb.end() }
}

/** Wraps a Model with a tint/opacity that can change every frame. */
class Prop3(val model: Model) {
    val inst = ModelInstance(model)
    private val emis = ColorAttribute.createEmissive(0f, 0f, 0f, 1f)
    private val diff = ColorAttribute.createDiffuse(1f, 1f, 1f, 1f)
    private val blend = BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 1f)
    private var blended = false
    init { inst.materials.forEach { it.set(emis); it.set(diff) } }
    fun tint(r: Float, g: Float, b: Float) { emis.color.set(r, g, b, 1f) }
    /** Colours a plain white shape (hazard circles, shuriken, ...). */
    fun paint(hex: Int) { diff.color.set(colorOf(hex)); emis.color.set(colorOf(hex)).mul(0.6f); emis.color.a = 1f }
    fun unpaint() { diff.color.set(1f, 1f, 1f, 1f); emis.color.set(0f, 0f, 0f, 1f) }
    /** Glowing (additive) blending for slashes and sparks. */
    fun additive() { blend.sourceFunction = GL20.GL_SRC_ALPHA; blend.destFunction = GL20.GL_ONE }
    fun opacity(a: Float) {
        if (a >= 0.99f) { if (blended) { inst.materials.forEach { it.remove(BlendingAttribute.Type) }; blended = false } }
        else { blend.opacity = a; if (!blended) { inst.materials.forEach { it.set(blend) }; blended = true } }
    }
}

// ---------------------------------------------------------------------------------------------------------
// The ninja: a small skeleton made of a few baked meshes (upper body, legs, arms, 4 scarf segments, blade).
// ---------------------------------------------------------------------------------------------------------
class Look(val body: Int, val scarf: Int, val scale: Float, val decor: String? = null) { val key = "$body/$scarf/$scale/$decor" }

class RigModels(val look: Look) {
    val upper: Model; val leg: Model; val armR: Model; val armL: Model; val seg: Model; val blade: Model; val wing: Model?
    init {
        val b = look.body; val s = look.scarf
        var k = Baker()
        k.box(0f, 0.36f, 0f, 0.52f, 0.72f, 0.3f, b); k.box(0f, 0.08f, 0f, 0.55f, 0.1f, 0.33f, s)
        k.sphere(0f, 0.97f, 0.02f, 0.23f, b); k.cyl(0f, 1.06f, 0.02f, 0.245f, 0.07f, s, 14); k.box(0f, 1.0f, 0.2f, 0.3f, 0.06f, 0.06f, 0xe8c9a0)
        decorate(k, look.decor); upper = k.end()
        k = Baker(); k.box(0f, -0.45f, 0f, 0.2f, 0.9f, 0.22f, b); leg = k.end()
        k = Baker(); k.box(0f, -0.31f, 0f, 0.14f, 0.62f, 0.14f, b); k.box(0f, -0.66f, 0f, 0.09f, 0.18f, 0.16f, s); armR = k.end()
        k = Baker(); k.box(0f, -0.31f, 0f, 0.14f, 0.62f, 0.14f, b); armL = k.end()
        k = Baker(); k.box(0f, 0f, -0.15f, 0.14f, 0.04f, 0.3f, s); seg = k.end()
        k = Baker(); k.box(0f, 0f, 0f, 0.04f, 1.05f, 0.1f, 0xdfe6f8); blade = k.end()
        wing = if (look.decor == "tengu") { val w = Baker(); w.box(0.75f, 0f, 0f, 1.5f, 0.05f, 0.8f, 0x1a1a2a); w.end() } else null
    }
    private fun decorate(k: Baker, d: String?) {
        when (d) {
            "oni" -> { k.cone(0.13f, 1.27f, 0.05f, 0.07f, 0.32f, 0xf0e6c8, 6, rz = -0.45f); k.cone(-0.13f, 1.27f, 0.05f, 0.07f, 0.32f, 0xf0e6c8, 6, rz = 0.45f); k.box(0f, 0.72f, 0f, 0.66f, 0.16f, 0.4f, 0x3a1a1a) }
            "phantom" -> { k.cone(0.14f, 1.28f, 0f, 0.1f, 0.36f, 0xffffff, 6, rz = -0.2f); k.cone(-0.14f, 1.28f, 0f, 0.1f, 0.36f, 0xffffff, 6, rz = 0.2f); k.box(0f, 0.15f, -0.4f, 0.18f, 0.18f, 0.75f, 0xffffff, rx = 0.5f) }
            "samurai" -> { k.box(0.4f, 0.78f, 0f, 0.42f, 0.14f, 0.42f, 0x2a2f3c); k.box(-0.4f, 0.78f, 0f, 0.42f, 0.14f, 0.42f, 0x2a2f3c); k.box(0f, 0.38f, 0f, 0.58f, 0.5f, 0.36f, 0x55607a); k.box(0.11f, 1.3f, 0.08f, 0.05f, 0.42f, 0.06f, 0xffd24a, rz = -0.6f); k.box(-0.11f, 1.3f, 0.08f, 0.05f, 0.42f, 0.06f, 0xffd24a, rz = 0.6f) }
            "shogun" -> { for (x in floatArrayOf(-0.14f, 0f, 0.14f)) k.cone(x, 1.27f, 0.02f, 0.06f, if (x == 0f) 0.34f else 0.26f, 0xffd24a, 6); k.box(0f, 0.32f, -0.21f, 0.72f, 0.98f, 0.04f, 0x7a1a30); k.box(0.4f, 0.78f, 0f, 0.4f, 0.14f, 0.4f, 0xffd24a); k.box(-0.4f, 0.78f, 0f, 0.4f, 0.14f, 0.4f, 0xffd24a) }
            "tengu" -> { k.cone(0f, 1.0f, 0.34f, 0.09f, 0.5f, 0xcc3a3a, 6, rx = PIf / 2); k.cone(0f, 1.3f, 0f, 0.07f, 0.3f, 0xffffff, 6) }
            "frost" -> { for ((x, h) in listOf(-0.2f to 0.26f, -0.1f to 0.36f, 0f to 0.46f, 0.1f to 0.36f, 0.2f to 0.26f)) k.cone(x, 1.28f, 0.02f, 0.05f, h, 0xbfefff, 6); k.box(0f, 0.3f, -0.22f, 0.8f, 1.1f, 0.04f, 0xe8f6ff); k.cone(0.42f, 0.9f, 0f, 0.1f, 0.4f, 0x99e6ff, 6, rz = -0.9f); k.cone(-0.42f, 0.9f, 0f, 0.1f, 0.4f, 0x99e6ff, 6, rz = 0.9f) }
            "berserker" -> { for (x in floatArrayOf(-0.14f, 0f, 0.14f)) k.cone(x, 1.28f, 0f, 0.05f, 0.3f, 0xff3030, 6, rz = x * 3); k.cone(0.44f, 0.88f, 0f, 0.12f, 0.5f, 0x2a0a0a, 6, rz = -1.1f); k.cone(-0.44f, 0.88f, 0f, 0.12f, 0.5f, 0x2a0a0a, 6, rz = 1.1f); k.box(0f, 0.7f, 0f, 0.6f, 0.14f, 0.38f, 0x2a0a0a) }
        }
    }
    fun dispose() { upper.dispose(); leg.dispose(); armR.dispose(); armL.dispose(); seg.dispose(); blade.dispose(); wing?.dispose() }
}

object RigCache {
    private val cache = HashMap<String, RigModels>()
    fun get(l: Look) = cache.getOrPut(l.key) { RigModels(l) }
    fun clear() { cache.values.forEach { it.dispose() }; cache.clear() }
}

class Rig(val look: Look) {
    private val m = RigCache.get(look)
    val upper = Prop3(m.upper); val legL = Prop3(m.leg); val legR = Prop3(m.leg); val armR = Prop3(m.armR); val armL = Prop3(m.armL)
    val blade = Prop3(m.blade); val segs = Array(4) { Prop3(m.seg) }
    val wings = m.wing?.let { arrayOf(Prop3(it), Prop3(it)) }
    val all: List<Prop3> = listOf(upper, legL, legR, armR, armL, blade) + segs + (wings?.toList() ?: emptyList())
    var bladeLen = 1f; var bladeW = 1f

    private val root = Matrix4(); private val up = Matrix4(); private val tmp = Matrix4(); private val tmp2 = Matrix4()
    private fun at(out: Matrix4, parent: Matrix4, x: Float, y: Float, z: Float, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f): Matrix4 {
        out.set(parent).translate(x, y, z); if (rx != 0f) out.rotateRad(1f, 0f, 0f, rx); if (ry != 0f) out.rotateRad(0f, 1f, 0f, ry); if (rz != 0f) out.rotateRad(0f, 0f, 1f, rz); return out
    }

    private val bp = com.badlogic.gdx.math.Vector3()
    /** World-space hilt (index 0) and tip (index 1) of the blade, for the sword-swing ribbon. */
    fun bladePoints(out: FloatArray) {
        bp.set(0f, -0.75f, 0f).mul(armR.inst.transform); out[0] = bp.x; out[1] = bp.y; out[2] = bp.z
        bp.set(0f, -0.75f - 1.05f * bladeLen, 0f).mul(armR.inst.transform); out[3] = bp.x; out[4] = bp.y; out[5] = bp.z
    }
    fun setTint(r: Float, g: Float, b: Float) { for (p in all) if (p !== blade) p.tint(r, g, b) }
    fun setOpacity(a: Float) { for (p in all) p.opacity(a) }

    /** Poses the skeleton. Angles follow the web version's conventions (arm angle a: 0 = hanging, -1.57 = pointing forward, -3.4 = raised behind). */
    fun pose(x: Float, y: Float, z: Float, yaw: Float, tiltX: Float, legA: Float, aR: Float, aL: Float, aRz: Float, lean: Float, twist: Float,
             crouch: Float, bob: Float, scarfBase: Float, time: Float, seed: Float, flap: Float) {
        root.idt().translate(x, y, z).rotateRad(0f, 1f, 0f, yaw); if (tiltX != 0f) root.rotateRad(1f, 0f, 0f, tiltX); root.scale(look.scale, look.scale, look.scale)
        at(up, root, 0f, 0.9f - crouch + bob, 0f, lean, twist, 0f); upper.inst.transform.set(up)
        at(tmp, root, 0.14f, 0.9f, 0f, legA); legL.inst.transform.set(tmp)
        at(tmp, root, -0.14f, 0.9f, 0f, -legA); legR.inst.transform.set(tmp)
        at(tmp, up, -0.34f, 0.6f, 0f, aR, 0f, aRz); armR.inst.transform.set(tmp)
        tmp2.set(tmp).translate(0f, -0.75f - 0.525f * bladeLen, 0f).scale(bladeW, bladeLen, bladeW); blade.inst.transform.set(tmp2)
        at(tmp, up, 0.34f, 0.6f, 0f, aL); armL.inst.transform.set(tmp)
        at(tmp, up, 0f, 0.9f, -0.17f, scarfBase)
        for (i in 0 until 4) {
            val rxx = sin(time * 8f - i * 0.9f + seed) * 0.22f + (if (i > 0) 0.05f else 0f); val ryy = sin(time * 5f - i * 0.8f + seed) * 0.12f
            at(tmp, tmp, 0f, 0f, if (i == 0) 0f else -0.3f, rxx, ryy); segs[i].inst.transform.set(tmp)
        }
        wings?.let { w ->
            at(tmp, up, 0.3f, 0.75f, -0.2f, 0f, 0f, 0.35f + flap); w[0].inst.transform.set(tmp)
            at(tmp, up, -0.3f, 0.75f, -0.2f, 0f, PIf, 0.35f + flap); w[1].inst.transform.set(tmp)
        }
    }
}
