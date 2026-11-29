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

    /** Folded halfway, lying down: the fold is an edge, the ring stays below it and the readout stands above it. */
    data class Tabletop(
        val foldTopDp: Int,
        val foldBottomDp: Int,
    ) : SummonFold
}

/** The screen Summon draws on: its height in pixels, how it folds, and its density (to turn the fold's dp into px). */
internal data class SummonScreen(
    val heightPx: Float,
    val fold: SummonFold,
    val density: Float,
) {
    /** The fold's top as a fraction of the height when lying folded halfway; null otherwise. */
    val foldTopFraction: Float?
        get() = (fold as? SummonFold.Tabletop)?.let { (it.foldTopDp * density / heightPx).coerceIn(0f, 1f) }

    /** Where the fold's lower edge is in pixels when lying folded halfway: the ring's top edge then. */
    val foldBottomPx: Float?
        get() = (fold as? SummonFold.Tabletop)?.let { it.foldBottomDp * density }
}

internal fun summonFold(window: AdaptiveStageWindowLayout?): SummonFold {
    if (window == null) return SummonFold.None
    val horizontal = window.separatingHinges.firstOrNull { !it.isVertical }
    val vertical = window.separatingHinges.firstOrNull { it.isVertical }
    val wide = window.widthDp >= WIDE_SCREEN_DP && window.widthDp > window.heightDp
    return when {
        window.posture == AdaptiveStagePosture.TABLETOP && horizontal != null ->
            SummonFold.Tabletop(horizontal.topDp, horizontal.bottomDp)
        vertical != null -> SummonFold.SideBySide((vertical.leftDp + vertical.rightDp) / 2)
        wide || window.posture == AdaptiveStagePosture.UNFOLDED && window.widthDp >= WIDE_SCREEN_DP ->
            SummonFold.SideBySide(window.widthDp / 2)
        else -> SummonFold.None
    }
}
