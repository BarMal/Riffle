package com.riffle.core.domain.launcher.summon

import kotlin.math.roundToInt

/** What a spot on an item's outer ring does. */
sealed interface SummonOuterChip {
    /** Edit the item where it sits. */
    data object Edit : SummonOuterChip

    /** Go into anything that holds more: an app, a category, More. */
    data object GoIn : SummonOuterChip
}

/**
 * The outer ring: a second depth past an item, in 20 degree steps either side of its direction. Edit sits one step
 * anticlockwise; straight on, and anywhere forward of it, is the way in for anything that holds more. The distances
 * are proportional to the ring radius, so they scale with it.
 */
object SummonOuterRing {
    const val STEP_DEGREES: Float = 20f
    const val MIN_OFFSET: Int = -2
    const val MAX_OFFSET: Int = 2
    const val EDIT_OFFSET: Int = -1
    const val GO_OFFSET: Int = 0

    private const val ENTER_FACTOR = 0.31f
    private const val LEAVE_FACTOR = 0.23f

    /** How far from the centre the finger goes to step out onto the outer ring. */
    fun enterDistance(radius: Float): Float = radius * (1f + ENTER_FACTOR)

    /** How far in it must come back to free the aim again (nearer than [enterDistance], so it does not flicker). */
    fun leaveDistance(radius: Float): Float = radius * (1f + LEAVE_FACTOR)

    /** The chips of [item] by offset; empty for a leaf that cannot be edited (an action, Open). */
    fun chipsFor(item: SummonReachItem): Map<Int, SummonOuterChip> =
        buildMap {
            if (item.childCount > 0) put(GO_OFFSET, SummonOuterChip.GoIn)
            if (item.role == SummonReachRole.APP || item.role == SummonReachRole.CATEGORY) {
                put(EDIT_OFFSET, SummonOuterChip.Edit)
            }
        }

    /** The offset under a finger [relativeDegrees] from the item's direction, clamped to the ring's reach. */
    fun offsetOf(relativeDegrees: Float): Int =
        (relativeDegrees / STEP_DEGREES).roundToInt().coerceIn(MIN_OFFSET, MAX_OFFSET)

    /** The chip at [offset]: its own, or any offset forward of Edit counts as going in. */
    fun chipAt(
        chips: Map<Int, SummonOuterChip>,
        offset: Int,
    ): Int? =
        when {
            offset in chips -> offset
            GO_OFFSET in chips && offset >= GO_OFFSET -> GO_OFFSET
            else -> null
        }
}
