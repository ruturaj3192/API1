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

    @Test
    fun everyBossCanBeBeatenWithTheSkinYouHaveByThen() {
        for (i in BOSSES.indices) {
            val f = BossFight(i, rng = Random(i))
            f.strength = SKINS[i].strength
            var frames = 0
            while (!f.won && !f.lost && frames++ < 60 * 300) {
                val threat = f.shots.minByOrNull { it.y }
                f.update(dt, !f.dry, threat?.x ?: f.x, threat?.y ?: f.y)
            }
            println("${BOSSES[i].name}: won=${f.won} hearts=${f.hearts} seconds=${frames / 60}")
            assertTrue(f.won, BOSSES[i].name)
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
