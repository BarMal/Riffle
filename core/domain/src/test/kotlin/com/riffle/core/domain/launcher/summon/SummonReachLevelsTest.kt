package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SummonReachLevelsTest {
    private val app = SummonReachItem(SummonReachRole.APP, 0)

    private fun treeWith(
        count: Int,
        ordered: Boolean,
    ): SummonReachTree =
        SummonReachTree(
            top =
                List(8) {
                    if (it == 1) SummonReachItem(SummonReachRole.CATEGORY, count, ordered) else null
                },
            children = { List(count) { app } },
        )

    private fun steps(slots: List<SummonReachSlot>): List<Int?> =
        slots.map {
            when (it) {
                is SummonReachSlot.Item -> it.step
                else -> null
            }
        }

    @Test
    fun `the top level maps item i to position i and leaves null positions empty`() {
        val tree = SummonReachTree(List(8) { if (it % 2 == 0) app else null }) { emptyList() }
        val slots = SummonReachLevels(tree).slots(emptyList(), emptyList())
        assertEquals(listOf(0, null, 2, null, 4, null, 6, null), steps(slots))
        assertEquals(SummonReachSlot.Empty, slots[1])
    }

    @Test
    fun `the top level needs exactly eight positions`() {
        assertFailsWith<IllegalArgumentException> { SummonReachTree(List(7) { app }) { emptyList() } }
    }

    @Test
    fun `the position opposite the entry stays empty`() {
        for (ordered in listOf(false, true)) {
            val levels = SummonReachLevels(treeWith(7, ordered))
            for (entry in 0 until 8) {
                assertEquals(SummonReachSlot.Empty, levels.slots(listOf(1), listOf(entry))[(entry + 4) % 8])
            }
        }
    }

    @Test
    fun `only a level that is not ordered is a fan`() {
        assertEquals(true, SummonReachLevels(treeWith(3, ordered = false)).fans(listOf(1)))
        assertEquals(false, SummonReachLevels(treeWith(3, ordered = true)).fans(listOf(1)))
        assertEquals(false, SummonReachLevels(treeWith(3, ordered = false)).fans(emptyList()))
    }

    @Test
    fun `a fan puts the first item straight on then alternates either side`() {
        val levels = SummonReachLevels(treeWith(5, ordered = false))
        val slots = levels.slots(listOf(1), listOf(0))
        // Items 0..4 at 0, 1, 7, 2, 6.
        assertEquals(listOf(0, 1, 3, null, null, null, 4, 2), steps(slots))
        val turned = levels.slots(listOf(1), listOf(6))
        // Entry 6: items at 6, 7, 5, 0, 4.
        assertEquals(listOf(3, null, null, null, 4, 2, 0, 1), steps(turned))
    }

    @Test
    fun `an ordered level runs clockwise starting just past the opposite position`() {
        val levels = SummonReachLevels(treeWith(3, ordered = true))
        val slots = levels.slots(listOf(1), listOf(2))
        // Entry 2: items at 7, 0, 1.
        assertEquals(listOf(1, 2, null, null, null, null, null, 0), steps(slots))
        val top = levels.slots(listOf(1), listOf(0))
        // Entry 0: items at 5, 6, 7.
        assertEquals(listOf(null, null, null, null, null, 0, 1, 2), steps(top))
    }

    @Test
    fun `seven items show without a more item`() {
        val slots = SummonReachLevels(treeWith(7, ordered = false)).slots(listOf(1), listOf(0))
        assertEquals(7, slots.filterIsInstance<SummonReachSlot.Item>().size)
        assertEquals(0, steps(slots).count { it == SummonReachLevels.MORE_STEP })
    }

    @Test
    fun `eight items show six and a more item holding two`() {
        val slots = SummonReachLevels(treeWith(8, ordered = false)).slots(listOf(1), listOf(0))
        val more = slots.filterIsInstance<SummonReachSlot.Item>().single { it.step == SummonReachLevels.MORE_STEP }
        assertEquals(SummonReachRole.MORE, more.item.role)
        assertEquals(2, more.item.childCount)
        // The seventh shown fan item goes at offset -3 from the entry: position 5.
        assertEquals(more, slots[5])
    }

    @Test
    fun `thirteen items show six and a more item that shows the other seven`() {
        val levels = SummonReachLevels(treeWith(13, ordered = true))
        val top = levels.slots(listOf(1), listOf(3))
        val more = top.filterIsInstance<SummonReachSlot.Item>().single { it.step == SummonReachLevels.MORE_STEP }
        assertEquals(7, more.item.childCount)
        assertEquals(true, more.item.ordered)
        // Ordered from entry 3: the seventh shown item is at (3 + 5 + 6) % 8 = 6.
        assertEquals(more, top[6])
        val inside = levels.slots(listOf(1, SummonReachLevels.MORE_STEP), listOf(3, 6))
        val insideSteps = inside.filterIsInstance<SummonReachSlot.Item>().map { it.step }.sorted()
        assertEquals(listOf(6, 7, 8, 9, 10, 11, 12), insideSteps)
    }

    @Test
    fun `twenty items nest more inside more`() {
        val levels = SummonReachLevels(treeWith(20, ordered = false))
        val first = levels.slots(listOf(1), listOf(0)).filterIsInstance<SummonReachSlot.Item>()
        assertEquals(14, first.single { it.step == SummonReachLevels.MORE_STEP }.item.childCount)
        val more = SummonReachLevels.MORE_STEP
        val second = levels.slots(listOf(1, more), listOf(0, 0)).filterIsInstance<SummonReachSlot.Item>()
        assertEquals(listOf(6, 7, 8, 9, 10, 11), second.map { it.step }.filter { it != more }.sorted())
        assertEquals(8, second.single { it.step == more }.item.childCount)
        val third = levels.slots(listOf(1, more, more), listOf(0, 0, 0)).filterIsInstance<SummonReachSlot.Item>()
        assertEquals(listOf(12, 13, 14, 15, 16, 17), third.map { it.step }.filter { it != more }.sorted())
        assertEquals(2, third.single { it.step == more }.item.childCount)
        val lastPath = listOf(1, more, more, more)
        val last = levels.slots(lastPath, listOf(0, 0, 0, 0)).filterIsInstance<SummonReachSlot.Item>()
        assertEquals(listOf(18, 19), last.map { it.step }.sorted())
    }

    @Test
    fun `item at a path finds items and the more item`() {
        val levels = SummonReachLevels(treeWith(13, ordered = false))
        assertEquals(SummonReachRole.CATEGORY, levels.itemAt(listOf(1))?.role)
        assertEquals(app, levels.itemAt(listOf(1, 4)))
        assertEquals(7, levels.itemAt(listOf(1, SummonReachLevels.MORE_STEP))?.childCount)
        assertEquals(app, levels.itemAt(listOf(1, SummonReachLevels.MORE_STEP, 9)))
        assertNull(levels.itemAt(listOf(0)))
        assertNull(levels.itemAt(emptyList()))
    }
}
