package com.splashpatrol.game

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

const val W = 720f
const val GARDEN_Y = 190f
const val NOZZLE_X = W / 2
const val NOZZLE_Y = 200f
const val GRAVITY = -900f

/** Things the rules want heard; the screen plays and clears them each frame. */
enum class Sfx { HIT, SMASH, WALL, LOCKED, POWERUP, EMPTY, SPLAT, OUCH, ROAR, VICTORY }

val SINGLE = floatArrayOf(0f)
val GEYSER_SPREAD = floatArrayOf(-130f, -65f, 0f, 65f, 130f)

enum class Kind(val radius: Float, val hp: Float, val speed: Float, val points: Int) {
    SPARK(30f, 2f, 125f, 15),
    IMP(44f, 6f, 75f, 25),
    BLAZE(70f, 22f, 42f, 80),
}

/** A drop arced so that it passes through the target point despite gravity. */
fun dropToward(x: Float, y: Float): Drop {
    val dx = x - NOZZLE_X
    val dy = y - NOZZLE_Y
    val t = max(0.12f, sqrt(dx * dx + dy * dy) / 1500f)
    return Drop(NOZZLE_X, NOZZLE_Y, dx / t, (dy - 0.5f * GRAVITY * t * t) / t)
}

class Imp(val kind: Kind, var x: Float, var y: Float, val speed: Float, val phase: Float) {
    var hp = kind.hp
    var hit = 0f
}

class Drop(var x: Float, var y: Float, var vx: Float, var vy: Float) { var life = 2f }
class Puff(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val steam: Boolean)
class Bubble(var x: Float, var y: Float, val vx: Float) { var age = 0f }

/** All game rules, with no drawing, so they can be tested on their own. */
class World(private val rng: Random = Random.Default) {
    var height = 1280f
    val imps = ArrayList<Imp>()
    val drops = ArrayList<Drop>()
    val puffs = ArrayList<Puff>()
    var bubble: Bubble? = null
    var hits = 0
    var strength = 1f
    var geyser = false
    val sounds = LinkedHashSet<Sfx>()

    var water = 100f
        private set
    var dry = false
        private set
    var flowers = 5
        private set
    var score = 0
        private set
    var wave = 0
        private set
    var soak = 0f
        private set
    var banner = 0f
        private set
    val over get() = flowers <= 0

    private var toSpawn = 0
    private var spawnTimer = 0f
    private var fireTimer = 0f
    private var bubbleTimer = 14f

    fun update(dt: Float, firing: Boolean, aimX: Float, aimY: Float) {
        if (over) return
        banner = max(0f, banner - dt)
        soak = max(0f, soak - dt)
        spray(dt, firing, aimX, aimY)
        spawn(dt)
        moveDrops(dt)
        moveImps(dt)
        moveBubble(dt)
        for (p in puffs) { p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt }
        puffs.removeAll { it.life <= 0f }
    }

    private fun spray(dt: Float, firing: Boolean, aimX: Float, aimY: Float) {
        fireTimer -= dt
        val canFire = soak > 0f || (!dry && water > 0f)
        if (geyser || (firing && canFire)) {
            if (soak <= 0f && !geyser) {
                water = max(0f, water - 20f * dt)
                if (water <= 0f) { dry = true; sounds.add(Sfx.EMPTY) }
            }
            while (fireTimer <= 0f) {
                fireTimer += if (geyser) 0.022f else 0.035f
                if (geyser) GEYSER_SPREAD.forEach { shoot(aimX, aimY, it) }
                else {
                    shoot(aimX, aimY, 0f)
                    if (soak > 0f) { shoot(aimX, aimY, -90f); shoot(aimX, aimY, 90f) }
                }
            }
        } else {
            fireTimer = max(fireTimer, 0f)
            // Lifting your finger refills the bottle. An empty one must reach a quarter first.
            if (!firing || dry) water = min(100f, water + 34f * dt)
            if (water >= 25f) dry = false
        }
    }

    private fun shoot(aimX: Float, aimY: Float, spread: Float) {
        val tx = aimX + spread + rng.nextFloat() * 24f - 12f
        val ty = max(aimY, NOZZLE_Y + 40f) + rng.nextFloat() * 24f - 12f
        drops.add(dropToward(tx, ty))
    }

    private fun spawn(dt: Float) {
        if (toSpawn == 0) {
            if (imps.isNotEmpty()) return
            wave++
            toSpawn = 5 + wave * 3
            banner = 2f
            spawnTimer = 1.2f
        }
        spawnTimer -= dt
        if (spawnTimer > 0f) return
        spawnTimer = max(0.35f, 1.5f - wave * 0.1f) * (0.6f + rng.nextFloat() * 0.8f)
        toSpawn--
        val roll = rng.nextFloat()
        val kind = when {
            wave >= 3 && roll < min(0.2f, 0.04f * wave) -> Kind.BLAZE
            wave >= 2 && roll > 0.7f -> Kind.SPARK
            else -> Kind.IMP
        }
        val speed = kind.speed * (1f + min(1f, (wave - 1) * 0.07f))
        val x = kind.radius + rng.nextFloat() * (W - kind.radius * 2)
        imps.add(Imp(kind, x, height + kind.radius, speed, rng.nextFloat() * 6f))
    }

    private fun moveDrops(dt: Float) {
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.vy += GRAVITY * dt
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.life -= dt
            val target = imps.firstOrNull { e -> near(d.x, d.y, e.x, e.y, e.kind.radius) }
            val b = bubble
            when {
                target != null -> {
                    target.hp -= strength
                    hits++
                    sounds.add(Sfx.HIT)
                    target.hit = 0.1f
                    target.y += 1.5f
                    burst(d.x, d.y, 2, true)
                    it.remove()
                }
                b != null && near(d.x, d.y, b.x, b.y, 48f) -> {
                    bubble = null
                    sounds.add(Sfx.POWERUP)
                    soak = 7f
                    water = 100f
                    dry = false
                    burst(b.x, b.y, 18, false)
                    it.remove()
                }
                d.life <= 0f || d.y < GARDEN_Y - 40f -> it.remove()
            }
        }
    }

    private fun moveImps(dt: Float) {
        val it = imps.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.hit = max(0f, e.hit - dt)
            e.y -= e.speed * dt
            e.phase.let { p -> e.x += sin(e.y / 60f + p) * 40f * dt }
            e.x = e.x.coerceIn(e.kind.radius, W - e.kind.radius)
            if (e.hp <= 0f) {
                score += e.kind.points
                sounds.add(Sfx.SPLAT)
                burst(e.x, e.y, 14, true)
                it.remove()
            } else if (e.y - e.kind.radius <= GARDEN_Y) {
                flowers--
                sounds.add(Sfx.OUCH)
                burst(e.x, e.y, 10, true)
                it.remove()
            }
        }
    }

    private fun moveBubble(dt: Float) {
        val b = bubble
        if (b == null) {
            bubbleTimer -= dt
            if (bubbleTimer <= 0f) {
                bubbleTimer = 18f
                val left = rng.nextBoolean()
                bubble = Bubble(if (left) -50f else W + 50f, height * 0.7f, if (left) 110f else -110f)
            }
            return
        }
        b.age += dt
        b.x += b.vx * dt
        b.y += sin(b.age * 3f) * 50f * dt
        if (b.x < -80f || b.x > W + 80f) bubble = null
    }

    private fun near(x: Float, y: Float, cx: Float, cy: Float, r: Float) =
        (x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r

    private fun burst(x: Float, y: Float, n: Int, steam: Boolean) {
        repeat(n) {
            puffs.add(Puff(x, y, rng.nextFloat() * 260f - 130f, rng.nextFloat() * 220f - 60f,
                0.2f + rng.nextFloat() * 0.35f, steam))
        }
    }
}
