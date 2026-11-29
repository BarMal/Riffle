package com.riffle.core.domain.launcher.summon

import org.junit.Assert.assertEquals
import org.junit.Test

class SummonTabletopTest {
    private fun config(foldBottom: Float?) =
        SummonGestureConfig(
            timings = SummonTimings(),
            bounds = RingBounds(left = 40f, top = 1040f, right = 1040f, bottom = 1960f),
            radius = 300f,
            clearance = 90f,
            deadZone = 70f,
            pushThrough = 120f,
            touchSlop = 8f,
            foldBottom = foldBottom,
        )

    @Test
    fun aPressAboveTheFoldMovesStraightDownToTheMiddleOfTheLowerHalf() {
        assertEquals(RingPoint(0f, 1200f), config(foldBottom = 1000f).pressShift(RingPoint(300f, 300f)))
    }

    @Test
    fun aPressBelowTheFoldStaysWhereItIs() {
        assertEquals(RingPoint(0f, 0f), config(foldBottom = 1000f).pressShift(RingPoint(300f, 1400f)))
    }

    @Test
    fun withoutAFoldNothingMoves() {
        assertEquals(RingPoint(0f, 0f), config(foldBottom = null).pressShift(RingPoint(300f, 300f)))
    }
}
