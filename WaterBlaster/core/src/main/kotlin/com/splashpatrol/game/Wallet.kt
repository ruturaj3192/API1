package com.splashpatrol.game

/** Pretend money, earned only by playing. Nothing here buys anything with real money. */
class Wallet(startCash: Long = 0, startOwned: Int = 1) {
    var cash = startCash
        private set
    /** One bit per skin; the Classic skin is always owned. */
    var owned = startOwned or 1
        private set

    fun owns(skin: Int) = owned and (1 shl skin) != 0

    fun earn(amount: Long) { cash += amount }

    /** Returns true if the skin was bought just now. */
    fun buy(skin: Int): Boolean {
        val price = SKINS[skin].price
        if (owns(skin) || cash < price) return false
        cash -= price
        owned = owned or (1 shl skin)
        return true
    }
}

val BOSS_PRIZES = longArrayOf(150, 300, 500, 800, 1_200, 1_700, 2_400, 3_500)

/** The first win pays in full; rematches pay a quarter. */
fun bossPrize(index: Int, firstWin: Boolean) = if (firstWin) BOSS_PRIZES[index] else BOSS_PRIZES[index] / 4
