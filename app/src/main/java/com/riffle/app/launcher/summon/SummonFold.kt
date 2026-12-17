package com.riffle.app.launcher.summon

import com.riffle.core.domain.launcher.cards.AdaptiveStagePosture
import com.riffle.core.domain.launcher.cards.AdaptiveStageWindowLayout

private const val WIDE_SCREEN_DP = 600

/** How a large or folding screen splits Summon between the ring and its readout. */
internal sealed interface SummonFold {
    /** One screen: the readout at the top, or the bottom when the ring is high. */
    data object None : SummonFold

    /** Flat and wide, or folded like a book: the readout takes the half away from the ring. */
    data class SideBySide(val splitDp: Int) : SummonFold
}

/** The screen Summon draws on: its height in pixels, how it folds, and its density (to turn the fold's dp into px). */
internal data class SummonScreen(
    val heightPx: Float,
    val fold: SummonFold,
    val density: Float,
)

internal fun summonFold(window: AdaptiveStageWindowLayout?): SummonFold {
    if (window == null) return SummonFold.None
    val vertical = window.separatingHinges.firstOrNull { it.isVertical }
    val wide = window.widthDp >= WIDE_SCREEN_DP && window.widthDp > window.heightDp
    return when {
        vertical != null -> SummonFold.SideBySide((vertical.leftDp + vertical.rightDp) / 2)
        wide || window.posture == AdaptiveStagePosture.UNFOLDED && window.widthDp >= WIDE_SCREEN_DP ->
            SummonFold.SideBySide(window.widthDp / 2)
        else -> SummonFold.None
    }
}
