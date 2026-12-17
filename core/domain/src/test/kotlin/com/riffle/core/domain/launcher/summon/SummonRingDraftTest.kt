package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SummonRingDraftTest {
    private fun app(name: String) = SummonSlot.App(AppIdentity(AppPackageName("pkg.$name"), AppActivityName("$name.M")))

    private val mail = app("mail")
    private val maps = app("maps")
    private val notes = app("notes")
    private val clock = app("clock")

    private fun draft(
        vararg at: Pair<Int, SummonSlot>,
        shelf: List<SummonSlot> = emptyList(),
    ): SummonRingDraft {
        val ring = MutableList<SummonSlot?>(SUMMON_POSITION_COUNT) { null }
        at.forEach { (index, slot) -> ring[index] = slot }
        return SummonRingDraft(SummonPositions(ring, shelf))
    }

    @Test
    fun swapTradesTwoOccupiedPositionsAndTouchesNoOther() {
        val start = draft(0 to mail, 2 to maps, 5 to notes)
        val swapped = start.swap(0, 2)
        assertEquals(listOf(maps, null, mail, null, null, notes, null, null), swapped.positions.positions)
        assertEquals(SummonDraftChange.Swapped, swapped.lastChange)
    }

    @Test
    fun swapWithAnEmptyPositionMovesTheItem() {
        val moved = draft(0 to mail).swap(0, 4)
        assertNull(moved.positions.positions[0])
        assertEquals(mail, moved.positions.positions[4])
        assertEquals(SummonDraftChange.Placed, moved.lastChange)
    }

    @Test
    fun placeOntoAnEmptyPositionFillsIt() {
        val placed = draft(0 to mail, shelf = listOf(maps)).place(3, maps)
        assertEquals(maps, placed.positions.positions[3])
        assertEquals(emptyList(), placed.positions.shelf)
        assertEquals(SummonDraftChange.Placed, placed.lastChange)
    }

    @Test
    fun placeOntoAnOccupiedPositionShelvesThePreviousOccupant() {
        val placed = draft(3 to mail, shelf = listOf(maps)).place(3, maps)
        assertEquals(maps, placed.positions.positions[3])
        assertEquals(listOf(mail), placed.positions.shelf)
    }

    @Test
    fun placingAnItemAlreadyOnTheRingSwapsAndNeverDuplicates() {
        val placed = draft(0 to mail, 1 to maps).place(1, mail)
        assertEquals(mail, placed.positions.positions[1])
        assertEquals(maps, placed.positions.positions[0])
        assertEquals(SummonDraftChange.Swapped, placed.lastChange)
        assertEquals(emptyList(), placed.positions.shelf)
    }

    @Test
    fun clearSendsTheItemToTheShelf() {
        val cleared = draft(0 to mail, 1 to maps).clear(0)
        assertNull(cleared.positions.positions[0])
        assertEquals(maps, cleared.positions.positions[1])
        assertEquals(listOf(mail), cleared.positions.shelf)
        assertEquals(SummonDraftChange.Removed, cleared.lastChange)
    }

    @Test
    fun takeFromShelfPlacesItAndIgnoresAnItemThatIsNotShelved() {
        val start = draft(0 to mail, shelf = listOf(maps))
        assertEquals(maps, start.takeFromShelf(maps, 5).positions.positions[5])
        assertSame(start, start.takeFromShelf(notes, 5))
    }

    @Test
    fun addToShelfAndDropFromShelfOnlyTouchTheShelf() {
        val start = draft(0 to mail)
        val shelved = start.addToShelf(maps)
        assertEquals(listOf(maps), shelved.positions.shelf)
        assertEquals(start.positions.positions, shelved.positions.positions)
        val dropped = shelved.dropFromShelf(maps)
        assertEquals(emptyList(), dropped.positions.shelf)
        assertEquals(SummonDraftChange.Removed, dropped.lastChange)
    }

    @Test
    fun undoRevertsEachKindOfEdit() {
        val start = draft(0 to mail, 1 to maps, shelf = listOf(notes))
        val edits =
            listOf<(SummonRingDraft) -> SummonRingDraft>(
                { it.swap(0, 1) },
                { it.place(4, notes) },
                { it.clear(0) },
                { it.addToShelf(clock) },
                { it.dropFromShelf(notes) },
            )
        edits.forEach { edit ->
            val edited = edit(start)
            assertTrue(edited.canUndo)
            assertEquals(start.positions, edited.undo().positions)
            assertFalse(edited.undo().canUndo)
        }
    }

    @Test
    fun undoStepsBackOneEditAtATimeAndReportsTheEarlierChange() {
        val first = draft(0 to mail, 1 to maps).swap(0, 1)
        val second = first.clear(0)
        assertEquals(2, second.undoDepth)
        assertEquals(SummonDraftChange.Removed, second.lastChange)
        val back = second.undo()
        assertEquals(first.positions, back.positions)
        assertEquals(SummonDraftChange.Swapped, back.lastChange)
        assertEquals(1, back.undoDepth)
    }

    @Test
    fun anEditThatChangesNothingLeavesNoUndo() {
        val start = draft(0 to mail)
        assertSame(start, start.swap(0, 0))
        assertSame(start, start.clear(3))
        assertSame(start, start.place(0, mail))
        assertFalse(start.canUndo)
        assertNull(start.lastChange)
        assertSame(start, start.undo())
    }

    @Test
    fun replaceChangesOnlyTheNamedPositionAndUndoes() {
        val start = draft(0 to mail, 1 to maps)
        val replaced = start.replace(0, notes)
        assertEquals(listOf(notes, maps), replaced.positions.positions.take(2))
        assertEquals(start.positions, replaced.undo().positions)
        assertSame(start, start.replace(3, notes))
        assertSame(start, start.replace(0, maps))
    }

    @Test
    fun theUndoStackIsBounded() {
        var d = draft(0 to mail)
        repeat(SummonRingDraft.MAX_UNDO + 5) { d = d.swap(0, 1) }
        assertEquals(SummonRingDraft.MAX_UNDO, d.undoDepth)
    }

    @Test
    fun noSlotEverAppearsTwice() {
        var d = draft(0 to mail, 1 to maps, shelf = listOf(notes, clock))
        d = d.place(0, notes).place(1, clock).swap(0, 1).takeFromShelf(mail, 6).place(6, maps).clear(1)
        val all = d.positions.positions.filterNotNull() + d.positions.shelf
        assertEquals(all.distinct(), all)
    }
}
