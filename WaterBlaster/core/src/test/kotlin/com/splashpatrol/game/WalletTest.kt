package com.splashpatrol.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WalletTest {
    @Test
    fun aSkinIsBoughtOnceAndOnlyWithEnoughCash() {
        val w = Wallet()
        assertTrue(w.owns(0))
        assertFalse(w.buy(1))
        w.earn(250)
        assertTrue(w.buy(1))
        assertEquals(50L, w.cash)
        assertFalse(w.buy(1))
        assertEquals(50L, w.cash)
    }

    @Test
    fun rematchesPayLess() {
        assertEquals(150L, bossPrize(0, true))
        assertEquals(37L, bossPrize(0, false))
    }
}
