package com.splashpatrol.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class BossInfo(
    val name: String,
    val hp: Float,
    val radius: Float,
    val sway: Float,
    val swaySpeed: Float,
    val interval: Float,
    val volley: Int,
    val shotSpeed: Float,
    val reward: Long,
)

val BOSSES = listOf(
    BossInfo("Big Ember", 230f, 105f, 180f, 1.0f, 1.8f, 2, 210f, 100),
    BossInfo("Slime King", 340f, 115f, 210f, 0.9f, 1.6f, 2, 225f, 250),
    BossInfo("Snow Grump", 460f, 105f, 220f, 1.2f, 1.9f, 3, 235f, 500),
    BossInfo("Rock Crusher", 600f, 120f, 190f, 1.3f, 1.7f, 3, 255f, 1_000),
    BossInfo("Storm Cloud", 720f, 110f, 250f, 1.7f, 1.9f, 4, 265f, 2_000),
    BossInfo("Lava Wyrm", 880f, 110f, 245f, 1.8f, 1.7f, 4, 280f, 4_000),
    BossInfo("Scrap Bot", 1_050f, 110f, 240f, 2.0f, 1.9f, 5, 290f, 8_000),
    BossInfo("The Void Eye", 1_150f, 120f, 250f, 2.2f, 1.8f, 4, 300f, 16_000),
)

class Shot(var x: Float, var y: Float, val vx: Float, val vy: Float) { var hp = 2f }

const val SHOT_RADIUS = 32f

/** One boss battle: soak the boss, and shoot down what it throws before it reaches you. */
class BossFight(val index: Int, power: Long = 0, private val rng: Random = Random.Default) {
    val info = BOSSES[index]
    var height = 1280f
    var x = W / 2
        private set
    var hp = info.hp
        private set
    var hearts = 3
        private set
    var hit = 0f
        private set
    var water = 100f
        private set
    var dry = false
        private set
    var hits = 0
    var strength = 1f
    var geyser = false
    var age = 0f
        private set

    val shots = ArrayList<Shot>()
    val drops = ArrayList<Drop>()
    val puffs = ArrayList<Puff>()
    val sounds = LinkedHashSet<Sfx>()

    val y get() = height - 450f + sin(age * 1.7f) * 40f
    val won get() = hp <= 0f
    val lost get() = hearts <= 0
    val enraged get() = hp < info.hp / 2
    /** Power from exploring helps a little, up to double damage. */
    private val powerBonus = 1f + min(1f, sqrt(power.toFloat()) / 600f)

    private var fireTimer = 0f
    private var attackTimer = 2.5f

    fun update(dt: Float, firing: Boolean, aimX: Float, aimY: Float) {
        if (won || lost) return
        age += dt
        hit = max(0f, hit - dt)
        x = W / 2 + sin(age * info.swaySpeed) * info.sway
        spray(dt, firing, aimX, aimY)
        attack(dt)
        moveDrops(dt)
        moveShots(dt)
        for (p in puffs) { p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt }
        puffs.removeAll { it.life <= 0f }
    }

    private fun spray(dt: Float, firing: Boolean, aimX: Float, aimY: Float) {
        fireTimer -= dt
        if (geyser || (firing && !dry)) {
            if (!geyser) {
                water = max(0f, water - 18f * dt)
                if (water <= 0f) { dry = true; sounds.add(Sfx.EMPTY) }
            }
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

    private fun attack(dt: Float) {
        attackTimer -= dt
        if (attackTimer > 0f) return
        attackTimer = info.interval * if (enraged) 0.65f else 1f
        sounds.add(Sfx.ROAR)
        // Below half health every attack also hurls a fast fireball in from one side.
        if (enraged) {
            val side = if (rng.nextBoolean()) 40f else W - 40f
            hurl(side, y, info.shotSpeed * 1.35f)
        }
        for (i in 0 until info.volley) {
            val fromX = (x + (i - (info.volley - 1) / 2f) * 110f).coerceIn(50f, W - 50f)
            val fromY = y - info.radius * 0.6f
            hurl(fromX, fromY, info.shotSpeed * (0.85f + rng.nextFloat() * 0.3f))
        }
    }

    /** Throws one fireball at the bottle. They don't all converge, so one stream can't catch them all. */
    private fun hurl(fromX: Float, fromY: Float, speed: Float) {
        val dx = NOZZLE_X + rng.nextFloat() * 220f - 110f - fromX
        val dy = NOZZLE_Y - fromY
        val length = sqrt(dx * dx + dy * dy)
        shots.add(Shot(fromX, fromY, dx / length * speed, dy / length * speed))
    }

    private fun moveDrops(dt: Float) {
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.vy += GRAVITY * dt
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.life -= dt
            val shot = shots.firstOrNull { s -> s.hp > 0f && near(d, s.x, s.y, SHOT_RADIUS + 6f) }
            when {
                shot != null -> {
                    shot.hp -= strength
                    landed(d)
                    it.remove()
                }
                near(d, x, y, info.radius) -> {
                    hp -= strength * powerBonus
                    hit = 0.08f
                    landed(d)
                    if (won) {
                        sounds.add(Sfx.VICTORY)
                        repeat(90) { burst(x + rng.nextFloat() * 200f - 100f, y + rng.nextFloat() * 200f - 100f, 1, true) }
                    }
                    it.remove()
                }
                d.life <= 0f || d.y < GARDEN_Y - 40f || abs(d.x) > W * 2 -> it.remove()
            }
        }
    }

    private fun landed(d: Drop) {
        hits++
        sounds.add(Sfx.HIT)
        burst(d.x, d.y, 1, false)
    }

    private fun moveShots(dt: Float) {
        val it = shots.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.x += s.vx * dt
            s.y += s.vy * dt
            if (s.hp <= 0f) {
                sounds.add(Sfx.SPLAT)
                burst(s.x, s.y, 10, true)
                it.remove()
            } else if (s.y <= NOZZLE_Y + 30f) {
                hearts--
                sounds.add(Sfx.OUCH)
                burst(s.x, s.y, 12, true)
                it.remove()
            }
        }
    }

    private fun near(d: Drop, cx: Float, cy: Float, r: Float) =
        (d.x - cx) * (d.x - cx) + (d.y - cy) * (d.y - cy) <= r * r

    private fun burst(x: Float, y: Float, n: Int, big: Boolean) {
        repeat(n) {
            puffs.add(Puff(x, y, rng.nextFloat() * 300f - 150f, rng.nextFloat() * 260f - 60f,
                0.15f + rng.nextFloat() * if (big) 0.6f else 0.25f, big))
        }
    }
}
