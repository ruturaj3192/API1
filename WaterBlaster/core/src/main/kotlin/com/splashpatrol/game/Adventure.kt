package com.splashpatrol.game

import kotlin.math.abs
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
const val WALL_HEIGHT = 110f

class Block(val x: Float, val y: Float, val maxHp: Float) {
    var hp = maxHp
    var hit = 0f
    var respawn = 0f
    val alive get() = respawn <= 0f
}

/** The explore-and-grow mode: blast things for power, then break walls into new areas and worlds. */
class Adventure(
    startPower: Long = 0,
    startOpened: Int = 0,
    private val rng: Random = Random.Default,
) {
    var height = 1280f
    var power = startPower
        private set

    /** How many walls are broken. Areas 0..opened can be visited. */
    var opened = startOpened.coerceIn(0, WALL_NEEDS.size)
        private set
    var area = min(opened, WALL_NEEDS.size - 1)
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

    val drops = ArrayList<Drop>()
    val puffs = ArrayList<Puff>()
    val sounds = LinkedHashSet<Sfx>()
    var blocks = makeBlocks()
        private set
    var hits = 0
    var smashed = 0
        private set
    var strength = 1f
    var geyser = false

    fun reward(amount: Long) { power += amount }

    val place get() = area / AREAS_PER_PLACE
    val areaInPlace get() = area % AREAS_PER_PLACE
    val wallStanding get() = area >= opened
    val need get() = WALL_NEEDS[area]
    val strongEnough get() = power >= need
    val wallBottom get() = height - 400f
    val canGoBack get() = area > 0
    val canGoOn get() = area < opened && area < WALL_NEEDS.size - 1
    val damage get() = 1f + sqrt(power.toFloat()) / 8f

    private var fireTimer = 0f

    fun back() { if (canGoBack) enter(area - 1) }
    fun goOn() { if (canGoOn) enter(area + 1) }

    private fun enter(next: Int) {
        area = next
        wallHits = 0
        drops.clear()
        puffs.clear()
        blocks = makeBlocks()
    }

    private fun makeBlocks(): List<Block> {
        // Tough enough to take about 30 hits when you first arrive.
        val entry = if (area == 0) 0L else WALL_NEEDS[area - 1]
        val hp = 30f * (1f + sqrt(entry.toFloat()) / 8f)
        return listOf(Block(140f, 620f, hp), Block(360f, 500f, hp), Block(580f, 660f, hp))
    }

    fun update(dt: Float, firing: Boolean, aimX: Float, aimY: Float) {
        messageTime = max(0f, messageTime - dt)
        spray(dt, firing, aimX, aimY)
        for (b in blocks) {
            b.hit = max(0f, b.hit - dt)
            if (!b.alive) {
                b.respawn -= dt
                if (b.alive) b.hp = b.maxHp
            }
        }
        moveDrops(dt)
        for (p in puffs) { p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt }
        puffs.removeAll { it.life <= 0f }
    }

    private fun spray(dt: Float, firing: Boolean, aimX: Float, aimY: Float) {
        fireTimer -= dt
        if (geyser || (firing && !dry)) {
            if (!geyser) water = max(0f, water - 18f * dt)
            if (water <= 0f && !dry) { dry = true; sounds.add(Sfx.EMPTY) }
            while (fireTimer <= 0f) {
                fireTimer += if (geyser) 0.022f else 0.035f
                for (stream in if (geyser) GEYSER_SPREAD else SINGLE) {
                    drops.add(dropToward(
                        aimX + stream + rng.nextFloat() * 24f - 12f,
                        max(aimY, NOZZLE_Y + 40f) + rng.nextFloat() * 24f - 12f,
                    ))
                }
            }
        } else {
            fireTimer = max(fireTimer, 0f)
            if (!firing || dry) water = min(100f, water + 40f * dt)
            if (water >= 25f) dry = false
        }
    }

    private fun moveDrops(dt: Float) {
        var broke = false
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.vy += GRAVITY * dt
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.life -= dt
            val block = blocks.firstOrNull { b -> b.alive && abs(d.x - b.x) <= 62f && abs(d.y - b.y) <= 62f }
            when {
                block != null -> {
                    hitBlock(block, d)
                    it.remove()
                }
                wallStanding && d.y >= wallBottom && d.y <= wallBottom + WALL_HEIGHT -> {
                    broke = hitWall(d) || broke
                    it.remove()
                }
                d.life <= 0f || d.y < GARDEN_Y - 40f -> it.remove()
            }
        }
        if (broke) breakWall()
    }

    private fun hitBlock(b: Block, d: Drop) {
        power += GAINS[area]
        hits++
        b.hp -= damage * strength
        b.hit = 0.08f
        sounds.add(Sfx.HIT)
        burst(d.x, d.y, 1, false)
        if (b.hp <= 0f) {
            power += GAINS[area] * 15
            smashed++
            b.respawn = 1.5f
            sounds.add(Sfx.SMASH)
            burst(b.x, b.y, 24, true)
        }
    }

    /** Returns true when this hit finishes off the wall. */
    private fun hitWall(d: Drop): Boolean {
        burst(d.x, d.y, 1, false)
        if (!strongEnough) {
            say("You need $need power!", 1f)
            sounds.add(Sfx.LOCKED)
            return false
        }
        power += GAINS[area]
        wallHits++
        hits++
        sounds.add(Sfx.HIT)
        return wallHits == WALL_HITS
    }

    private fun breakWall() {
        opened = area + 1
        sounds.add(Sfx.WALL)
        repeat(60) { burst(rng.nextFloat() * W, wallBottom + rng.nextFloat() * WALL_HEIGHT, 1, true) }
        when {
            opened == WALL_NEEDS.size -> say("YOU BROKE EVERY WORLD!", 6f)
            opened % AREAS_PER_PLACE == 0 -> {
                enter(opened)
                say("NEW WORLD: ${PLACES[place].name}", 3f)
            }
            else -> {
                enter(opened)
                say("NEW AREA: ${PLACES[place].areas[areaInPlace]}", 2.5f)
            }
        }
    }

    private fun say(text: String, seconds: Float) {
        message = text
        messageTime = seconds
    }

    private fun burst(x: Float, y: Float, n: Int, big: Boolean) {
        repeat(n) {
            puffs.add(Puff(x, y, rng.nextFloat() * 300f - 150f, rng.nextFloat() * 260f - 60f,
                0.15f + rng.nextFloat() * if (big) 0.6f else 0.25f, big))
        }
    }
}
