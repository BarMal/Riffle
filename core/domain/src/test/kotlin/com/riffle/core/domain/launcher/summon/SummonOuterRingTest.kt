package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SummonOuterRingTest {
    private fun chips(
        role: SummonReachRole,
        children: Int,
    ) = SummonOuterRing.chipsFor(SummonReachItem(role, children))

    @Test
    fun `anything that holds more has go in straight on`() {
        val both = mapOf(-1 to SummonOuterChip.Edit, 0 to SummonOuterChip.GoIn)
        assertEquals(both, chips(SummonReachRole.APP, 1))
        assertEquals(both, chips(SummonReachRole.APP, 6))
        assertEquals(both, chips(SummonReachRole.CATEGORY, 5))
        assertEquals(mapOf(0 to SummonOuterChip.GoIn), chips(SummonReachRole.MORE, 7))
        assertEquals(mapOf(0 to SummonOuterChip.GoIn), chips(SummonReachRole.ACTION, 2))
    }

    @Test
    fun `an app and a category can be edited and an action cannot`() {
        assertEquals(mapOf(-1 to SummonOuterChip.Edit), chips(SummonReachRole.APP, 0))
        assertEquals(mapOf(-1 to SummonOuterChip.Edit), chips(SummonReachRole.CATEGORY, 0))
        assertTrue(chips(SummonReachRole.ACTION, 0).isEmpty())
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
    fun `any forward offset counts as going in and a leaf has nothing there`() {
        val map = chips(SummonReachRole.APP, 3)
        assertEquals(0, SummonOuterRing.chipAt(map, 0))
        assertEquals(0, SummonOuterRing.chipAt(map, 2))
        assertEquals(-1, SummonOuterRing.chipAt(map, -1))
        assertNull(SummonOuterRing.chipAt(map, -2))
        assertNull(SummonOuterRing.chipAt(chips(SummonReachRole.APP, 0), 0))
    }

    @Test
    fun `the distances scale with the radius and leave is nearer than enter`() {
        assertEquals(393f, SummonOuterRing.enterDistance(300f), 0.01f)
        assertEquals(369f, SummonOuterRing.leaveDistance(300f), 0.01f)
        assertTrue(SummonOuterRing.leaveDistance(96f) < SummonOuterRing.enterDistance(96f))
    }
}
