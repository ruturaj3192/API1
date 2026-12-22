package com.splashpatrol.game

import kotlin.math.max
import kotlin.math.min

const val MENTOS_HITS = 100f
const val POUR_TIME = 1.4f
const val GEYSER_TIME = 6f

/** The cola bottle's power-up: fill the meter, pour in Mentos, then ride the geyser. */
class Mentos {
    var charge = 0f
        private set
    var pouring = 0f
        private set
    var erupting = 0f
        private set
    val idle get() = pouring <= 0f && erupting <= 0f
    val ready get() = idle && charge >= 1f

    fun addHits(hits: Int) { if (idle) charge = min(1f, charge + hits / MENTOS_HITS) }

    /** Starts the pour. [free] skips the meter, for the gold bubble. */
    fun pour(free: Boolean = false): Boolean {
        if (!idle || (!free && !ready)) return false
        charge = 0f
        pouring = POUR_TIME
        return true
    }

    /** Returns true on the frame the eruption begins. */
    fun update(dt: Float): Boolean {
        if (pouring > 0f) {
            pouring -= dt
            if (pouring <= 0f) { erupting = GEYSER_TIME; return true }
        } else erupting = max(0f, erupting - dt)
        return false
    }

    fun reset() { charge = 0f; pouring = 0f; erupting = 0f }
}
