package com.riffle.app.launcher

import com.riffle.core.domain.launcher.home.DockOverflowMode
import com.riffle.core.domain.launcher.home.MIN_DOCK_ITEM_SPACING_DP
import com.riffle.core.domain.launcher.home.dockOverflowMode
import kotlin.math.min

internal data class DockSlotRenderMetrics(
    val iconSizeDp: Int,
    val itemSpacingDp: Int,
    val overflowMode: DockOverflowMode,
)

/**
 * The pinned run's metrics: the icon is always the configured size, whatever room the run has.
 *
 * When the slots do not fit, the gap between them gives first (down to [DOCK_COMPACTED_SPACING_FLOOR_DP], while
 * the icons still fit at that gap); beyond that the run keeps its size and scrolls, fading at its edges. Icons
 * are never shrunk to fit: a pinned icon is the size of a Home icon, and a dynamic entry beside it never makes
 * it smaller.
 */
internal fun dockSlotRenderMetrics(
    slotCount: Int,
    iconSizeDp: Int,
    itemSpacingDp: Int,
    availableContentMainAxisDp: Int,
): DockSlotRenderMetrics {
    val overflowMode =
        dockOverflowMode(
            slotCount = slotCount,
            iconSizeDp = iconSizeDp,
            itemSpacingDp = itemSpacingDp,
            availableMainAxisDp = availableContentMainAxisDp,
        )
    return when (overflowMode) {
        DockOverflowMode.FitByCompaction ->
            DockSlotRenderMetrics(
                iconSizeDp = iconSizeDp,
                itemSpacingDp =
                    compactedDockSlotSpacingDp(
                        slotCount = slotCount,
                        iconSizeDp = iconSizeDp,
                        itemSpacingDp = itemSpacingDp,
                        availableContentMainAxisDp = availableContentMainAxisDp,
                    ),
                overflowMode = overflowMode,
            )

        DockOverflowMode.Fits ->
            DockSlotRenderMetrics(
                iconSizeDp = iconSizeDp,
                itemSpacingDp = itemSpacingDp,
                overflowMode = overflowMode,
            )
    }
}

/**
 * Whether the pinned run is longer than its viewport at these metrics, so it scrolls (and fades at the edge that has
 * more). The rule the strip's overflow affordance follows.
 */
internal fun dockPinnedRunScrolls(
    slotCount: Int,
    metrics: DockSlotRenderMetrics,
    viewportMainAxisDp: Int,
): Boolean = dockSlotContentMainAxisDp(slotCount, metrics) > viewportMainAxisDp

private fun compactedDockSlotSpacingDp(
    slotCount: Int,
    iconSizeDp: Int,
    itemSpacingDp: Int,
    availableContentMainAxisDp: Int,
): Int {
    if (slotCount <= 1) {
        return 0
    }

    val availableSpacingDp = availableContentMainAxisDp - (slotCount * iconSizeDp)
    // Icons never touch: the gap stops at a small floor (or the user's own smaller setting) and the run
    // scrolls instead.
    val floorDp = min(itemSpacingDp, DOCK_COMPACTED_SPACING_FLOOR_DP).coerceAtLeast(MIN_DOCK_ITEM_SPACING_DP)
    return min(itemSpacingDp, availableSpacingDp / (slotCount - 1)).coerceAtLeast(floorDp)
}

/** The smallest gap compaction leaves between pinned icons before the run scrolls. */
internal const val DOCK_COMPACTED_SPACING_FLOOR_DP = 8

internal fun dockSlotContentMainAxisDp(
    slotCount: Int,
    metrics: DockSlotRenderMetrics,
): Int {
    if (slotCount <= 0) {
        return 0
    }
    return (slotCount * metrics.iconSizeDp) + ((slotCount - 1) * metrics.itemSpacingDp)
}

/**
 * Whether [count] tiles (and the divider, when there is one) are longer than the section. Tiles that fit are not a
 * scroller: rounded to whole pixels they can come out a pixel or two longer than the section's dp, which would
 * otherwise be enough to make a section that fits drag and bounce.
 */
internal fun dockDynamicOverflows(
    count: Int,
    tileDp: Int,
    spacingDp: Int,
    divider: Boolean,
    mainAxisDp: Int,
): Boolean {
    val gapDp = spacingDp.coerceAtLeast(0)
    val dividerDp = if (divider) DOCK_SECTION_DIVIDER_MAIN_AXIS_DP + gapDp else 0
    return count * tileDp + (count - 1).coerceAtLeast(0) * gapDp + dividerDp > mainAxisDp
}
