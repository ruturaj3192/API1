package com.splashpatrol.game

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdventureTest {
    private val dt = 1f / 60f

    private fun Adventure.spray(seconds: Int, x: Float, y: Float, z: Float) =
        repeat(60 * seconds) { update(dt, true, x, y, z) }

    @Test
    fun everyBullseyeCanBeHitFromTheStart() {
        for (i in 0 until 3) {
            val a = Adventure(rng = Random(1))
            val b = a.bullseyes[i]
            a.spray(2, b.x, b.y, b.z)
            assertTrue(a.trainingScore >= b.points, "${b.name} scored ${a.trainingScore}")
        }
    }

    @Test
    fun wallStopsYouUntilYouAreStrongEnoughToBreakIt() {
        val a = Adventure(rng = Random(1))
        repeat(60 * 20) { a.walk(dt, 1f, 0f) }
        assertTrue(a.z > wallZ(0))
        a.spray(4, 2f, 2f, wallZ(0))
        assertEquals(0, a.opened)

        a.reward(WALL_NEEDS[0])
        a.spray(5, 2f, 4f, wallZ(0))
        assertEquals(1, a.opened)
        repeat(60 * 5) { a.walk(dt, 1f, 0f) }
        assertTrue(a.z < wallZ(0))
    }

    @Test
    fun breakingTheThirdWallReachesTheNextWorld() {
        val a = Adventure(startPower = WALL_NEEDS[2], startOpened = 2, rng = Random(1))
        repeat(60 * 20) { a.walk(dt, 1f, 0f) }
        a.spray(5, 2f, 4f, wallZ(2))
        assertEquals(3, a.opened)
    }

    @Test
    fun smashingCratesAddsPower() {
        val a = Adventure(rng = Random(1))
        val c = a.crates.first()
        a.x = c.x
        a.z = c.z + 7f
        a.spray(5, c.x, c.y, c.z)
        assertTrue(a.smashed > 0 && a.power > 30, "power ${a.power}")
    }
}
