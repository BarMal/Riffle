package com.riffle.core.domain.launcher.summon

import kotlin.math.roundToInt

/** What a spot on an item's outer ring does. */
sealed interface SummonOuterChip {
    /** Edit the item where it sits. */
    data object Edit : SummonOuterChip

    /** Go into a category or More. */
    data object GoIn : SummonOuterChip

    /** Go into an app's whole fan, when only its first three actions have a chip. */
    data object All : SummonOuterChip

    /** One of an app's first three children, by its index among them. */
    data class Child(
        val index: Int,
    ) : SummonOuterChip
}

/**
 * The outer ring: a second depth past an item, in 20 degree steps either side of its direction. Edit sits one step
 * anticlockwise; an app's first three actions sit on the other side; straight on is the way in for a category and
 * "all" for an app with more than three actions (and stays clear on a short app, so overshooting it still launches).
 * The distances are proportional to the ring radius, so they scale with it.
 */
object SummonOuterRing {
    const val STEP_DEGREES: Float = 20f
    const val MIN_OFFSET: Int = -2
    const val MAX_OFFSET: Int = 2
    const val EDIT_OFFSET: Int = -1
    const val GO_OFFSET: Int = 0

    private const val ENTER_FACTOR = 0.31f
    private const val LEAVE_FACTOR = 0.23f
    private const val CHILD_FACTOR = 0.44f
    private const val CHILD_CHIPS = 3
    private val CHILD_OFFSETS = listOf(1, 2, -2)

    /** How far from the centre the finger goes to step out onto the outer ring. */
    fun enterDistance(radius: Float): Float = radius * (1f + ENTER_FACTOR)

    /** How far in it must come back to free the aim again (nearer than [enterDistance], so it does not flicker). */
    fun leaveDistance(radius: Float): Float = radius * (1f + LEAVE_FACTOR)

    /** How far out the finger goes, on a child chip, to go into that child. */
    fun childDistance(
        outerRadius: Float,
        radius: Float,
    ): Float = outerRadius + radius * CHILD_FACTOR

    /** The chips of [item] by offset, given its [children]; empty when it has none (an action leaf, or Back). */
    fun chipsFor(
        item: SummonReachItem,
        children: List<SummonReachItem>,
    ): Map<Int, SummonOuterChip> =
        buildMap {
            when (item.role) {
                SummonReachRole.APP, SummonReachRole.ACTION -> putChildren(item, children)
                SummonReachRole.CATEGORY, SummonReachRole.MORE ->
                    if (item.childCount > 0) put(GO_OFFSET, SummonOuterChip.GoIn)
            }
            if (item.role == SummonReachRole.APP || item.role == SummonReachRole.CATEGORY) {
                put(EDIT_OFFSET, SummonOuterChip.Edit)
            }
        }

    /** The offset under a finger [relativeDegrees] from the item's direction, clamped to the ring's reach. */
    fun offsetOf(relativeDegrees: Float): Int =
        (relativeDegrees / STEP_DEGREES).roundToInt().coerceIn(MIN_OFFSET, MAX_OFFSET)

    /** The chip at [offset]: its own, or for a category or More any offset forward of Edit counts as going in. */
    fun chipAt(
        item: SummonReachItem,
        chips: Map<Int, SummonOuterChip>,
        offset: Int,
    ): Int? =
        when {
            offset in chips -> offset
            (item.role == SummonReachRole.CATEGORY || item.role == SummonReachRole.MORE) &&
                GO_OFFSET in chips && offset >= GO_OFFSET -> GO_OFFSET
            else -> null
        }

    private fun MutableMap<Int, SummonOuterChip>.putChildren(
        item: SummonReachItem,
        children: List<SummonReachItem>,
    ) {
        children.take(CHILD_CHIPS).indices.forEach { put(CHILD_OFFSETS[it], SummonOuterChip.Child(it)) }
        if (item.childCount > CHILD_CHIPS) put(GO_OFFSET, SummonOuterChip.All)
    }
}
