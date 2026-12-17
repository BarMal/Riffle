package com.riffle.app.launcher.summon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SummonReachHeaderTest {
    @Test
    fun theHeaderRestsAtTheTopWhileTheRingIsClosed() {
        assertEquals(SummonHeaderSpot.REST, summonHeaderSpot(null))
        assertEquals(SummonHeaderSpot.REST, summonHeaderSpot(SummonReadoutPlacement.TOP))
    }

    @Test
    fun aHighRingSendsItToTheBottom() {
        assertEquals(1f, summonHeaderSpot(SummonReadoutPlacement.BOTTOM).vertical, 0f)
    }

    @Test
    fun aSplitScreenKeepsItInTheHalfTheRingIsNotIn() {
        val left = summonHeaderSpot(SummonReadoutPlacement.LEFT_HALF)
        val right = summonHeaderSpot(SummonReadoutPlacement.RIGHT_HALF)
        assertEquals(0.5f, left.width, 0f)
        assertEquals(-1f, left.horizontal, 0f)
        assertEquals(1f, right.horizontal, 0f)
        assertNotEquals(left, right)
    }

    @Test
    fun backAndMoreHaveTheirOwnGlyphs() {
        val back = SummonEntry.Folder("back", "Back", emptyList())
        val tools = SummonEntry.Folder("tools", "Tools", emptyList())
        assertEquals(true, summonReachGlyph(back) != null)
        assertEquals(true, summonReachGlyph(SummonEntry.Folder("more", "More", emptyList())) != null)
        assertEquals(null, summonReachGlyph(tools))
    }
}
