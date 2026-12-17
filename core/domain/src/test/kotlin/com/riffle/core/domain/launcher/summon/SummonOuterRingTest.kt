package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SummonOuterRingTest {
    private fun item(
        role: SummonReachRole,
        children: Int = 0,
    ) = SummonReachItem(role, children)

    private val leaf = item(SummonReachRole.ACTION)

    private fun chips(
        role: SummonReachRole,
        children: Int,
    ) = SummonOuterRing.chipsFor(item(role, children), List(children) { leaf })

    @Test
    fun `an app has edit one step anticlockwise and nothing else when it has no actions`() {
        assertEquals(mapOf(-1 to SummonOuterChip.Edit), chips(SummonReachRole.APP, 0))
    }

    @Test
    fun `an app puts its first three actions on the other places`() {
        assertEquals(
            mapOf(
                -1 to SummonOuterChip.Edit,
                1 to SummonOuterChip.Child(0),
                2 to SummonOuterChip.Child(1),
                -2 to SummonOuterChip.Child(2),
            ),
            chips(SummonReachRole.APP, 3),
        )
    }

    @Test
    fun `an app with more than three actions has all straight on`() {
        val map = chips(SummonReachRole.APP, 4)
        assertEquals(SummonOuterChip.All, map[0])
        assertEquals(5, map.size)
    }

    @Test
    fun `an app with two actions has only two child chips`() {
        val map = chips(SummonReachRole.APP, 2)
        assertEquals(setOf(-1, 1, 2), map.keys)
    }

    @Test
    fun `a category has edit and go in`() {
        assertEquals(
            mapOf(-1 to SummonOuterChip.Edit, 0 to SummonOuterChip.GoIn),
            chips(SummonReachRole.CATEGORY, 5),
        )
    }

    @Test
    fun `more only goes in and an action has no edit`() {
        assertEquals(mapOf(0 to SummonOuterChip.GoIn), chips(SummonReachRole.MORE, 7))
        assertTrue(chips(SummonReachRole.ACTION, 0).isEmpty())
        assertEquals(setOf(1, 2), chips(SummonReachRole.ACTION, 2).keys)
    }

    @Test
    fun `offsets are twenty degree steps clamped to two`() {
        assertEquals(0, SummonOuterRing.offsetOf(0f))
        assertEquals(0, SummonOuterRing.offsetOf(9f))
        assertEquals(1, SummonOuterRing.offsetOf(11f))
        assertEquals(-1, SummonOuterRing.offsetOf(-20f))
        assertEquals(2, SummonOuterRing.offsetOf(40f))
        assertEquals(2, SummonOuterRing.offsetOf(120f))
        assertEquals(-2, SummonOuterRing.offsetOf(-170f))
    }

    @Test
    fun `a category counts any forward offset as going in and an app does not`() {
        val category = item(SummonReachRole.CATEGORY, 5)
        val map = SummonOuterRing.chipsFor(category, emptyList())
        assertEquals(0, SummonOuterRing.chipAt(category, map, 0))
        assertEquals(0, SummonOuterRing.chipAt(category, map, 2))
        assertEquals(-1, SummonOuterRing.chipAt(category, map, -1))
        assertNull(SummonOuterRing.chipAt(category, map, -2))
        val app = item(SummonReachRole.APP, 0)
        assertNull(SummonOuterRing.chipAt(app, SummonOuterRing.chipsFor(app, emptyList()), 0))
    }

    @Test
    fun `the distances scale with the radius and leave is nearer than enter`() {
        assertEquals(393f, SummonOuterRing.enterDistance(300f), 0.01f)
        assertEquals(369f, SummonOuterRing.leaveDistance(300f), 0.01f)
        assertEquals(532f, SummonOuterRing.childDistance(400f, 300f), 0.01f)
        assertTrue(SummonOuterRing.leaveDistance(96f) < SummonOuterRing.enterDistance(96f))
    }
}
