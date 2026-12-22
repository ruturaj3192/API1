package com.splashpatrol.game

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

class WorldTest {
    private val dt = 1f / 60f

    @Test
    fun doingNothingLosesTheGarden() {
        val w = World(Random(1))
        repeat(60 * 120) { w.update(dt, false, 0f, 0f) }
        assertTrue(w.over)
    }

    @Test
    fun aimingAtTheNearestImpClearsWaves() {
        val w = World(Random(1))
        var frames = 0
        while (!w.over && w.wave < 4 && frames++ < 60 * 300) {
            val t = w.imps.minByOrNull { it.y }
            w.update(dt, t != null, t?.x ?: 0f, t?.y ?: 0f)
        }
        assertTrue(w.wave >= 4, "reached wave ${w.wave}")
        assertTrue(w.score > 0)
    }

    @Test
    fun holdingEmptiesTheBottleAndLiftingRefillsIt() {
        val w = World(Random(1))
        repeat(60 * 6) { w.update(dt, true, 360f, 800f) }
        assertTrue(w.water < 40f)
        repeat(60 * 4) { w.update(dt, false, 0f, 0f) }
        assertTrue(w.water > 90f)
    }
}
