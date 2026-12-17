package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

class SummonReachCardTest {
    private val compose = SummonRingNode.Action("Compose")
    private val maps = SummonRingNode.App(testIdentity("maps"), "Maps", listOf(compose))
    private val plain = SummonRingNode.App(testIdentity("clock"), "Clock")
    private val tools =
        SummonRingNode.Category("Tools", List(3) { SummonRingNode.App(testIdentity("t$it"), "Tool $it") })
    private val plan = SummonReachPlan(listOf(maps, plain, tools, null, null, null, null, null))
    private val centre = RingPoint(500f, 1000f)
    private val layout =
        SummonRingGeometry.layout(
            centre,
            SummonRingGeometry.baseAngles(8),
            RingBounds(0f, 0f, 1000f, 2000f),
            300f,
            90f,
        )

    private fun open(
        path: List<Int> = emptyList(),
        entries: List<Int> = emptyList(),
        aim: Int? = null,
        outer: Boolean = false,
        chip: Int? = null,
    ) = SummonReachPhase.Open(centre, path, entries, layout, centre, aim, outer, chip)

    @Test
    fun nothingShowsAtTheTopWithNothingAimed() {
        assertEquals(SummonReachCard.Hidden, SummonReachCards.of(open(), plan))
    }

    @Test
    fun anAimedAppShowsAtOnceWithItsHint() {
        val card = assertIs<SummonReachCard.Aimed>(SummonReachCards.of(open(aim = 0), plan))
        assertSame(maps, card.node)
        assertEquals(listOf(0), card.path)
        assertEquals(SummonReachHint.OPEN_OR_ACTIONS, card.hint)
        val clock = assertIs<SummonReachCard.Aimed>(SummonReachCards.of(open(aim = 1), plan))
        assertEquals(SummonReachHint.RELEASE_TO_OPEN, clock.hint)
        val category = assertIs<SummonReachCard.Aimed>(SummonReachCards.of(open(aim = 2), plan))
        assertEquals(SummonReachHint.PUSH_TO_OPEN, category.hint)
    }

    @Test
    fun insideALevelWithNothingAimedTheCardNamesTheLevel() {
        val card = assertIs<SummonReachCard.Level>(SummonReachCards.of(open(listOf(2), listOf(2)), plan))
        assertSame(tools, card.owner)
    }

    @Test
    fun backIsNamedWhenAimed() {
        assertEquals(SummonReachCard.OnBack, SummonReachCards.of(open(listOf(2), listOf(2), aim = 6), plan))
    }

    @Test
    fun itemsInsideALevelAreAimedByTheirPath() {
        val card = assertIs<SummonReachCard.Aimed>(SummonReachCards.of(open(listOf(2), listOf(2), aim = 7), plan))
        assertEquals(listOf(2, 0), card.path)
        assertEquals("Tool 0", card.node.label)
    }

    @Test
    fun theChipUnderTheFingerIsWhatTheCardShows() {
        val edit = assertIs<SummonReachCard.OnChip>(SummonReachCards.of(open(aim = 0, outer = true, chip = -1), plan))
        assertEquals(SummonOuterChip.Edit, edit.chip)
        assertEquals(SummonReachHint.RELEASE_TO_EDIT, edit.hint)
        val child = assertIs<SummonReachCard.OnChip>(SummonReachCards.of(open(aim = 0, outer = true, chip = 1), plan))
        assertSame(compose, child.child)
        assertEquals(SummonReachHint.RELEASE_TO_RUN, child.hint)
    }

    @Test
    fun outerRingWithNoChipUnderTheFingerStillShowsTheItem() {
        assertIs<SummonReachCard.Aimed>(SummonReachCards.of(open(aim = 0, outer = true), plan))
    }
}
