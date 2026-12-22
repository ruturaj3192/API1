package com.splashpatrol.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

class Place(val name: String, val areas: List<String>)

val PLACES = listOf(
    Place("SUNNY BACKYARD", listOf("Sandbox", "Tool Shed", "Old Fence")),
    Place("FROST PEAK", listOf("Snow Trail", "Ice Grotto", "Glacier Top")),
    Place("EMBER CAVES", listOf("Ash Tunnel", "Magma Lake", "Dragon Vault")),
    Place("STAR HARBOR", listOf("Moon Dock", "Comet Field", "Galaxy Core")),
)

const val AREAS_PER_PLACE = 3

/** Power needed to break the wall that closes each area, in order. */
val WALL_NEEDS = longArrayOf(
    200, 1_000, 2_500, 5_000, 10_000, 18_000, 30_000, 50_000, 80_000, 130_000, 210_000, 350_000,
)

/** Power earned by one drop that hits something, in each area. */
val GAINS = longArrayOf(1, 2, 3, 5, 8, 12, 18, 27, 40, 60, 90, 135)

const val WALL_HITS = 50

/** The training yard runs from [YARD_BACK] to [YARD_END]; the areas follow, each [AREA_LENGTH] long. */
const val YARD_BACK = 10f
const val YARD_END = -30f
const val AREA_LENGTH = 22f
const val HALF_WIDTH = 10f
const val DROP_SPEED = 34f
const val DROP_GRAVITY = -10f

fun areaStart(i: Int) = YARD_END - i * AREA_LENGTH
fun wallZ(i: Int) = areaStart(i) - AREA_LENGTH

class Bullseye(val name: String, val x: Float, val y: Float, val z: Float, val radius: Float, val points: Int) {
    var hit = 0f
    var cool = 0f
}

class Crate(val area: Int, val x: Float, val z: Float, val maxHp: Float) {
    var hp = maxHp
    var hit = 0f
    var respawn = 0f
    val alive get() = respawn <= 0f
    val y get() = CRATE_SIZE / 2
}

const val CRATE_SIZE = 1.8f

class Drop3(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float) { var life = 2.5f }
class Puff3(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, var life: Float)

/**
 * The 3D world: walk a character around a training yard and then twelve areas, each closed by a wall
 * that needs power to break. Forward is -z. [yaw] turns left when positive, [pitch] looks up.
 */
class Adventure(
    startPower: Long = 0,
    startOpened: Int = 0,
    private val rng: Random = Random.Default,
) {
    var power = startPower
        private set

    /** How many walls are broken. */
    var opened = startOpened.coerceIn(0, WALL_NEEDS.size)
        private set

    var x = 0f
    var z = 6f
    var yaw = 0f
    var pitch = 0f
    /** Distance walked, for the leg swing. */
    var stride = 0f
        private set

    var wallHits = 0
        private set
    var water = 100f
        private set
    var dry = false
        private set
    var message = ""
        private set
    var messageTime = 0f
        private set
    var hits = 0
    var smashed = 0
        private set
    var strength = 1f
    var geyser = false
    var trainingScore = 0
        private set

    val drops = ArrayList<Drop3>()
    val puffs = ArrayList<Puff3>()
    val sounds = LinkedHashSet<Sfx>()

    val bullseyes = listOf(
        Bullseye("NEAR", -3f, 1.8f, -3f, 1.4f, 10),
        Bullseye("MIDDLE", 3.2f, 2.2f, -13f, 1.5f, 25),
        Bullseye("FAR", 0f, 3f, -27f, 1.9f, 50),
    )

    val crates: List<Crate> = WALL_NEEDS.indices.flatMap { i ->
        val entry = if (i == 0) 0L else WALL_NEEDS[i - 1]
        val hp = 30f * (1f + sqrt(entry.toFloat()) / 8f)
        val start = areaStart(i)
        listOf(Crate(i, -6f, start - 7f, hp), Crate(i, 5.5f, start - 11f, hp), Crate(i, -2f, start - 16f, hp))
    }

    /** The area the character stands in, or -1 in the training yard. */
    val area get() = if (z > YARD_END) -1 else ((YARD_END - z) / AREA_LENGTH).toInt().coerceIn(0, WALL_NEEDS.size - 1)
    /** The wall in your way, or -1 once every wall is down. */
    val wall get() = if (opened < WALL_NEEDS.size) opened else -1
    val need get() = WALL_NEEDS[opened.coerceAtMost(WALL_NEEDS.size - 1)]
    val strongEnough get() = power >= need
    val damage get() = 1f + sqrt(power.toFloat()) / 8f

    private var fireTimer = 0f

    fun reward(amount: Long) { power += amount }

    // The bottle is held out to the character's right, at chest height.
    val muzzleX get() = x + cos(yaw) * 0.66f - sin(yaw) * 1.05f
    val muzzleY get() = 1.45f
    val muzzleZ get() = z - sin(yaw) * 0.66f - cos(yaw) * 1.05f

    /** Moves relative to where the character faces; [forward] and [right] are -1..1. */
    fun walk(dt: Float, forward: Float, right: Float) {
        if (forward == 0f && right == 0f) return
        val speed = 8f
        val dx = (-sin(yaw) * forward + cos(yaw) * right) * speed * dt
        val dz = (-cos(yaw) * forward - sin(yaw) * right) * speed * dt
        x = (x + dx).coerceIn(-HALF_WIDTH + 0.6f, HALF_WIDTH - 0.6f)
        // A standing wall stops you; past the last one is the end of the world.
        val limit = wallZ(opened.coerceAtMost(WALL_NEEDS.size - 1)) + 1.2f
        z = (z + dz).coerceIn(limit, YARD_BACK - 0.6f)
        stride += speed * dt
    }

    /** [tx], [ty], [tz] is the point being aimed at. */
    fun update(dt: Float, firing: Boolean, tx: Float, ty: Float, tz: Float) {
        messageTime = max(0f, messageTime - dt)
        spray(dt, firing, tx, ty, tz)
        for (b in bullseyes) { b.hit = max(0f, b.hit - dt); b.cool = max(0f, b.cool - dt) }
        for (c in crates) {
            c.hit = max(0f, c.hit - dt)
            if (!c.alive) {
                c.respawn -= dt
                if (c.alive) c.hp = c.maxHp
            }
        }
        moveDrops(dt)
        for (p in puffs) { p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt; p.life -= dt }
        puffs.removeAll { it.life <= 0f }
    }

    private fun spray(dt: Float, firing: Boolean, tx: Float, ty: Float, tz: Float) {
        fireTimer -= dt
        if (geyser || (firing && !dry)) {
            if (!geyser) water = max(0f, water - 18f * dt)
            if (water <= 0f && !dry) { dry = true; sounds.add(Sfx.EMPTY) }
            while (fireTimer <= 0f) {
                fireTimer += if (geyser) 0.025f else 0.04f
                for (i in 0 until if (geyser) 5 else 1) {
                    val fan = if (geyser) (i - 2) * 1.1f else 0f
                    drops.add(dropAt(
                        tx + cos(yaw) * fan + jitter(), ty + jitter(), tz - sin(yaw) * fan + jitter(),
                    ))
                }
            }
        } else {
            fireTimer = max(fireTimer, 0f)
            if (!firing || dry) water = min(100f, water + 40f * dt)
            if (water >= 25f) dry = false
        }
    }

    private fun jitter() = rng.nextFloat() * 0.24f - 0.12f

    /** A drop arced so that it passes through the aimed-at point. */
    private fun dropAt(tx: Float, ty: Float, tz: Float): Drop3 {
        val dx = tx - muzzleX
        val dy = ty - muzzleY
        val dz = tz - muzzleZ
        val t = max(0.05f, sqrt(dx * dx + dy * dy + dz * dz) / DROP_SPEED)
        return Drop3(muzzleX, muzzleY, muzzleZ, dx / t, (dy - 0.5f * DROP_GRAVITY * t * t) / t, dz / t)
    }

    private fun moveDrops(dt: Float) {
        var broke = false
        val wallAt = if (wall >= 0) wallZ(wall) else null
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            val oldX = d.x
            val oldY = d.y
            val oldZ = d.z
            d.vy += DROP_GRAVITY * dt
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.z += d.vz * dt
            d.life -= dt
            val target = bullseyes.firstOrNull { b -> oldZ > b.z && d.z <= b.z && ringOf(b, oldX, oldY, oldZ, d) <= 1f }
            val crate = crates.firstOrNull { c ->
                c.alive && abs(d.x - c.x) <= CRATE_SIZE / 2 + 0.2f && abs(d.z - c.z) <= CRATE_SIZE / 2 + 0.2f &&
                    d.y <= CRATE_SIZE + 0.2f
            }
            when {
                target != null -> {
                    hitBullseye(target, ringOf(target, oldX, oldY, oldZ, d))
                    burst(d.x, d.y, target.z + 0.2f, 2)
                    it.remove()
                }
                crate != null -> {
                    hitCrate(crate, d)
                    it.remove()
                }
                wallAt != null && d.z <= wallAt + 0.4f && d.y < 6f -> {
                    broke = hitWall(d) || broke
                    it.remove()
                }
                d.y <= 0f || d.life <= 0f || abs(d.x) > HALF_WIDTH + 6f -> it.remove()
            }
        }
        if (broke) breakWall()
    }

    /** How far from the centre a drop crossed the target's plane: 0 is dead centre, 1 is the rim. */
    private fun ringOf(b: Bullseye, oldX: Float, oldY: Float, oldZ: Float, d: Drop3): Float {
        val k = (oldZ - b.z) / (oldZ - d.z)
        val dx = oldX + (d.x - oldX) * k - b.x
        val dy = oldY + (d.y - oldY) * k - b.y
        return sqrt(dx * dx + dy * dy) / b.radius
    }

    private fun hitBullseye(b: Bullseye, ring: Float) {
        b.hit = 0.12f
        hits++
        sounds.add(Sfx.HIT)
        if (b.cool > 0f) return
        if (ring <= 0.3f) {
            b.cool = 0.5f
            trainingScore += b.points
            power += 1
            say("BULLSEYE! ${b.name} +${b.points}", 0.8f)
        } else {
            b.cool = 0.25f
            trainingScore += b.points / 5
        }
    }

    private fun hitCrate(c: Crate, d: Drop3) {
        val gain = GAINS[c.area]
        power += gain
        hits++
        c.hp -= damage * strength
        c.hit = 0.08f
        sounds.add(Sfx.HIT)
        burst(d.x, d.y, d.z, 1)
        if (c.hp <= 0f) {
            power += gain * 15
            smashed++
            c.respawn = 2f
            sounds.add(Sfx.SMASH)
            burst(c.x, c.y, c.z, 24)
        }
    }

    /** Returns true when this hit finishes off the wall. */
    private fun hitWall(d: Drop3): Boolean {
        burst(d.x, d.y, d.z + 0.5f, 1)
        if (!strongEnough) {
            say("You need $need power!", 1f)
            sounds.add(Sfx.LOCKED)
            return false
        }
        power += GAINS[wall]
        hits++
        wallHits++
        sounds.add(Sfx.HIT)
        return wallHits == WALL_HITS
    }

    private fun breakWall() {
        val at = wallZ(opened)
        repeat(80) { burst(rng.nextFloat() * 20f - 10f, rng.nextFloat() * 5f, at, 1) }
        opened++
        wallHits = 0
        sounds.add(Sfx.WALL)
        when {
            opened == WALL_NEEDS.size -> say("YOU BROKE EVERY WORLD!", 6f)
            opened % AREAS_PER_PLACE == 0 -> say("NEW WORLD: ${PLACES[opened / AREAS_PER_PLACE].name}", 3f)
            else -> say("NEW AREA: ${PLACES[opened / AREAS_PER_PLACE].areas[opened % AREAS_PER_PLACE]}", 2.5f)
        }
    }

    private fun say(text: String, seconds: Float) {
        message = text
        messageTime = seconds
    }

    private fun burst(x: Float, y: Float, z: Float, n: Int) {
        repeat(n) {
            puffs.add(Puff3(x, y, z, rng.nextFloat() * 6f - 3f, rng.nextFloat() * 5f - 1f,
                rng.nextFloat() * 6f - 3f, 0.15f + rng.nextFloat() * 0.35f))
        }
    }
}
