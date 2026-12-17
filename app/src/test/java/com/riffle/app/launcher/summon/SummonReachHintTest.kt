package com.riffle.app.launcher.summon

import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonReachCard
import com.riffle.core.domain.launcher.summon.SummonRingNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonReachHintTest {
    private val level = SummonReachCard.Level(SummonRingNode.Action("Tools"))

    @Test
    fun theAimHintShowsOnlyWhileThereIsNoCard() {
        assertEquals(ReachFloatingHint.AIM, summonReachHint(SummonReachCard.Hidden, dropping = false, showHints = true))
        assertNull(summonReachHint(level, dropping = false, showHints = true))
    }

    @Test
    fun carryingAnAppShowsTheDropHintWhateverTheCard() {
        assertEquals(ReachFloatingHint.DROP, summonReachHint(level, dropping = true, showHints = true))
    }

    @Test
    fun noHintsMeansNoHint() {
        assertNull(summonReachHint(SummonReachCard.Hidden, dropping = true, showHints = false))
    }

    @Test
    fun theHintSitsAboveTheRingWhenThereIsRoomElseBelow() {
        val high = summonReachHintTop(RingPoint(500f, 900f), radius = 100f, slotPx = 50f, heightPx = 60f)
        assertEquals(690f, high, 0f)
        val low = summonReachHintTop(RingPoint(500f, 200f), radius = 100f, slotPx = 50f, heightPx = 60f)
        assertTrue(low > 200f)
    }
}
