package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity

/** The position (lower left) kept empty in a first ring for the All apps item. */
const val SUMMON_ALL_APPS_POSITION: Int = 5

/**
 * A first ring: up to seven distinct apps from [mostUsed], topped up from [favourites], placed clockwise from the top.
 * The lower left position is left empty for All apps; with fewer apps the later positions stay empty.
 */
fun firstSummonRing(
    mostUsed: List<AppIdentity>,
    favourites: List<AppIdentity>,
): SummonPositions {
    val apps = (mostUsed + favourites).distinct().take(SUMMON_POSITION_COUNT - 1)
    var ring = SummonPositions.EMPTY
    val free = (0 until SUMMON_POSITION_COUNT).filter { it != SUMMON_ALL_APPS_POSITION }
    apps.forEachIndexed { i, app -> ring = ring.placed(free[i], SummonSlot.App(app)) }
    return ring
}
