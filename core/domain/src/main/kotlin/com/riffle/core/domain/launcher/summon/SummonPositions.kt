package com.riffle.core.domain.launcher.summon

/** How many fixed positions the Summon ring has: eight, clockwise from the top. */
const val SUMMON_POSITION_COUNT: Int = 8

/**
 * The Summon ring as eight fixed positions, clockwise from the top, each holding a [SummonSlot] or nothing, plus a
 * [shelf] of items kept off the ring so taking one off is never a loss. Every operation returns a new value and moves
 * only the positions it names; a slot appears at most once across the ring and the shelf.
 */
data class SummonPositions(
    val positions: List<SummonSlot?> = List(SUMMON_POSITION_COUNT) { null },
    val shelf: List<SummonSlot> = emptyList(),
) {
    init {
        require(positions.size == SUMMON_POSITION_COUNT) { "The ring has exactly $SUMMON_POSITION_COUNT positions" }
    }

    /** Whether [slot] is on the ring or on the shelf. */
    fun contains(slot: SummonSlot): Boolean = slot in positions || slot in shelf

    /** The position [slot] sits at on the ring, or -1 when it is not on the ring. */
    fun indexOf(slot: SummonSlot): Int = positions.indexOf(slot)

    /** The first empty position, clockwise from the top, or -1 when the ring is full. */
    fun firstEmpty(): Int = positions.indexOfFirst { it == null }

    /**
     * [slot] at [index]. The previous occupant goes to the end of the shelf; a slot already elsewhere on the ring swaps
     * places with the one at [index] instead, and one on the shelf leaves it.
     */
    fun placed(
        index: Int,
        slot: SummonSlot,
    ): SummonPositions {
        if (index !in positions.indices) return this
        val existing = indexOf(slot)
        if (existing == index) return this
        if (existing >= 0) return swapped(existing, index)
        val previous = positions[index]
        val updated = positions.toMutableList().apply { set(index, slot) }
        val newShelf = shelf.filterNot { it == slot }.let { if (previous != null) it + previous else it }
        return SummonPositions(updated, newShelf)
    }

    /** The items at [a] and [b] trade places; either may be empty. */
    fun swapped(
        a: Int,
        b: Int,
    ): SummonPositions {
        if (a !in positions.indices || b !in positions.indices || a == b) return this
        val updated = positions.toMutableList().apply {
            val atA = this[a]
            this[a] = this[b]
            this[b] = atA
        }
        return copy(positions = updated)
    }

    /** [index] becomes empty; whatever sat there goes to the end of the shelf. */
    fun cleared(index: Int): SummonPositions {
        val occupant = positions.getOrNull(index) ?: return this
        return SummonPositions(positions.toMutableList().apply { set(index, null) }, shelf + occupant)
    }

    /** [slot] on the shelf, taken off the ring if it was there; unchanged when it is already shelved. */
    fun shelved(slot: SummonSlot): SummonPositions {
        if (slot in shelf) return this
        val at = indexOf(slot)
        return if (at >= 0) cleared(at) else copy(shelf = shelf + slot)
    }

    /** [slot] off the shelf; the ring is untouched. */
    fun unshelved(slot: SummonSlot): SummonPositions = if (slot in shelf) copy(shelf = shelf - slot) else this

    /** The ring's items in order followed by the shelf, for readers of [SummonSettings.slots] that predate positions. */
    fun toLegacySlots(): List<SummonSlot> = positions.filterNotNull() + shelf

    companion object {
        val EMPTY: SummonPositions = SummonPositions()

        /**
         * Positions from an old ordered list: the first [slotCount] (3 to 8) distinct slots fill positions from the top
         * in order, the rest of the positions stay empty, and the remaining slots become the shelf.
         */
        fun fromLegacy(
            slots: List<SummonSlot>,
            slotCount: Int,
        ): SummonPositions {
            val count = slotCount.coerceIn(MIN_SUMMON_SLOT_COUNT, MAX_SUMMON_SLOT_COUNT)
            val distinct = slots.distinct()
            val ring = distinct.take(count)
            val positions: List<SummonSlot?> = List(SUMMON_POSITION_COUNT) { ring.getOrNull(it) }
            return SummonPositions(positions, distinct.drop(count))
        }
    }
}
