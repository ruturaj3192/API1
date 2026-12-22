package com.splashpatrol.game

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BossFightTest {
    private val dt = 1f / 60f

    @Test
    fun ignoringABossLosesTheFight() {
        val f = BossFight(0, rng = Random(1))
        repeat(60 * 60) { f.update(dt, false, 0f, 0f) }
        assertTrue(f.lost)
    }

    /** Plays one fight, changing target only every [react] frames and aiming off by up to [error]. */
    private fun play(i: Int, strength: Float, react: Int, error: Float, seed: Int): BossFight {
        val f = BossFight(i, rng = Random(seed))
        val wobble = Random(seed + 100)
        f.strength = strength
        var frames = 0
        var x = f.x
        var y = f.y
        while (!f.won && !f.lost && frames < 60 * 300) {
            if (frames % react == 0) {
                // Deal with a fireball once it is low enough to matter, otherwise hit the boss.
                val threat = f.shots.filter { it.y < 750f }.minByOrNull { it.y }
                x = (threat?.x ?: f.x) + wobble.nextFloat() * 2 * error - error
                y = (threat?.y ?: f.y) + wobble.nextFloat() * 2 * error - error
            }
            f.update(dt, !f.dry, x, y)
            frames++
        }
        return f
    }

    @Test
    fun everyBossCanBeBeatenWithTheFreeSkin() {
        for (i in BOSSES.indices) {
            val wins = (0 until 10).count { play(i, 1f, 1, 0f, it).won }
            println("sharp, free skin, ${BOSSES[i].name}: $wins/10")
            assertTrue(wins > 0, BOSSES[i].name)
        }
    }

    @Test
    fun reportHowAnAverageAimFares() {
        for (i in BOSSES.indices) {
            val free = (0 until 20).count { play(i, 1f, 15, 35f, it).won }
            val cola = (0 until 20).count { play(i, 2f, 15, 35f, it).won }
            println("average, ${BOSSES[i].name}: free skin $free/20, best skin $cola/20")
        }
    }

    @Test
    fun mentosNeedsAFullMeterThenErupts() {
        val m = Mentos()
        assertEquals(false, m.pour())
        m.addHits(MENTOS_HITS.toInt())
        assertTrue(m.pour())
        repeat(100) { m.update(dt) }
        assertTrue(m.erupting > 0f)
    }
}
