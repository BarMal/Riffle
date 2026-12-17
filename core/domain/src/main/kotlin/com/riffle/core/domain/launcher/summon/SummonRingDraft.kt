package com.riffle.core.domain.launcher.summon

/** What the last edit to a [SummonRingDraft] did, for the words beside its Undo. */
enum class SummonDraftChange {
    /** Two occupied positions traded places. */
    Swapped,

    /** An item was put at a position (moved to an empty one, or taken from the shelf). */
    Placed,

    /** An item left the ring for the shelf, or the shelf altogether. */
    Removed,
}

/**
 * The ring being edited: [positions] plus a stack of what each edit replaced, so every edit can be undone, one at a
 * time, newest first. Every edit moves only the positions or shelf items it names, and one that would change nothing
 * leaves the draft (and its Undo) as it was. At most [MAX_UNDO] edits are remembered.
 */
class SummonRingDraft private constructor(
    val positions: SummonPositions,
    private val history: List<Step>,
) {
    constructor(positions: SummonPositions) : this(positions, emptyList())

    private class Step(
        val before: SummonPositions,
        val change: SummonDraftChange,
    )

    val canUndo: Boolean get() = history.isNotEmpty()

    /** How many edits Undo would step back through. */
    val undoDepth: Int get() = history.size

    /** The newest edit still in effect, or null when there is none to undo. */
    val lastChange: SummonDraftChange? get() = history.lastOrNull()?.change

    /** The items at [a] and [b] trade places; moving an item to an empty position counts as placing it. */
    fun swap(
        a: Int,
        b: Int,
    ): SummonRingDraft {
        val both = positions.positions.getOrNull(a) != null && positions.positions.getOrNull(b) != null
        return edit(positions.swapped(a, b), if (both) SummonDraftChange.Swapped else SummonDraftChange.Placed)
    }

    /** [slot] at [index]; what was there goes to the shelf, or trades places with [slot] when it was on the ring. */
    fun place(
        index: Int,
        slot: SummonSlot,
    ): SummonRingDraft {
        val change =
            if (slot in positions.positions && positions.positions.getOrNull(index) != null) {
                SummonDraftChange.Swapped
            } else {
                SummonDraftChange.Placed
            }
        return edit(positions.placed(index, slot), change)
    }

    /** [index] becomes empty and its item goes to the shelf. */
    fun clear(index: Int): SummonRingDraft = edit(positions.cleared(index), SummonDraftChange.Removed)

    /** The shelf's [slot] to [index]; what was there goes to the shelf. Nothing happens if [slot] is not shelved. */
    fun takeFromShelf(
        slot: SummonSlot,
        index: Int,
    ): SummonRingDraft = if (slot in positions.shelf) place(index, slot) else this

    /** [slot] kept on the shelf (a new item with nowhere on the ring to go). */
    fun addToShelf(slot: SummonSlot): SummonRingDraft = edit(positions.shelved(slot), SummonDraftChange.Placed)

    /** [slot] gone from the shelf; the ring is untouched. */
    fun dropFromShelf(slot: SummonSlot): SummonRingDraft = edit(positions.unshelved(slot), SummonDraftChange.Removed)

    /** The ring as it was before the newest edit. */
    fun undo(): SummonRingDraft =
        if (history.isEmpty()) this else SummonRingDraft(history.last().before, history.dropLast(1))

    /** The item at [index] swapped for [slot] in place (an edited shortcut); nothing else moves. */
    fun replace(
        index: Int,
        slot: SummonSlot,
    ): SummonRingDraft {
        val held = positions.positions.getOrNull(index) != null && !positions.contains(slot)
        val next = positions.positions.toMutableList().apply { if (held) set(index, slot) }
        return edit(SummonPositions(next, positions.shelf), SummonDraftChange.Placed)
    }

    private fun edit(
        next: SummonPositions,
        change: SummonDraftChange,
    ): SummonRingDraft =
        if (next == positions) {
            this
        } else {
            SummonRingDraft(next, (history + Step(positions, change)).takeLast(MAX_UNDO))
        }

    companion object {
        const val MAX_UNDO: Int = 20
    }
}
