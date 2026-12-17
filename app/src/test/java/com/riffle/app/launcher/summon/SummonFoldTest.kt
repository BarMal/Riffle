package com.riffle.app.launcher.summon

import com.riffle.core.domain.launcher.cards.AdaptiveStageHingeBounds
import com.riffle.core.domain.launcher.cards.AdaptiveStagePosture
import com.riffle.core.domain.launcher.cards.AdaptiveStageWindowLayout
import com.riffle.core.domain.launcher.summon.RingPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class SummonFoldTest {
    private val phone = AdaptiveStageWindowLayout(widthDp = 411, heightDp = 914, posture = AdaptiveStagePosture.COMPACT)

    @Test
    fun aPhoneHasNoSplit() {
        assertEquals(SummonFold.None, summonFold(phone))
        assertEquals(SummonFold.None, summonFold(null))
    }

    @Test
    fun anUnfoldedScreenSplitsSideBySideAtItsMiddle() {
        val flat = AdaptiveStageWindowLayout(widthDp = 840, heightDp = 700, posture = AdaptiveStagePosture.UNFOLDED)
        assertEquals(SummonFold.SideBySide(splitDp = 420), summonFold(flat))
    }

    @Test
    fun aVerticalHingeSplitsSideBySideAtTheHinge() {
        val book =
            AdaptiveStageWindowLayout(
                widthDp = 840,
                heightDp = 700,
                separatingHinges = listOf(AdaptiveStageHingeBounds(410, 0, 430, 700)),
                posture = AdaptiveStagePosture.PARTIALLY_FOLDED,
            )
        assertEquals(SummonFold.SideBySide(splitDp = 420), summonFold(book))
    }

    @Test
    fun aHalfFoldedScreenWithAHorizontalHingeIsNotSplit() {
        val tabletop =
            AdaptiveStageWindowLayout(
                widthDp = 411,
                heightDp = 700,
                separatingHinges = listOf(AdaptiveStageHingeBounds(0, 340, 411, 360)),
                posture = AdaptiveStagePosture.TABLETOP,
            )
        assertEquals(SummonFold.None, summonFold(tabletop))
        assertEquals(SummonFold.SideBySide(splitDp = 420), summonFold(tabletop.copy(widthDp = 840)))
    }

    @Test
    fun aLandscapeSlabSplitsSideBySideAtItsMiddle() {
        val landscape =
            AdaptiveStageWindowLayout(widthDp = 914, heightDp = 411, posture = AdaptiveStagePosture.COMPACT)
        assertEquals(SummonFold.SideBySide(splitDp = 457), summonFold(landscape))
    }

    @Test
    fun theReadoutTakesTheHalfAwayFromTheRing() {
        val side = SummonFold.SideBySide(splitDp = 420)
        assertEquals(
            SummonReadoutPlacement.RIGHT_HALF,
            summonReadoutPlacement(RingPoint(300f, 1500f), height = 2000f, fold = side, density = 2f),
        )
        assertEquals(
            SummonReadoutPlacement.LEFT_HALF,
            summonReadoutPlacement(RingPoint(1200f, 1500f), height = 2000f, fold = side, density = 2f),
        )
        assertEquals(
            SummonReadoutPlacement.TOP,
            summonReadoutPlacement(RingPoint(500f, 1500f), height = 2000f, fold = SummonFold.None, density = 2f),
        )
    }
}
