package com.splashpatrol.game

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdventureTest {
    private val dt = 1f / 60f

    private fun Adventure.spray(seconds: Int, x: Float, y: Float) =
        repeat(60 * seconds) { update(dt, true, x, y) }

    @Test
    fun hittingThingsAddsPower() {
        val a = Adventure(rng = Random(1))
        a.spray(2, 360f, 500f)
        assertTrue(a.power > 20, "power ${a.power}")
    }

    @Test
    fun wallHoldsUntilYouAreStrongEnough() {
        val a = Adventure(rng = Random(1))
        a.spray(5, 120f, a.wallBottom + 40f)
        assertEquals(0, a.opened)
        assertEquals(0, a.wallHits)
        assertEquals("You need 200 power!", a.message)
    }

    @Test
    fun strongEnoughBreaksIntoTheNextWorld() {
        val a = Adventure(startPower = WALL_NEEDS[2], startOpened = 2, rng = Random(1))
        a.spray(5, 360f, a.wallBottom + 40f)
        assertEquals(3, a.opened)
        assertEquals(1, a.place)
    }

    @Test
    fun aPlayerCanBreakEveryWorld() {
        val a = Adventure(rng = Random(1))
        var frames = 0
        var resting = false
        while (a.opened < WALL_NEEDS.size && frames < 60 * 60 * 30) {
            if (a.dry) resting = true
            if (a.water >= 100f) resting = false
            val block = a.blocks.firstOrNull { it.alive }
            val useWall = a.wallStanding && a.strongEnough
            a.update(
                dt, !resting,
                if (useWall) 360f else block?.x ?: 360f,
                if (useWall) a.wallBottom + 40f else block?.y ?: 500f,
            )
            frames++
        }
        println("All walls broken after ${frames / 3600} minutes, power ${a.power}")
        assertEquals(WALL_NEEDS.size, a.opened)
    }
}
