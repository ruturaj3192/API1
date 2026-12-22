package com.splashpatrol.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.ScreenUtils
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private enum class Solid { BOX, BALL, TUBE }

private class Look(val sky: String, val ground: String, val path: String, val crate: String, val trim: String)

private val LOOKS = listOf(
    Look("9ed6f5", "5ca84c", "c9a86a", "d89a4e", "7a4a22"),
    Look("b9cdea", "eef6ff", "b4d4ee", "8fe3f5", "3a7fa8"),
    Look("4a2a2a", "33201d", "8a3a1e", "e2622b", "6b1f10"),
    Look("12133a", "2c2852", "4d4590", "b36bea", "4d1f80"),
)

/** Draws the 3D world and the character, and works out what the crosshair is pointing at. */
class Scene3D {
    val camera = PerspectiveCamera(68f, 720f, 1280f).apply { near = 0.3f; far = 120f }
    private val batch = ModelBatch()
    private val environment = Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight, 0.55f, 0.55f, 0.6f, 1f))
        add(DirectionalLight().set(0.65f, 0.62f, 0.55f, -0.4f, -0.8f, -0.45f))
    }
    private val models = HashMap<Solid, Model>()
    private val pool = HashMap<Pair<Solid, Int>, ArrayList<ModelInstance>>()
    private val used = HashMap<Pair<Solid, Int>, Int>()
    private val colors = HashMap<String, Color>()

    private fun model(solid: Solid) = models.getOrPut(solid) {
        val builder = ModelBuilder()
        val material = Material(ColorAttribute.createDiffuse(Color.WHITE))
        val usage = (Usage.Position or Usage.Normal).toLong()
        when (solid) {
            Solid.BOX -> builder.createBox(1f, 1f, 1f, material, usage)
            Solid.BALL -> builder.createSphere(1f, 1f, 1f, 12, 8, material, usage)
            Solid.TUBE -> builder.createCylinder(1f, 1f, 1f, 24, material, usage)
        }
    }

    private fun color(hex: String) = colors.getOrPut(hex) { Color.valueOf(hex) }

    /** Places one solid this frame. [turn] spins it about the upright axis, then [tip] tilts it forward or back. */
    private fun put(
        solid: Solid, hex: String, x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float, turn: Float = 0f, tip: Float = 0f,
    ) {
        val tint = color(hex)
        val key = solid to Color.rgba8888(tint)
        val list = pool.getOrPut(key) { ArrayList() }
        val n = used.getOrDefault(key, 0)
        if (n == list.size) {
            list.add(ModelInstance(model(solid)).apply {
                materials.first().set(ColorAttribute.createDiffuse(tint))
            })
        }
        used[key] = n + 1
        val instance = list[n]
        instance.transform.setToTranslation(x, y, z).rotateRad(Vector3.Y, turn).rotateRad(Vector3.X, tip).scale(w, h, d)
        batch.render(instance, environment)
    }

    /** Puts the camera behind and above the character's right shoulder. */
    fun aimCamera(a: Adventure, aspectWidth: Float, aspectHeight: Float) {
        camera.viewportWidth = aspectWidth
        camera.viewportHeight = aspectHeight
        val fx = -sin(a.yaw) * cos(a.pitch)
        val fy = sin(a.pitch)
        val fz = -cos(a.yaw) * cos(a.pitch)
        camera.position.set(
            a.x + cos(a.yaw) * 1.1f - fx * 5.5f,
            (2.9f - fy * 4f).coerceAtLeast(0.6f),
            a.z - sin(a.yaw) * 1.1f - fz * 5.5f,
        )
        camera.direction.set(fx, fy, fz).nor()
        camera.up.set(Vector3.Y)
        camera.update()
    }

    /** The first thing under the crosshair, so drops land where you point. */
    fun aimPoint(a: Adventure, out: Vector3): Vector3 {
        val o = camera.position
        val v = camera.direction
        var best = 45f
        fun consider(t: Float) { if (t > 4f && t < best) best = t }
        if (v.y < -0.01f) consider(-o.y / v.y)
        if (v.z < -0.01f) {
            for (b in a.bullseyes) {
                val t = (b.z - o.z) / v.z
                val dx = o.x + v.x * t - b.x
                val dy = o.y + v.y * t - b.y
                if (sqrt(dx * dx + dy * dy) <= b.radius) consider(t)
            }
            if (a.wall >= 0) {
                val t = (wallZ(a.wall) + 0.4f - o.z) / v.z
                if (o.y + v.y * t in 0f..6f) consider(t)
            }
        }
        for (c in a.crates) {
            if (!c.alive || abs(c.z - a.z) > 30f) continue
            // Nearest approach of the view ray to the crate's centre.
            val t = (c.x - o.x) * v.x + (c.y - o.y) * v.y + (c.z - o.z) * v.z
            val dx = o.x + v.x * t - c.x
            val dy = o.y + v.y * t - c.y
            val dz = o.z + v.z * t - c.z
            if (dx * dx + dy * dy + dz * dz < 1.2f * 1.2f) consider(t)
        }
        return out.set(v).scl(best).add(o)
    }

    fun draw(a: Adventure, skin: Skin, time: Float, firing: Boolean, pouring: Float) {
        val here = a.area.coerceAtLeast(0) / AREAS_PER_PLACE
        ScreenUtils.clear(color(if (a.area < 0) LOOKS[0].sky else LOOKS[here].sky), true)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        used.clear()
        batch.begin(camera)
        yard(a, time)
        for (i in WALL_NEEDS.indices) {
            // Only what is close enough to see.
            if (abs((areaStart(i) + wallZ(i)) / 2 - a.z) < 70f) areaScenery(a, i, time)
        }
        for (c in a.crates) if (c.alive && abs(c.z - a.z) < 60f) crate(c, time)
        for (d in a.drops) put(Solid.BALL, skin.stream, d.x, d.y, d.z, 0.2f, 0.2f, 0.2f)
        for (p in a.puffs) {
            val size = 0.08f + p.life * 0.4f
            put(Solid.BALL, "e8f6ff", p.x, p.y, p.z, size, size, size)
        }
        person(a, skin, time, firing, pouring)
        batch.end()
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
    }

    private fun yard(a: Adventure, time: Float) {
        if (a.z < -110f) return
        val length = YARD_BACK - YARD_END
        val middle = (YARD_BACK + YARD_END) / 2
        put(Solid.BOX, "5ca84c", 0f, -0.5f, middle, HALF_WIDTH * 2 + 14f, 1f, length)
        put(Solid.BOX, "d9c089", 0f, 0.01f, middle, 3f, 0.02f, length)
        // Back fence, side fences, and the line to shoot from.
        put(Solid.BOX, "8a5a2b", 0f, 0.8f, YARD_BACK, HALF_WIDTH * 2, 1.6f, 0.4f)
        for (side in floatArrayOf(-HALF_WIDTH, HALF_WIDTH)) {
            put(Solid.BOX, "8a5a2b", side, 0.8f, middle, 0.3f, 0.25f, length)
            var z = YARD_END + 2f
            while (z < YARD_BACK) { put(Solid.BOX, "7a4a22", side, 0.7f, z, 0.35f, 1.4f, 0.35f); z += 4f }
        }
        put(Solid.BOX, "ffffff", 0f, 0.02f, 3f, HALF_WIDTH * 2, 0.02f, 0.25f)
        for (b in a.bullseyes) {
            val flip = (Math.PI / 2).toFloat()
            put(Solid.BOX, "7a4a22", b.x, b.y / 2, b.z - 0.25f, 0.3f, b.y, 0.3f)
            val wobble = if (b.hit > 0f) sin(time * 60f) * 0.05f else 0f
            listOf("ffffff" to 1f, "e41e26" to 0.78f, "ffffff" to 0.54f, "e41e26" to 0.3f, "ffd23c" to 0.12f)
                .forEachIndexed { ring, (hex, size) ->
                    val across = b.radius * 2 * size
                    put(Solid.TUBE, hex, b.x + wobble, b.y, b.z - 0.1f + ring * 0.07f, across, 0.1f, across, tip = flip)
                }
        }
        tree(-14f, -6f)
        tree(14f, -18f)
        tree(-15f, -26f)
    }

    private fun tree(x: Float, z: Float) {
        put(Solid.TUBE, "7a4a22", x, 1.2f, z, 0.8f, 2.4f, 0.8f)
        put(Solid.BALL, "2f8f46", x, 3.4f, z, 3.4f, 3f, 3.4f)
    }

    private fun areaScenery(a: Adventure, i: Int, time: Float) {
        val place = i / AREAS_PER_PLACE
        val look = LOOKS[place]
        val start = areaStart(i)
        val middle = start - AREA_LENGTH / 2
        put(Solid.BOX, look.ground, 0f, -0.5f, middle, HALF_WIDTH * 2 + 14f, 1f, AREA_LENGTH)
        put(Solid.BOX, look.path, 0f, 0.01f, middle, 3f + i % AREAS_PER_PLACE, 0.02f, AREA_LENGTH)
        for (side in intArrayOf(-1, 1)) for (k in 0 until 3) {
            val x = side * (HALF_WIDTH + 1.5f + (k + i) % 2 * 2f)
            val z = start - 4f - k * 7f
            when (place) {
                0 -> tree(x, z)
                1 -> {
                    put(Solid.BALL, "ffffff", x, 0.4f, z, 2.6f, 2.4f, 2.6f)
                    put(Solid.BALL, "eef6ff", x, 2.2f, z, 1.6f, 1.6f, 1.6f)
                    put(Solid.BALL, "ff8a1f", x - side * 0.8f, 2.2f, z, 0.6f, 0.2f, 0.2f)
                }
                2 -> {
                    put(Solid.BOX, "4a2a2a", x, 1.8f, z, 2f, 3.6f + k, 2f, turn = k * 0.6f)
                    put(Solid.BALL, "ff7a00", x - side * 1.2f, 0.2f + sin(time * 3f + k) * 0.15f, z + 1.5f, 1.2f, 0.7f, 1.2f)
                }
                else -> {
                    val y = 3f + sin(time * 1.5f + k + i) * 0.6f
                    put(Solid.BALL, "8f7bff", x, y, z, 1.6f, 1.6f, 1.6f)
                    put(Solid.TUBE, "56f0d0", x, y, z, 2.8f, 0.08f, 2.8f, tip = 0.4f)
                    put(Solid.BALL, "ffffff", x * 1.4f, 7f + k, z - 3f, 0.2f, 0.2f, 0.2f)
                }
            }
        }
        // The wall closing this area: a brick face with gold trim when it leads to a new world.
        if (i >= a.opened) {
            val z = wallZ(i)
            val gate = i % AREAS_PER_PLACE == AREAS_PER_PLACE - 1
            val gone = if (i == a.wall) a.wallHits else 0
            var brick = 0
            for (row in 0 until 6) for (column in 0 until 8) {
                brick++
                // Bricks drop out as the wall takes hits.
                if (brick * 37 % 48 < gone * 48 / WALL_HITS) continue
                val x = -HALF_WIDTH + 1.25f + column * 2.5f
                val hex = if (gate && (row + column) % 2 == 0) "ffc400" else if ((row + column) % 2 == 0) look.crate else look.trim
                put(Solid.BOX, hex, x, 0.5f + row, z, 2.42f, 0.94f, 0.7f)
            }
        }
    }

    private fun crate(c: Crate, time: Float) {
        val look = LOOKS[c.area / AREAS_PER_PLACE]
        val shake = if (c.hit > 0f) sin(time * 70f) * 0.08f else 0f
        put(Solid.BOX, if (c.hit > 0f) "ffffff" else look.crate, c.x + shake, c.y, c.z, CRATE_SIZE, CRATE_SIZE, CRATE_SIZE)
        for (dy in floatArrayOf(-0.75f, 0.75f)) {
            put(Solid.BOX, look.trim, c.x + shake, c.y + dy, c.z, CRATE_SIZE + 0.08f, 0.25f, CRATE_SIZE + 0.08f)
        }
        // Health bar.
        val left = (c.hp / c.maxHp).coerceIn(0f, 1f)
        put(Solid.BOX, "8ee000", c.x - (1 - left) * CRATE_SIZE / 2, CRATE_SIZE + 0.4f, c.z, CRATE_SIZE * left, 0.15f, 0.15f)
    }

    /** The character, built from simple shapes and holding the bottle in both hands. */
    private fun person(a: Adventure, skin: Skin, time: Float, firing: Boolean, pouring: Float) {
        val turn = a.yaw
        val c = cos(turn)
        val s = sin(turn)
        // Parts are placed as (right of centre, height, in front).
        fun part(
            solid: Solid, hex: String, right: Float, y: Float, front: Float,
            w: Float, h: Float, d: Float, tip: Float = 0f,
        ) = put(solid, hex, a.x + c * right - s * front, y, a.z - s * right - c * front, w, h, d, turn, tip)

        val swing = sin(a.stride * 2.2f) * 0.22f
        for (side in intArrayOf(-1, 1)) {
            val step = side * swing
            part(Solid.TUBE, "2d4a8a", side * 0.18f, 0.45f, step, 0.27f, 0.8f, 0.27f, tip = step)
            part(Solid.BOX, "e41e26", side * 0.18f, 0.08f, step * 1.8f + 0.06f, 0.26f, 0.16f, 0.44f)
        }
        part(Solid.BOX, "ffb824", 0f, 1.2f, 0f, 0.7f, 0.75f, 0.4f)
        part(Solid.BOX, "1d2333", 0f, 0.85f, 0f, 0.72f, 0.12f, 0.42f)
        part(Solid.BOX, "2f8f46", 0f, 1.25f, -0.3f, 0.5f, 0.55f, 0.24f) // backpack
        part(Solid.BALL, "e8b48a", 0f, 1.82f, 0f, 0.46f, 0.48f, 0.46f)
        part(Solid.BALL, "3a2416", 0f, 1.93f, -0.04f, 0.5f, 0.34f, 0.5f)
        part(Solid.TUBE, "19d3ff", 0f, 2.04f, 0f, 0.5f, 0.12f, 0.5f) // cap
        part(Solid.BOX, "19d3ff", 0f, 2.0f, 0.3f, 0.3f, 0.05f, 0.25f)

        // Arms reach forward to the bottle.
        val flat = (Math.PI / 2).toFloat()
        part(Solid.TUBE, "ffb824", 0.5f, 1.38f, 0.18f, 0.18f, 0.55f, 0.18f, tip = flat)
        part(Solid.TUBE, "ffb824", -0.16f, 1.3f, 0.36f, 0.18f, 0.85f, 0.18f, tip = flat)
        part(Solid.BALL, "e8b48a", 0.6f, 1.34f, 0.46f, 0.18f, 0.18f, 0.18f)
        part(Solid.BALL, "e8b48a", 0.52f, 1.3f, 0.7f, 0.18f, 0.18f, 0.18f)

        val kick = if (firing) abs(sin(time * 45f)) * 0.05f else 0f
        val body = skin.liquid
        val cap = skin.accent.ifEmpty { "ff8a1f" }
        part(Solid.TUBE, body, 0.66f, 1.45f, 0.5f - kick, 0.4f, 0.7f, 0.4f, tip = flat)
        part(Solid.TUBE, if (skin.isCola) "e41e26" else skin.shell, 0.66f, 1.45f, 0.48f - kick, 0.43f, 0.3f, 0.43f, tip = flat)
        part(Solid.TUBE, body, 0.66f, 1.45f, 0.91f - kick, 0.19f, 0.16f, 0.19f, tip = flat)
        part(Solid.TUBE, cap, 0.66f, 1.45f, 1.02f - kick, 0.23f, 0.09f, 0.23f, tip = flat)

        // Mints dropping into the bottle.
        if (pouring > 0f) for (i in 0 until 5) {
            val fall = (1f - pouring / POUR_TIME) * 1.8f - i * 0.18f
            if (fall in 0f..1f) part(Solid.BALL, "ffffff", 0.66f, 2.4f - fall * 0.95f, 0.85f - fall * 0.3f, 0.14f, 0.09f, 0.14f)
        }
    }

    fun dispose() {
        batch.dispose()
        models.values.forEach { it.dispose() }
    }
}
