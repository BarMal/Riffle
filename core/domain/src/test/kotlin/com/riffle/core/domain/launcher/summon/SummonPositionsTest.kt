package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SummonPositionsTest {
    private fun slot(name: String): SummonSlot =
        SummonSlot.App(AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main")))

    private val a = slot("a")
    private val b = slot("b")
    private val c = slot("c")
    private val d = slot("d")

    private fun ring(vararg items: SummonSlot?): SummonPositions =
        SummonPositions(List(SUMMON_POSITION_COUNT) { items.getOrNull(it) })

    private fun SummonPositions.all(): List<SummonSlot> = positions.filterNotNull() + shelf

    @Test
    fun anEmptyRingHasEightEmptyPositionsAndNoShelf() {
        assertEquals(8, SummonPositions.EMPTY.positions.size)
        assertTrue(SummonPositions.EMPTY.positions.all { it == null })
        assertTrue(SummonPositions.EMPTY.shelf.isEmpty())
        assertEquals(0, SummonPositions.EMPTY.firstEmpty())
    }

    @Test
    fun placingIntoAnEmptyPositionMovesNothingElse() {
        val before = ring(a, null, b)
        val after = before.placed(5, c)
        assertEquals(c, after.positions[5])
        val others = { p: SummonPositions -> p.positions.filterIndexed { i, _ -> i != 5 } }
        assertEquals(others(before), others(after))
        assertTrue(after.shelf.isEmpty())
    }

    @Test
    fun placingOverAnOccupantSendsItToTheEndOfTheShelf() {
        val before = SummonPositions(ring(a, b).positions, listOf(c))
        val after = before.placed(1, d)
        assertEquals(d, after.positions[1])
        assertEquals(a, after.positions[0])
        assertEquals(listOf(c, b), after.shelf)
    }

    @Test
    fun placingASlotAlreadyOnTheRingSwapsAndShelvesNothing() {
        val before = ring(a, b, null, c)
        val after = before.placed(3, a)
        assertEquals(ring(c, b, null, a), after)
        val toEmpty = before.placed(6, a)
        assertEquals(ring(null, b, null, c, null, null, a), toEmpty)
        assertTrue(toEmpty.shelf.isEmpty())
    }

    @Test
    fun placingASlotAlreadyAtThatPositionChangesNothing() {
        val before = ring(a, b)
        assertSame(before, before.placed(0, a))
    }

    @Test
    fun placingAShelvedSlotTakesItOffTheShelf() {
        val before = SummonPositions(ring(a).positions, listOf(b, c))
        val after = before.placed(2, b)
        assertEquals(b, after.positions[2])
        assertEquals(listOf(c), after.shelf)
    }

    @Test
    fun placingAShelvedSlotOverAnOccupantShelvesTheOccupant() {
        val before = SummonPositions(ring(a).positions, listOf(b, c))
        val after = before.placed(0, b)
        assertEquals(b, after.positions[0])
        assertEquals(listOf(c, a), after.shelf)
    }

    @Test
    fun swappingTradesTwoPositionsEitherMayBeEmpty() {
        val before = ring(a, b, c)
        assertEquals(ring(c, b, a), before.swapped(0, 2))
        assertEquals(ring(null, b, c, a), before.swapped(0, 3))
        assertSame(before, before.swapped(1, 1))
    }

    @Test
    fun clearingShelvesTheOccupantAndEmptiesThePosition() {
        val before = SummonPositions(ring(a, b, c).positions, listOf(d))
        val after = before.cleared(1)
        assertNull(after.positions[1])
        assertEquals(listOf(d, b), after.shelf)
        assertEquals(before.positions[0], after.positions[0])
        assertEquals(before.positions[2], after.positions[2])
    }

    @Test
    fun clearingAnEmptyPositionChangesNothing() {
        val before = ring(a)
        assertSame(before, before.cleared(4))
    }

    @Test
    fun shelvingAddsOnceAndTakesAnItemOffTheRing() {
        val before = ring(a, b)
        val shelved = before.shelved(c)
        assertEquals(listOf(c), shelved.shelf)
        assertSame(shelved, shelved.shelved(c))
        val offRing = before.shelved(a)
        assertNull(offRing.positions[0])
        assertEquals(b, offRing.positions[1])
        assertEquals(listOf(a), offRing.shelf)
    }

    @Test
    fun unshelvingRemovesFromTheShelfOnly() {
        val before = SummonPositions(ring(a).positions, listOf(b, c))
        assertEquals(listOf(c), before.unshelved(b).shelf)
        assertEquals(before.positions, before.unshelved(b).positions)
        assertSame(before, before.unshelved(d))
    }

    @Test
    fun lookupsFindRingAndShelf() {
        val p = SummonPositions(ring(a, null, b).positions, listOf(c))
        assertTrue(p.contains(a))
        assertTrue(p.contains(c))
        assertTrue(!p.contains(d))
        assertEquals(2, p.indexOf(b))
        assertEquals(-1, p.indexOf(c))
        assertEquals(1, p.firstEmpty())
    }

    @Test
    fun firstEmptyIsMinusOneOnAFullRing() {
        val full = SummonPositions(List(8) { slot("s$it") })
        assertEquals(-1, full.firstEmpty())
    }

    @Test
    fun outOfRangeIndicesReturnTheValueUnchanged() {
        val p = ring(a, b)
        assertSame(p, p.placed(-1, c))
        assertSame(p, p.placed(8, c))
        assertSame(p, p.swapped(0, 8))
        assertSame(p, p.swapped(-1, 0))
        assertSame(p, p.cleared(9))
    }

    @Test
    fun noSlotEverAppearsTwiceAcrossRingAndShelf() {
        val items = listOf(a, b, c, d)
        var p = SummonPositions.EMPTY
        for (step in 0 until 200) {
            val item = items[step % items.size]
            p =
                when (step % 5) {
                    0 -> p.placed(step % 8, item)
                    1 -> p.swapped(step % 8, (step * 3) % 8)
                    2 -> p.cleared((step * 5) % 8)
                    3 -> p.shelved(item)
                    else -> p.placed((step * 7) % 8, item)
                }
            assertEquals(p.all().distinct(), p.all())
        }
    }

    @Test
    fun legacyMigrationFillsTheFirstSlotCountPositions() {
        val slots = listOf(a, b, c, d)
        val p = SummonPositions.fromLegacy(slots, 3)
        assertEquals(listOf(a, b, c), p.positions.take(3))
        assertTrue(p.positions.drop(3).all { it == null })
        assertEquals(listOf(d), p.shelf)
    }

    @Test
    fun legacyMigrationWithAFullCountAndMoreThanEightSlots() {
        val slots = (0 until 11).map { slot("s$it") }
        val p = SummonPositions.fromLegacy(slots, 8)
        assertEquals(slots.take(8), p.positions)
        assertEquals(slots.drop(8), p.shelf)
    }

    @Test
    fun legacyMigrationCoercesTheCountAndDropsDuplicates() {
        val slots = listOf(a, a, b, c, d)
        assertEquals(listOf(a, b, c), SummonPositions.fromLegacy(slots, 0).positions.filterNotNull())
        assertEquals(listOf(a, b, c, d), SummonPositions.fromLegacy(slots, 99).positions.filterNotNull())
        assertTrue(SummonPositions.fromLegacy(emptyList(), 8).all().isEmpty())
    }

    @Test
    fun theLegacyRoundTripKeepsTheOrder() {
        val slots = (0 until 10).map { slot("s$it") }
        assertEquals(slots, SummonPositions.fromLegacy(slots, 8).toLegacySlots())
        assertEquals(slots, SummonPositions.fromLegacy(slots, 4).toLegacySlots())
    }

    @Test
    fun settingsReadLegacySlotsUntilPositionsAreSet() {
        val settings = SummonSettings(slotCount = 4, slots = listOf(a, b, c, d, slot("e")))
        assertNull(settings.positions)
        assertEquals(listOf(a, b, c, d), settings.ringPositions.positions.filterNotNull())
        assertEquals(listOf(slot("e")), settings.ringPositions.shelf)
    }

    @Test
    fun withPositionsKeepsTheLegacyFieldsConsistent() {
        val p = ring(a, null, b).cleared(0).shelved(c)
        val settings = SummonSettings(slotCount = 5).withPositions(p)
        assertEquals(p, settings.positions)
        assertEquals(p, settings.ringPositions)
        assertEquals(p.toLegacySlots(), settings.slots)
        assertEquals(8, settings.slotCount)
    }
}
