@file:Suppress("LongParameterList", "TooManyFunctions")

package com.riffle.app.launcher

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.riffle.app.R
import com.riffle.app.launcher.widgets.EmptyHomeWidgetViewFactory
import com.riffle.app.launcher.widgets.HomeWidgetViewFactory
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppShortcut
import com.riffle.core.domain.launcher.apps.AppShortcutsByApp
import com.riffle.core.domain.launcher.gestures.HoldMenuRule
import com.riffle.core.domain.launcher.home.AppShortcutItem
import com.riffle.core.domain.launcher.home.DockAlignment
import com.riffle.core.domain.launcher.home.DockBackgroundSizing
import com.riffle.core.domain.launcher.home.DockExpandAffordance
import com.riffle.core.domain.launcher.home.DockItemMoveDirection
import com.riffle.core.domain.launcher.home.DockModel
import com.riffle.core.domain.launcher.home.DockPosition
import com.riffle.core.domain.launcher.home.FolderItem
import com.riffle.core.domain.launcher.home.GridCell
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.LauncherItem
import com.riffle.core.domain.launcher.home.LauncherItemId
import com.riffle.core.domain.launcher.home.LauncherPage
import com.riffle.core.domain.launcher.home.LauncherPageId
import com.riffle.core.domain.launcher.home.LauncherPageType
import com.riffle.core.domain.launcher.home.isHorizontalEdge
import com.riffle.core.domain.launcher.notifications.AppNotificationGroup
import com.riffle.core.domain.launcher.summon.SummonSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
internal fun Dock(
    dock: DockModel,
    isEditing: Boolean,
    notificationGroupsByApp: List<AppNotificationGroup>,
    appShortcutsByApp: AppShortcutsByApp,
    appIconLoader: AppIconLoader,
    widgetViewFactory: HomeWidgetViewFactory = EmptyHomeWidgetViewFactory,
    position: DockPosition = DockPosition.BOTTOM,
    interactions: DockInteractions,
    widgetPickerDockPreview: WidgetPickerDockPlacementPreview? = null,
    dynamicEntries: List<DockDynamicEntry> = emptyList(),
    onDynamicEntryDelegated: (String) -> Unit = {},
    /** The contextual mode (the Stream is showing): one scrolling row of the same icons plus the page tiles. */
    contextual: Boolean = false,
    /** The Stream is on its way out: the body retracts to the Home mode's length as the cards go back in. */
    retracting: Boolean = false,
) {
    val presentation = DockPresentation(notificationGroupsByApp, appShortcutsByApp, widgetViewFactory, interactions)

    BoxWithConstraints(
        modifier = Modifier.dockShelfGestureInput(interactions),
        contentAlignment = dock.alignment.toBoxAlignment(),
    ) {
        val surfaceMetrics =
            dockSurfaceMetrics(
                dock = dock,
                isEditing = isEditing,
                // The dock's run is the width of this Box on a top or bottom edge, its height on a side.
                availableMainAxisDp =
                    if (position.isHorizontalEdge) maxWidth.value.toInt() else maxHeight.value.toInt(),
                previewSlotCount = if (widgetPickerDockPreview != null) 1 else 0,
                runsHorizontally = position.isHorizontalEdge,
                dynamicEntryCount = dynamicEntries.size,
                contextualTileCount = if (contextual) dynamicEntries.count(DockDynamicEntry::isContextTile) else 0,
            ) ?: return@BoxWithConstraints
        // The contextual row is drawn until the cards are back in, but the body is already heading for the Home mode's
        // length: "closing is the opening reversed".
        val homeLengthDp =
            if (surfaceMetrics.contextualRun != null) {
                val live = dynamicEntries.filterNot(DockDynamicEntry::isContextTile)
                dockSurfaceMetrics(
                    dock = dock,
                    isEditing = isEditing,
                    availableMainAxisDp =
                        if (position.isHorizontalEdge) maxWidth.value.toInt() else maxHeight.value.toInt(),
                    previewSlotCount = if (widgetPickerDockPreview != null) 1 else 0,
                    runsHorizontally = position.isHorizontalEdge,
                    dynamicEntryCount = live.size,
                )?.let { home -> dockSurfaceStripMainAxisDp(home, dockSurfaceStripShowsDynamicSection(home, live)) }
            } else {
                null
            }
        DockSurfaceStrip(
            modifier =
                Modifier
                    .dockShelfPolicies(interactions)
                    .testTag(HOME_DOCK_SURFACE_TEST_TAG),
            sizeTargetMainAxisDp = homeLengthDp.takeIf { retracting },
            anchor =
                homeLengthDp?.let { home ->
                    DockBodyAnchor(
                        runDp = if (position.isHorizontalEdge) maxWidth.value else maxHeight.value,
                        homeDp = home,
                        fraction = dock.alignment.fraction(),
                    )
                },
            dock = dock,
            surfaceMetrics = surfaceMetrics,
            isEditing = isEditing,
            presentation = presentation,
            appIconLoader = appIconLoader,
            position = position,
            widgetPickerDockPreview = widgetPickerDockPreview,
            dynamicEntries = dynamicEntries,
            onDynamicEntryDelegated = onDynamicEntryDelegated,
        )
    }
}

@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun DockSlotStrip(
    dock: DockModel,
    renderedSlotCount: Int,
    contentViewportMainAxisDp: Int,
    slotMetrics: DockSlotRenderMetrics,
    isEditing: Boolean,
    presentation: DockPresentation,
    appIconLoader: AppIconLoader,
    position: DockPosition = DockPosition.BOTTOM,
    widgetPickerDockPreview: WidgetPickerDockPlacementPreview? = null,
    // The edge against the section divider is an internal seam, not the dock's real edge -- a fade
    // there reads as scrollability that isn't there and, worse, draws over the icon run rather than
    // the dock's own background (#1174). Only the true outer edge of the whole strip earns a fade.
    suppressEndFade: Boolean = false,
    // The contextual mode's one scrolling row carries the pinned icons at full size and spacing, with no scroll or mask
    // of their own: the row around them scrolls.
    inline: Boolean = false,
) {
    val scrollState = rememberScrollState()
    val dragState = remember { mutableStateOf<DockDragState?>(null) }
    val moveToHomeItemId = remember { mutableStateOf<LauncherItemId?>(null) }
    val homeLayout = presentation.interactions.homeLayout
    val slotPresentation =
        presentation.copy(
            interactions =
                presentation.interactions.copy(
                    onAction = { action ->
                        if (action is LauncherShellAction.MoveDockItemToHome && homeLayout != null) {
                            moveToHomeItemId.value = action.itemId
                        } else {
                            presentation.interactions.onAction(action)
                        }
                    },
                ),
        )
    val previewItems = dock.items.dockItemsForPreview(dragState.value)
    // A scrolling pinned run comes to rest on a whole icon, so neither end ever shows half of one (its viewport holds
    // whole icons, see dockWholeIconsViewportMainAxisDp). Not while an icon is being dragged: that scrolls it itself.
    val strideDensity = LocalDensity.current
    val stridePx =
        with(
            strideDensity,
        ) { (slotMetrics.iconSizeDp.dp.roundToPx() + slotMetrics.itemSpacingDp.dp.roundToPx()).toFloat() }
    val reducedMotion = presentation.interactions.reducedMotion
    LaunchedEffect(scrollState, stridePx, inline) {
        if (inline || stridePx <= 0f) return@LaunchedEffect
        snapshotFlow { scrollState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling && dragState.value == null) {
                val stop = (scrollState.value / stridePx).roundToInt() * stridePx
                val target = stop.roundToInt().coerceIn(0, scrollState.maxValue)
                if (abs(target - scrollState.value) > SNAP_TOLERANCE_PX) {
                    if (reducedMotion) scrollState.scrollTo(target) else scrollState.animateScrollTo(target)
                }
            }
        }
    }
    val overflowAffordance =
        DockOverflowAffordance(
            scrollOffsetPx = scrollState.value,
            maxScrollOffsetPx = scrollState.maxValue,
        )
    val runsHorizontally = position.isHorizontalEdge
    val contentMainAxisDp = dockSlotContentMainAxisDp(renderedSlotCount, slotMetrics).dp

    // A scrolling run's viewport holds its whole icons to the pixel: the icons and the gaps are laid out at rounded
    // pixel sizes, which a viewport given in dp would miss by a few pixels and clip the last icon with.
    // Only a run longer than its viewport scrolls. One that fits is laid out as it is: its icons and gaps, each rounded
    // to whole pixels, can come out a pixel or two longer than the viewport's dp, which would otherwise be enough to
    // make a run that fits drag and bounce.
    val scrolls = !inline && dockPinnedRunScrolls(renderedSlotCount, slotMetrics, contentViewportMainAxisDp)
    val viewportDp =
        if (inline) {
            contentMainAxisDp
        } else if (scrolls) {
            with(strideDensity) {
                val spacingPx = slotMetrics.itemSpacingDp.dp.roundToPx()
                val strideDp = (slotMetrics.iconSizeDp + slotMetrics.itemSpacingDp).coerceAtLeast(1)
                val whole = ((contentViewportMainAxisDp + slotMetrics.itemSpacingDp) / strideDp).coerceAtLeast(1)
                val px = whole * slotMetrics.iconSizeDp.dp.roundToPx() + (whole - 1) * spacingPx
                (px + 0.5f).toDp()
            }
        } else {
            contentViewportMainAxisDp.dp
        }
    Box(
        modifier =
            Modifier
                .dockRunSize(runsHorizontally, viewportDp)
                .then(
                    if (!scrolls) {
                        Modifier
                    } else {
                        Modifier
                            .clipToBounds()
                            .dockOverflowMask(
                                runsHorizontally = runsHorizontally,
                                fadeStart = overflowAffordance.showStart,
                                fadeEnd = overflowAffordance.showEnd && !suppressEndFade,
                            )
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        DockSlotRun(
            runsHorizontally = runsHorizontally,
            modifier =
                Modifier
                    .dockRunSize(runsHorizontally, contentMainAxisDp)
                    .then(if (scrolls) Modifier.dockRunScroll(runsHorizontally, scrollState) else Modifier),
            itemSpacingDp = slotMetrics.itemSpacingDp,
        ) {
            repeat(renderedSlotCount) { index ->
                val candidateIndex = widgetPickerDockPreview?.dockIndex
                val isWidgetCandidate = candidateIndex == index
                val itemIndex = if (candidateIndex != null && index > candidateIndex) index - 1 else index
                val previewItem = previewItems.getOrNull(itemIndex)
                // A preview reflow moves items between visual slots. Key actual items by their
                // stable launcher ID so the dragged node keeps its pointer-input coroutine until
                // the gesture commits or cancels.
                val slotKey =
                    if (isWidgetCandidate) {
                        "widget-candidate:$index"
                    } else {
                        previewItem?.id ?: "dock-placeholder:$index"
                    }
                key(slotKey) {
                    if (isWidgetCandidate) {
                        WidgetPickerDockPlaceholder(
                            preview = requireNotNull(widgetPickerDockPreview),
                            sizeDp = slotMetrics.iconSizeDp,
                        )
                    } else {
                        val spotlightColor =
                            rememberGlassSpotlightColor(
                                identity = (previewItem as? AppShortcutItem)?.appIdentity,
                                appIconLoader = appIconLoader,
                            )
                        DockSlot(
                            modifier =
                                Modifier
                                    .requiredSize(slotMetrics.iconSizeDp.dp)
                                    .dockEdgeFade()
                                    .glassSpotlightSource(key = slotKey, color = spotlightColor),
                            state =
                                DockSlotState(
                                    item = dockSlotItemState(previewItem),
                                    shortcutIndex = dock.items.indexOfFirst { item -> item.id == previewItem?.id },
                                    visualIndex = index,
                                    shortcutCount = dock.items.size,
                                    iconSizeDp = slotMetrics.iconSizeDp,
                                    itemSpacingDp = slotMetrics.itemSpacingDp,
                                    isEditing = isEditing,
                                    position = position,
                                ),
                            presentation = slotPresentation,
                            appIconLoader = appIconLoader,
                            dragState = dragState.value,
                            dragViewport = DockDragViewport(scrollState, contentViewportMainAxisDp),
                            onDragStateChanged = { dragState.value = it },
                            // A drag that leaves the dock drops straight onto the current home page
                            // (auto-placed at the first open cell) rather than opening the page/cell
                            // picker dialog -- that dialog stays reserved for the non-spatial "Move to
                            // home" menu action, which goes through slotPresentation above instead.
                            onDragDroppedAction = presentation.interactions.onAction,
                        )
                    }
                }
            }
        }
    }

    moveToHomeItemId.value?.let { itemId ->
        homeLayout?.let { layout ->
            DockToHomeDestinationDialog(
                itemId = itemId,
                layout = layout,
                onDismissRequest = { moveToHomeItemId.value = null },
                onDestinationSelected = { pageId, cell ->
                    presentation.interactions.onAction(dockMoveToHomeAction(itemId, pageId, cell))
                    moveToHomeItemId.value = null
                },
            )
        }
    }
}

/**
 * The slots themselves, laid out along the dock's run.
 *
 * A Row and a Column with the same children, chosen by axis, rather than one scrollable list with a
 * direction parameter: the slots are a handful of fixed-size items, so nothing here needs lazy
 * layout, and the two arrangements read plainly.
 */
@Composable
private fun DockSlotRun(
    runsHorizontally: Boolean,
    modifier: Modifier,
    itemSpacingDp: Int,
    content: @Composable () -> Unit,
) {
    if (runsHorizontally) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(itemSpacingDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(itemSpacingDp.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

/** Sizes along the dock's run and leaves the other axis to the content. */
private fun Modifier.dockRunSize(
    runsHorizontally: Boolean,
    mainAxis: Dp,
): Modifier = if (runsHorizontally) width(mainAxis) else height(mainAxis)

@Composable
private fun Modifier.dockRunScroll(
    runsHorizontally: Boolean,
    scrollState: ScrollState,
): Modifier = if (runsHorizontally) horizontalScroll(scrollState) else verticalScroll(scrollState)

@Composable
private fun WidgetPickerDockPlaceholder(
    preview: WidgetPickerDockPlacementPreview,
    sizeDp: Int,
) {
    val color =
        if (preview.isValid) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        }
    Box(
        modifier =
            Modifier
                .requiredSize(sizeDp.dp)
                .clip(RoundedCornerShape(DOCK_ICON_MASK_CORNER_RADIUS_DP.dp))
                .background(color)
                .testTag(WIDGET_PICKER_DOCK_PREVIEW_TEST_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (preview.isValid) "Place" else "Full",
            style = MaterialTheme.typography.labelSmall,
            color =
                if (preview.isValid) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
        )
    }
}

/**
 * Caps how long a horizontal dock's run may get, so a wide tablet does not stretch six icons across
 * the whole screen. An absolute dp is the right shape here: the cap exists because screens get
 * wider than a dock usefully needs to be, which is a statement about dp, not about proportion.
 */
private const val DOCK_MAX_HORIZONTAL_MAIN_AXIS_DP = 560

/**
 * Caps a vertical dock's run as a share of the height it was offered instead.
 *
 * A side dock runs down a screen whose height it does not know in advance, and a fixed dp would
 * either crowd a short screen or stop well short of a tall one. The overlay dock reaches the same
 * conclusion for its tall expanded form with its own screen fraction.
 */
private const val DOCK_MAX_VERTICAL_MAIN_AXIS_FRACTION = 0.7f

/**
 * Corner radius every dock icon mask shares -- shortcuts (via [LauncherAppIcon]'s own default),
 * folder/widget placeholders and the dynamic section's tiles alike -- so a shortcut, a folder, a
 * widget preview and a notification-derived entry all read as the same family of icon when they
 * sit in the same strip. Before this, the dynamic section masked its own tiles to [CircleShape]
 * while everything else here used this same 12dp squircle, so an avatar-style or
 * play-button-style notification icon (both routed through the dynamic section) looked like a
 * visually different *kind* of control from a plain app shortcut two slots over, rather than just
 * a different app. This is the small step of the cross-surface design pass's shared radius scale
 * (24/16/12), kept as its own dock-scoped constant rather than folding into [RiffleShapes] --
 * that general system has no 12dp step of its own (its closest, `radiusS`, is 8dp and serves
 * unrelated surfaces), and widening it to add one now would ripple well past this slice.
 */
internal const val DOCK_ICON_MASK_CORNER_RADIUS_DP = 12
internal const val DOCK_CROSS_AXIS_CHROME_DP = 32
internal const val DOCK_MAIN_AXIS_PADDING_DP = 14
internal const val DOCK_CROSS_AXIS_PADDING_DP = 10

/** The seam between the dock's two sections along its run: a 1dp rule with 8dp either side. */
internal const val DOCK_SECTION_DIVIDER_MAIN_AXIS_DP = 17

internal const val DOCK_OVERFLOW_FADE_WIDTH_DP = 20
private const val DOCK_EDGE_AUTO_SCROLL_ZONE_DP = 28
private const val DOCK_EDGE_AUTO_SCROLL_MAX_PX_PER_EVENT = 24f
private const val DOCK_DRAG_SLOT_HYSTERESIS = 0.15f
private const val DOCK_EDGE_AUTO_SCROLL_FRAME_DELAY_MILLIS = 16L
private const val DOCK_DRAG_LIFT_SCALE = 1.08f
private const val DOCK_DRAG_LIFT_ELEVATION = 12f
private const val DOCK_DRAG_LIFT_ANIMATION_MILLIS = 120
private const val SNAP_TOLERANCE_PX = 2
internal const val HOME_DOCK_SURFACE_TEST_TAG = "home-dock-surface"
internal const val WIDGET_PICKER_DOCK_PREVIEW_TEST_TAG = "widget-picker-dock-preview"

/**
 * The longest run the dock may have, given how much it was offered and which way it runs.
 *
 * The two axes want different kinds of cap, so this is where the difference lives rather than in
 * one number that has to suit both. [backgroundSizing] lifts both caps entirely when it is
 * [DockBackgroundSizing.FIXED]: that setting is the user asking for the dock to actually use the
 * full run it was offered, so a "Full width"/"Full height" dock that still stopped at a tablet-sized
 * absolute dp or 70% of a tall screen would be the setting doing nothing past a certain size --
 * exactly the mismatch (a longer background that still forced the same scrolling) this exists to fix.
 * The two caps still apply to [DockBackgroundSizing.DYNAMIC], where they keep their original job of
 * stopping a lightly-populated dock from stretching further than its icons need.
 */
internal fun dockMaxMainAxisDp(
    availableMainAxisDp: Int,
    runsHorizontally: Boolean,
    backgroundSizing: DockBackgroundSizing = DockBackgroundSizing.DYNAMIC,
): Int {
    if (backgroundSizing == DockBackgroundSizing.FIXED) {
        return availableMainAxisDp.coerceAtLeast(0)
    }
    return if (runsHorizontally) {
        DOCK_MAX_HORIZONTAL_MAIN_AXIS_DP
    } else {
        (availableMainAxisDp.coerceAtLeast(0) * DOCK_MAX_VERTICAL_MAIN_AXIS_FRACTION).toInt()
    }
}

/**
 * The dock's thickness -- across its run, not along it. The strip is one icon deep plus chrome
 * whichever edge it sits on, so this is the same arithmetic for a bottom dock's height and a side
 * dock's width.
 */
internal fun dockCrossAxisDp(iconSizeDp: Int): Int = iconSizeDp + DOCK_CROSS_AXIS_CHROME_DP

/**
 * How much room the slots themselves get along the dock's run, after the dock's own padding.
 *
 * [availableDockMainAxisDp] is taken as already capped, because how long a run may get depends on
 * which way it runs and only the caller knows that -- re-applying the horizontal cap here would
 * clamp a vertical dock to a number chosen for wide screens. The default is that horizontal cap,
 * for callers asking about a horizontal dock without a container to measure against.
 */
internal fun dockContentViewportMainAxisDp(
    slotCount: Int,
    iconSizeDp: Int,
    itemSpacingDp: Int,
    availableDockMainAxisDp: Int = DOCK_MAX_HORIZONTAL_MAIN_AXIS_DP,
): Int {
    if (slotCount <= 0) {
        return 0
    }
    val contentMainAxis = (slotCount * iconSizeDp) + ((slotCount - 1) * itemSpacingDp)
    val maxContentMainAxis =
        (availableDockMainAxisDp - (DOCK_MAIN_AXIS_PADDING_DP * 2)).coerceAtLeast(0)
    return min(contentMainAxis, maxContentMainAxis)
}

internal fun dockContainerMainAxisDp(
    availableMainAxisDp: Int,
    slotCount: Int,
    iconSizeDp: Int,
    itemSpacingDp: Int,
    backgroundSizing: DockBackgroundSizing,
    runsHorizontally: Boolean = true,
    /**
     * A further ceiling on the run, already measured against the screen by the caller -- how much
     * room the dynamic section's own priority has left the static side, once notifications have
     * taken what they need. `null` for every caller that predates the dynamic section, which leaves
     * this exactly the cap [dockMaxMainAxisDp] would compute on its own.
     */
    runMainAxisCapDp: Int? = null,
): Int {
    val maxDockMainAxis =
        runMainAxisCapDp?.let { cap -> min(availableMainAxisDp, cap) }
            ?: min(availableMainAxisDp, dockMaxMainAxisDp(availableMainAxisDp, runsHorizontally, backgroundSizing))
    if (backgroundSizing == DockBackgroundSizing.FIXED) {
        return maxDockMainAxis
    }
    val contentViewportMainAxis =
        dockContentViewportMainAxisDp(
            slotCount = slotCount,
            iconSizeDp = iconSizeDp,
            itemSpacingDp = itemSpacingDp,
            availableDockMainAxisDp = maxDockMainAxis,
        )
    return min(maxDockMainAxis, contentViewportMainAxis + (DOCK_MAIN_AXIS_PADDING_DP * 2))
}

/**
 * How much of the dock's run the dynamic section gets.
 *
 * The dynamic side goes first: what actually shows is capped to [slotLimit] tiles' worth (the live app
 * slots, plus now playing; fewer entries than that shrinks the section instead of
 * padding it out; more scrolls, see
 * [DockDynamicSection]), drawn in full whenever the run has room for it -- the static side is what
 * gives way, sized afterwards from whatever this leaves (see [dockContainerMainAxisDp]'s
 * `runMainAxisCapDp`), not the other way around. [maxRunMainAxisDp] only clamps this section's own
 * result so the whole strip never draws wider than the screen has.
 *
 * [maxRunMainAxisDp] is taken as already capped for the same reason [dockContentViewportMainAxisDp]
 * takes its own: how long a run may get depends on which way it runs, and only the caller knows
 * that. What does not fit is reached by scrolling the section rather than by shrinking its tiles,
 * so an entry is always the compact [entryExtentDp] tile whatever the run has room for. It is also where
 * the static side's floor lives, by construction rather than by clamping this function's result: the
 * caller reduces [maxRunMainAxisDp] by [dockStaticFloorMainAxisDp] before calling this, so this
 * section can never be sized to leave the static side less than a few pinned icons.
 */
internal fun dockDynamicSectionMainAxisDp(
    entryCount: Int,
    slotLimit: Int,
    entryExtentDp: Int,
    entrySpacingDp: Int,
    maxRunMainAxisDp: Int,
): Int {
    val visibleCount = entryCount.coerceAtMost(slotLimit.coerceAtLeast(0))
    if (visibleCount <= 0 || entryExtentDp <= 0) {
        return 0
    }
    val wanted = (visibleCount * entryExtentDp) + ((visibleCount - 1) * entrySpacingDp.coerceAtLeast(0))
    val room = maxRunMainAxisDp - DOCK_SECTION_DIVIDER_MAIN_AXIS_DP
    return min(wanted, room).coerceAtLeast(0)
}

/**
 * The least run the pinned side keeps when the dynamic side is drawn: up to [DOCK_MIN_VISIBLE_PINS] icons (fewer when
 * the dock has fewer) and the dock's own padding. The dynamic side gets the rest, so a crowded dock scrolls its pinned
 * run (at full icon size) rather than squeezing it, and never loses its pins altogether.
 */
internal fun dockStaticFloorMainAxisDp(
    slotCount: Int,
    iconSizeDp: Int,
    spacingDp: Int,
): Int {
    val visible = slotCount.coerceAtMost(DOCK_MIN_VISIBLE_PINS)
    if (visible <= 0) return 0
    return (visible * iconSizeDp) + ((visible - 1) * spacingDp.coerceAtLeast(0)) + (DOCK_MAIN_AXIS_PADDING_DP * 2)
}

/** The pinned icons that stay on show beside the dynamic side before the run scrolls. */
internal const val DOCK_MIN_VISIBLE_PINS = 3

/**
 * Whether [DockSurfaceStrip] should actually draw a divider and dynamic section, rather than just
 * reserve room for one.
 *
 * A caller can reserve room in [DockSurfaceMetrics.containerMainAxisDp] for a dynamic section
 * without asking this strip to draw one -- [ExpandedDockSurface] does exactly that, to keep the
 * static side's width steady across the collapsed/expanded transition, while the shelf's own card
 * row shows the entries instead. Drawing the section there anyway, with nothing in it, would tack a
 * dead gap and an orphaned divider onto the strip for content that was never going to be there.
 */
internal fun dockSurfaceStripShowsDynamicSection(
    surfaceMetrics: DockSurfaceMetrics,
    dynamicEntries: List<DockDynamicEntry>,
): Boolean = surfaceMetrics.dynamicSectionMainAxisDp > 0 && dynamicEntries.isNotEmpty()

/**
 * The strip's own run: the full [DockSurfaceMetrics.surfaceMainAxisDp] only when the dynamic section or the contextual
 * mode's row is drawn.
 */
internal fun dockSurfaceStripMainAxisDp(
    surfaceMetrics: DockSurfaceMetrics,
    showDynamicSection: Boolean,
): Int =
    if (showDynamicSection || surfaceMetrics.contextualRun != null) {
        surfaceMetrics.surfaceMainAxisDp
    } else {
        surfaceMetrics.containerMainAxisDp
    }

internal fun dockRenderedSlotCount(
    capacity: Int,
    itemCount: Int,
    isEditing: Boolean,
): Int =
    when {
        capacity <= 0 && isEditing -> 0
        isEditing -> capacity.coerceAtLeast(itemCount)
        // Browsing never renders vacant slots. This also keeps legacy capacity-zero layouts
        // recoverable: their persisted items remain reachable for launch or removal.
        else -> itemCount
    }

internal fun dockBackgroundVisible(
    capacity: Int,
    itemCount: Int,
    isEditing: Boolean,
    backgroundSizing: DockBackgroundSizing,
): Boolean =
    when {
        backgroundSizing == DockBackgroundSizing.FIXED -> true
        !isEditing && itemCount > 0 -> true
        capacity <= 0 -> false
        // An empty app catalog can be a transient recovery state. Keep an enabled dynamic dock
        // visible so it does not disappear until app discovery completes.
        else -> true
    }

internal data class DockOverflowAffordance(
    val showStart: Boolean,
    val showEnd: Boolean,
) {
    constructor(
        scrollOffsetPx: Int,
        maxScrollOffsetPx: Int,
    ) : this(
        showStart = maxScrollOffsetPx > 0 && scrollOffsetPx > 0,
        showEnd = maxScrollOffsetPx > 0 && scrollOffsetPx < maxScrollOffsetPx,
    )
}

internal data class DockPresentation(
    val notificationGroupsByApp: List<AppNotificationGroup>,
    val appShortcutsByApp: AppShortcutsByApp,
    val widgetViewFactory: HomeWidgetViewFactory,
    val interactions: DockInteractions,
)

internal data class DockInteractions(
    val haptics: LauncherHaptics = NoopLauncherHaptics,
    val onFolderOpen: (FolderItem) -> Unit = {},
    val isShelfExpanded: Boolean = false,
    val onShelfExpandedChange: ((Boolean) -> Unit)? = null,
    /**
     * How the shelf is reached. Only [DockExpandAffordance.GESTURE] attaches the swipe handler;
     * [DockExpandAffordance.BUTTON] leaves the drag alone and drives [onShelfExpandedChange] from a
     * visible control instead.
     */
    val shelfExpandAffordance: DockExpandAffordance = DockExpandAffordance.GESTURE,
    /** The edge this dock is on, which is the direction its shelf opens away from. */
    val position: DockPosition = DockPosition.BOTTOM,
    val reducedMotion: Boolean = false,
    val homeInsetPolicy: HomeInsetPolicy = HomeInsetPolicy(),
    val homeLayout: HomeLayout? = null,
    /**
     * Items the active mode adds to a pinned app's long-press menu. A tap on a pinned app always
     * opens it, in every mode; this is where a mode offers anything more (Cards: "Show stage").
     */
    val staticItemMenuExtras: DockItemMenuExtras = DockItemMenuExtras(),
    /**
     * What a mode wants a tap on a pinned app to do instead of opening it; null keeps the default
     * (Cards: a pinned app that is also a stage navigates to it instead, see CardsDockPinning.kt).
     */
    val staticItemTapOverride: (AppIdentity) -> LauncherShellAction? = { null },
    /** Whether a home-grid item is currently being dragged over the dock, and would drop into it. */
    val isDropHighlighted: Boolean = false,
    val onAction: (LauncherShellAction) -> Unit,
)

internal fun DockAlignment.toBoxAlignment(): Alignment =
    when (this) {
        DockAlignment.START -> Alignment.CenterStart
        DockAlignment.CENTER -> Alignment.Center
        DockAlignment.END -> Alignment.CenterEnd
    }

internal fun dockMoveToHomeAction(
    itemId: LauncherItemId,
    pageId: LauncherPageId,
    cell: GridCell,
): LauncherShellAction.MoveDockItemToHome =
    LauncherShellAction.MoveDockItemToHome(
        itemId = itemId,
        pageId = pageId,
        cell = cell,
    )

@Composable
private fun DockToHomeDestinationDialog(
    itemId: LauncherItemId,
    layout: HomeLayout,
    onDismissRequest: () -> Unit,
    onDestinationSelected: (LauncherPageId, GridCell) -> Unit,
) {
    val pages = layout.pages.filter { page -> page.type !is LauncherPageType.Generated }
    if (pages.isEmpty()) {
        return
    }
    val selectedPageId =
        remember(itemId) {
            mutableStateOf(
                layout.selectedPageId.takeIf { it in pages.map(LauncherPage::id) } ?: pages.first().id,
            )
        }
    val selectedPage = pages.first { page -> page.id == selectedPageId.value }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.menu_move_to_home)) },
        text = {
            Column {
                Text(stringResource(R.string.move_to_home_choose_page))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    pages.forEachIndexed { index, page ->
                        TextButton(onClick = { selectedPageId.value = page.id }) {
                            Text(
                                if (page.id == selectedPage.id) {
                                    stringResource(R.string.home_page_number, index + 1)
                                } else {
                                    "${index + 1}"
                                },
                            )
                        }
                    }
                }
                Text(stringResource(R.string.move_to_home_choose_cell))
                repeat(selectedPage.grid.rows) { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        repeat(selectedPage.grid.columns) { column ->
                            val cell = GridCell(column = column, row = row)
                            TextButton(onClick = { onDestinationSelected(selectedPage.id, cell) }) {
                                Text("${column + 1},${row + 1}")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismissRequest) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private data class DockSlotState(
    val item: DockSlotItemState?,
    val shortcutIndex: Int,
    val visualIndex: Int,
    val shortcutCount: Int,
    val iconSizeDp: Int,
    val itemSpacingDp: Int,
    val isEditing: Boolean,
    /** The edge the dock is on, which is what tells a drag which way is along its run and which is off it. */
    val position: DockPosition,
)

internal data class DockDragState(
    val itemId: LauncherItemId,
    val originIndex: Int,
    val targetIndex: Int,
    /** Home has taken the drag on as a Home drag (the lifted item, the push ring); the slot wears its ghost. */
    val external: Boolean = false,
)

private data class DockDragViewport(
    val scrollState: androidx.compose.foundation.ScrollState,
    val contentViewportMainAxisDp: Int,
)

internal fun dockItemTestTag(itemId: LauncherItemId): String = "dock-item:${itemId.value}"

internal fun DockSlotItemState.isDirectDockDragEligible(): Boolean {
    return this is DockSlotItemState.Shortcut || this is DockSlotItemState.Folder
}

internal fun List<LauncherItem>.dockItemsForPreview(drag: DockDragState?): List<LauncherItem> {
    if (drag == null || drag.itemId !in map { it.id }) return this
    val sourceIndex = indexOfFirst { it.id == drag.itemId }
    val targetIndex = drag.targetIndex.coerceIn(0, lastIndex)
    return toMutableList().apply { add(targetIndex, removeAt(sourceIndex)) }
}

/**
 * Returns a bounded content-scroll delta while a drag is inside either overflow edge zone.
 * Callers apply the result to [androidx.compose.foundation.ScrollState.dispatchRawDelta], which
 * additionally clamps it to the actual scroll range.
 */
internal fun dockEdgeAutoScrollDelta(
    pointerX: Float,
    viewportWidthPx: Float,
    edgeZonePx: Float,
): Float {
    if (viewportWidthPx <= 0f || edgeZonePx <= 0f) return 0f

    val edgePressure =
        when {
            pointerX < edgeZonePx -> (pointerX - edgeZonePx) / edgeZonePx
            pointerX > viewportWidthPx - edgeZonePx -> (pointerX - (viewportWidthPx - edgeZonePx)) / edgeZonePx
            else -> 0f
        }
    return (edgePressure * DOCK_EDGE_AUTO_SCROLL_MAX_PX_PER_EVENT)
        .coerceIn(-DOCK_EDGE_AUTO_SCROLL_MAX_PX_PER_EVENT, DOCK_EDGE_AUTO_SCROLL_MAX_PX_PER_EVENT)
}

/** Keeps a candidate in its current slot until the drag clears a hysteresis-adjusted boundary. */
internal fun dockDragTargetIndex(
    originIndex: Int,
    currentTargetIndex: Int,
    draggedSlotDeltaPx: Float,
    slotWidthPx: Float,
    itemCount: Int,
): Int {
    if (itemCount <= 0 || slotWidthPx <= 0f) return originIndex

    val draggedSlots = draggedSlotDeltaPx / slotWidthPx
    var targetIndex = currentTargetIndex.coerceIn(0, itemCount - 1)
    while (
        targetIndex < itemCount - 1 &&
        draggedSlots > (targetIndex - originIndex) + 0.5f + DOCK_DRAG_SLOT_HYSTERESIS
    ) {
        targetIndex += 1
    }
    while (
        targetIndex > 0 &&
        draggedSlots < (targetIndex - originIndex) - 0.5f - DOCK_DRAG_SLOT_HYSTERESIS
    ) {
        targetIndex -= 1
    }
    return targetIndex
}

private data class DockShortcutState(
    val iconSizeDp: Int,
    val shortcutIndex: Int,
    val shortcutCount: Int,
    val isEditing: Boolean,
    val notificationCount: Int,
    val appShortcuts: List<AppShortcut>,
)

@Composable
private fun DockSlot(
    modifier: Modifier,
    state: DockSlotState,
    presentation: DockPresentation,
    appIconLoader: AppIconLoader,
    dragState: DockDragState?,
    dragViewport: DockDragViewport,
    onDragStateChanged: (DockDragState?) -> Unit,
    onDragDroppedAction: (LauncherShellAction) -> Unit,
) {
    // The drag sits on the icon itself, inside its click: a tap detector with a long-click consumes the rest of the
    // press after the hold, which would end a drag held by something above it.
    val slotDrag =
        dockSlotDragModifier(
            state = state,
            presentation = presentation,
            dragViewport = dragViewport,
            onDragStateChanged = onDragStateChanged,
            onDragDroppedAction = onDragDroppedAction,
        )
    val shortcut = (state.item as? DockSlotItemState.Shortcut)?.shortcut
    // Carried by Home, the pinned app is the lifted icon on the finger: its slot shows the ghost of the app (the
    // outline where it would land in the Dock, the dimmed icon while the finger is away). The icon stays composed,
    // unseen, to keep the gesture it started.
    val ghosting = shortcut != null && dragState?.itemId == shortcut.id && dragState.external
    Box(
        modifier =
            dockSlotModifier(
                modifier = modifier,
                state = state,
                presentation = presentation,
                dragState = dragState,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.graphicsLayer { alpha = if (ghosting) 0f else 1f }) {
            CompositionLocalProvider(LocalDockSlotDrag provides slotDrag) {
                DockSlotContent(state, presentation, appIconLoader)
            }
        }
        if (ghosting && shortcut != null) {
            HomeGhostIcon(
                identity = shortcut.appIdentity,
                iconLoader = appIconLoader,
                outline = LocalDockExternalOverDock.current(),
                modifier = Modifier.requiredSize(state.iconSizeDp.dp),
            )
        }
    }
}

/** Where each pinned item's slot lies, reported to the Home surface so a Home item dropped on the Dock lands at one. */
internal val LocalDockPinnedSlotBoundsSink =
    staticCompositionLocalOf<(LauncherItemId, Rect?) -> Unit> { { _, _ -> } }

/** The pick-up drag of the Dock slot an icon stands in: the icon applies it after its own click handling. */
private val LocalDockSlotDrag = compositionLocalOf<Modifier> { Modifier }

@Composable
private fun DockSlotContent(
    state: DockSlotState,
    presentation: DockPresentation,
    appIconLoader: AppIconLoader,
) {
    when (val item = state.item) {
        null -> Unit
        is DockSlotItemState.Shortcut ->
            DockShortcut(
                shortcut = item.shortcut,
                state =
                    DockShortcutState(
                        iconSizeDp = state.iconSizeDp,
                        shortcutIndex = state.shortcutIndex,
                        shortcutCount = state.shortcutCount,
                        isEditing = state.isEditing,
                        notificationCount =
                            presentation.notificationGroupsByApp.notificationCountFor(
                                item.shortcut,
                            ),
                        appShortcuts = presentation.appShortcutsByApp[item.shortcut.appIdentity].orEmpty(),
                    ),
                presentation = presentation,
                appIconLoader = appIconLoader,
            )
        is DockSlotItemState.Folder ->
            DockFolder(
                folder = item.folder,
                state = state,
                presentation = presentation,
            )
        is DockSlotItemState.Widget ->
            DockWidgetSlot(
                widget = item.widget,
                iconSizeDp = state.iconSizeDp,
                isEditing = state.isEditing,
                shortcutIndex = state.shortcutIndex,
                shortcutCount = state.shortcutCount,
                presentation = presentation,
            )
        is DockSlotItemState.Placeholder ->
            DockItemPlaceholder(
                item = item,
                iconSizeDp = state.iconSizeDp,
            )
    }
}

@Composable
private fun dockSlotModifier(
    modifier: Modifier,
    state: DockSlotState,
    presentation: DockPresentation,
    dragState: DockDragState?,
): Modifier {
    val editingSlotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f)
    val lift =
        dockDragLift(
            isBeingDragged = dragState?.itemId == state.item?.id && dragState?.external != true,
            reducedMotion = presentation.interactions.reducedMotion,
        )
    return modifier
        .then(
            if (state.isEditing) {
                Modifier.clip(LocalLauncherCardShape.current).background(editingSlotColor)
            } else {
                Modifier
            },
        )
        .then(state.item?.let { item -> Modifier.testTag(dockItemTestTag(item.id)) } ?: Modifier)
        .graphicsLayer {
            scaleX = lift.scale
            scaleY = lift.scale
            shadowElevation = lift.elevation
        }
}

/**
 * The slot's pick-up drag, to be applied by its icon. Reordering needs no edit mode in Home mode: a long-press then a
 * move lifts a pinned item. In the contextual mode the same hold-then-move is the scrub (the Dock's one pointer loop),
 * so a pinned item does not lift there.
 */
@Suppress("LongParameterList")
@Composable
private fun dockSlotDragModifier(
    state: DockSlotState,
    presentation: DockPresentation,
    dragViewport: DockDragViewport,
    onDragStateChanged: (DockDragState?) -> Unit,
    onDragDroppedAction: (LauncherShellAction) -> Unit,
): Modifier {
    val contextual = LocalDockPinnedStream.current?.contextual == true
    val choice = LocalDockChoice.current
    val homeDropAt = LocalDockHomeDropAt.current
    val externalDrag = LocalDockExternalDrag.current
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val slotBoundsSink = LocalDockPinnedSlotBoundsSink.current
    val itemId = state.item?.id
    DisposableEffect(itemId, slotBoundsSink) { onDispose { itemId?.let { slotBoundsSink(it, null) } } }
    return Modifier
        .onGloballyPositioned { positioned ->
            coordinates[0] = positioned
            if (itemId != null && positioned.isAttached) {
                slotBoundsSink(itemId, Rect(positioned.positionInRoot(), positioned.size.toSize()))
            }
        }
        .dockItemDrag(
            state = state,
            enabled = state.isEditing || !contextual,
            home =
                DockDragHome(
                    toRoot = { local -> coordinates[0]?.takeIf { it.isAttached }?.localToRoot(local) ?: local },
                    dropAt = { homeDropAt() },
                    onHoldMoved = { choice?.dismissMenus() },
                    externalDrag = { externalDrag() },
                ),
            slotSizeDp = state.iconSizeDp,
            itemSpacingDp = state.itemSpacingDp,
            dragViewport = dragViewport,
            onDragStateChanged = onDragStateChanged,
            haptics = presentation.interactions.haptics,
            onAction = onDragDroppedAction,
        )
}

private data class DockDragLift(val scale: Float, val elevation: Float)

@Composable
private fun dockDragLift(
    isBeingDragged: Boolean,
    reducedMotion: Boolean,
): DockDragLift {
    val animationSpec: AnimationSpec<Float> = if (reducedMotion) snap() else tween(DOCK_DRAG_LIFT_ANIMATION_MILLIS)
    val scale by
        animateFloatAsState(
            targetValue = if (isBeingDragged) DOCK_DRAG_LIFT_SCALE else 1f,
            animationSpec = animationSpec,
            label = "dockItemLiftScale",
        )
    val elevation by
        animateFloatAsState(
            targetValue = if (isBeingDragged) DOCK_DRAG_LIFT_ELEVATION else 0f,
            animationSpec = animationSpec,
            label = "dockItemLiftElevation",
        )
    return DockDragLift(scale, elevation)
}

@Suppress("LongParameterList", "CyclomaticComplexMethod", "LongMethod")
private fun Modifier.dockItemDrag(
    state: DockSlotState,
    enabled: Boolean,
    home: DockDragHome,
    slotSizeDp: Int,
    itemSpacingDp: Int,
    dragViewport: DockDragViewport,
    onDragStateChanged: (DockDragState?) -> Unit,
    haptics: LauncherHaptics,
    onAction: (LauncherShellAction) -> Unit,
): Modifier {
    return state.item
        ?.takeIf { item -> enabled && item.isDirectDockDragEligible() }
        ?.id
        ?.let { itemId ->
            pointerInput(itemId, state.shortcutIndex, state.shortcutCount, slotSizeDp, itemSpacingDp, state.position) {
                coroutineScope {
                    var dragXPx = 0f
                    var dragYPx = 0f
                    var targetIndex = state.shortcutIndex
                    var initialScrollOffset = 0
                    var edgeAutoScrollDelta = 0f
                    var autoScrollJob: Job? = null
                    var moved = false
                    var lastLocal = Offset.Zero
                    // Once the hold has moved, Home carries the drag too: the lifted item, the push ring on Home's
                    // pages, the Remove target. Over the Dock the Dock's own reorder stays what a release does.
                    var external: HomeExternalDrag? = null

                    fun updateCandidate(slotSizePx: Float) {
                        targetIndex =
                            dockDragTargetIndex(
                                originIndex = state.shortcutIndex,
                                currentTargetIndex = targetIndex,
                                draggedSlotDeltaPx =
                                    state.position.dragAlongRunPx(dragXPx, dragYPx) +
                                        dragViewport.scrollState.value - initialScrollOffset,
                                slotWidthPx = slotSizePx,
                                itemCount = state.shortcutCount,
                            )
                        onDragStateChanged(DockDragState(itemId, state.shortcutIndex, targetIndex, external != null))
                    }

                    fun updateEdgeAutoScroll(slotSizePx: Float) {
                        if (edgeAutoScrollDelta == 0f) {
                            autoScrollJob?.cancel()
                            return
                        }
                        if (autoScrollJob?.isActive == true) return
                        autoScrollJob =
                            launch {
                                while (isActive && edgeAutoScrollDelta != 0f) {
                                    val scrollOffset = dragViewport.scrollState.value
                                    dragViewport.scrollState.dispatchRawDelta(edgeAutoScrollDelta)
                                    if (dragViewport.scrollState.value == scrollOffset) break
                                    updateCandidate(slotSizePx)
                                    delay(DOCK_EDGE_AUTO_SCROLL_FRAME_DELAY_MILLIS)
                                }
                            }
                    }

                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            dragXPx = 0f
                            dragYPx = 0f
                            targetIndex = state.shortcutIndex
                            initialScrollOffset = dragViewport.scrollState.value
                            edgeAutoScrollDelta = 0f
                            moved = false
                            external = null
                            haptics.longPress()
                            onDragStateChanged(DockDragState(itemId, state.shortcutIndex, state.shortcutIndex))
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            dragXPx += amount.x
                            dragYPx += amount.y
                            lastLocal = change.position
                            // Menu unless it moves: the hold's menu closes once the finger leaves touch slop.
                            if (!moved && HoldMenuRule.leavesMenu(dragXPx, dragYPx, viewConfiguration.touchSlop)) {
                                moved = true
                                home.onHoldMoved()
                                external =
                                    home.externalDrag()?.takeIf {
                                        it.start(ExternalHomeDragSource.Dock(itemId), home.toRoot(change.position))
                                    }
                            }
                            if (moved) external?.move(home.toRoot(change.position))
                            val slotSizePx = density * (slotSizeDp + itemSpacingDp)
                            val viewportSizePx = density * dragViewport.contentViewportMainAxisDp
                            val pointerAlongRunPx =
                                (state.visualIndex * slotSizePx) - dragViewport.scrollState.value +
                                    state.position.dragAlongRunPx(change.position.x, change.position.y)
                            edgeAutoScrollDelta =
                                dockEdgeAutoScrollDelta(
                                    pointerX = pointerAlongRunPx,
                                    viewportWidthPx = viewportSizePx,
                                    edgeZonePx = density * DOCK_EDGE_AUTO_SCROLL_ZONE_DP,
                                )
                            updateCandidate(slotSizePx)
                            updateEdgeAutoScroll(slotSizePx)
                        },
                        onDragEnd = {
                            autoScrollJob?.cancel()
                            // A hold that never moved is the menu, not a drag: nothing to drop.
                            val carried = external
                            if (carried != null) {
                                // Home does what the release means on its side; over the Dock it is a reorder.
                                external = null
                                if (carried.end() && targetIndex != state.shortcutIndex) {
                                    onAction(LauncherShellAction.MoveDockShortcutToIndex(itemId, targetIndex))
                                }
                            } else if (moved) {
                                dockDragDropAction(
                                    itemId = itemId,
                                    originIndex = state.shortcutIndex,
                                    targetIndex = targetIndex,
                                    awayFromEdgePx =
                                        state.position.dragAwayFromEdgePx(dragXPx, dragYPx),
                                    dockItemSizePx = density * slotSizeDp,
                                )?.let { action -> dockDropOnHome(action, home.dropAt(), home.toRoot(lastLocal)) }
                                    ?.let(onAction)
                            }
                            onDragStateChanged(null)
                        },
                        onDragCancel = {
                            autoScrollJob?.cancel()
                            external?.cancel()
                            external = null
                            onDragStateChanged(null)
                        },
                    )
                }
            }
        } ?: this
}

/** What a Dock item's drag needs of Home: where a finger is in the root, what Home has under it, the menu rule. */
private class DockDragHome(
    val toRoot: (Offset) -> Offset,
    /** Where a Dock item dropped on Home lands (the page under the finger), or null while Home does not say. */
    val dropAt: () -> ((Offset) -> HomeDropTarget?)?,
    /** The hold's menu closes: the finger moved past slop. */
    val onHoldMoved: () -> Unit,
    /** What Home offers to carry the drag on as a Home drag, or null while no Home stands beside the Dock. */
    val externalDrag: () -> HomeExternalDrag?,
)

/** The Home cell a Dock item dropped at a finger would land in. */
internal data class HomeDropTarget(
    val pageId: LauncherPageId,
    val cell: GridCell,
    /** Whether no item stands there: otherwise the first free cell of the page takes it. */
    val free: Boolean,
)

/** What Home offers a Dock drag to go on as a Home drag; set by the Home surface, read by the Dock's drag. */
internal val LocalDockExternalDrag = staticCompositionLocalOf<() -> HomeExternalDrag?> { { null } }

/** Whether a Dock drag Home carries is over the Dock now (its slot wears the outline) or away from it (the ghost). */
internal val LocalDockExternalOverDock = staticCompositionLocalOf<() -> Boolean> { { true } }

/** Where Home takes a Dock item dropped in the root: set by the Home surface, read by the Dock's drag. */
internal val LocalDockHomeDropAt =
    staticCompositionLocalOf<() -> ((Offset) -> HomeDropTarget?)?> { { null } }

/**
 * A Dock item dragged out onto Home is placed where it is dropped: the cell under the finger when it is free, else
 * the first free cell of that page. Dropped where Home has no page under the finger (the margin, the Dock's own room)
 * it is not a valid target and the item returns (nothing changes). Without a Home surface to ask (a Dock shown on
 * its own) the
 * older rule applies: the first free cell of the selected page.
 */
internal fun dockDropOnHome(
    action: LauncherShellAction,
    homeDropAt: ((Offset) -> HomeDropTarget?)?,
    fingerInRoot: Offset,
): LauncherShellAction? {
    if (action !is LauncherShellAction.MoveDockItemToHome || homeDropAt == null) return action
    val target = homeDropAt(fingerInRoot)
    return target?.let { action.copy(pageId = it.pageId, cell = it.cell.takeIf { _ -> it.free }) }
}

/**
 * What a finished dock drag means: a move to another slot, a move out to home, or nothing.
 *
 * [awayFromEdgePx] is the drag measured off the dock's edge rather than up the screen, so a dock on
 * a side reads a sideways pull the same way a bottom dock reads an upward one.
 */
internal fun dockDragDropAction(
    itemId: LauncherItemId,
    originIndex: Int,
    targetIndex: Int,
    awayFromEdgePx: Float,
    dockItemSizePx: Float,
): LauncherShellAction? =
    when {
        awayFromEdgePx >= dockItemSizePx -> LauncherShellAction.MoveDockItemToHome(itemId)
        targetIndex != originIndex -> LauncherShellAction.MoveDockShortcutToIndex(itemId, targetIndex)
        else -> null
    }

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun DockFolder(
    folder: FolderItem,
    state: DockSlotState,
    presentation: DockPresentation,
) {
    val isContextMenuExpanded = remember(folder.id) { mutableStateOf(false) }
    val modifier =
        (
            if (state.isEditing) {
                Modifier.clickable(onClick = { isContextMenuExpanded.value = true })
            } else {
                Modifier.clickable(onClick = { presentation.interactions.onFolderOpen(folder) })
            }
        ).then(LocalDockSlotDrag.current)

    Box(modifier = Modifier.requiredSize(state.iconSizeDp.dp)) {
        DockItemPlaceholder(
            item =
                DockSlotItemState.Placeholder(
                    id = folder.id,
                    label = folder.label,
                    kind = DockSlotPlaceholderKind.FOLDER,
                ),
            iconSizeDp = state.iconSizeDp,
            modifier = modifier,
        )
        ShortcutContextMenu(
            expanded = isContextMenuExpanded.value,
            items =
                dockFolderContextMenuItems(
                    folder = folder,
                    isEditing = state.isEditing,
                    shortcutIndex = state.shortcutIndex,
                    shortcutCount = state.shortcutCount,
                    text = rememberSettingsText(),
                ),
            onDismissRequest = { isContextMenuExpanded.value = false },
            onAction = presentation.interactions.onAction,
        )
    }
}

/**
 * The press that starts on a pinned icon has a non-gesture route: "Show <app> in Stream" (in the contextual mode a tap
 * already does it).
 */
@Composable
private fun Modifier.showInStreamAction(
    shortcut: AppShortcutItem,
    pinned: DockPinnedStream?,
    enabled: Boolean,
): Modifier {
    if (pinned == null || pinned.contextual || !enabled) return this
    val label = stringResource(R.string.dock_live_app_show_in_stream_action, shortcut.label)
    return semantics {
        customActions =
            listOf(
                CustomAccessibilityAction(label) {
                    pinned.onShow(shortcut.appIdentity)
                    true
                },
            )
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
@Suppress("LongMethod")
private fun DockShortcut(
    shortcut: AppShortcutItem,
    state: DockShortcutState,
    presentation: DockPresentation,
    appIconLoader: AppIconLoader,
) {
    val isContextMenuExpanded = remember(shortcut.id) { mutableStateOf(false) }
    val pinned = LocalDockPinnedStream.current
    val entryKey = remember(shortcut.appIdentity) { pinnedEntryKey(shortcut.appIdentity) }
    val entryBoundsSink = LocalDockDynamicEntryBoundsSink.current
    DisposableEffect(entryKey, entryBoundsSink) { onDispose { entryBoundsSink(entryKey, null) } }
    val tileShape = RoundedCornerShape(DOCK_ICON_MASK_CORNER_RADIUS_DP.dp)
    val isOpenPage = !state.isEditing && pinned?.selectedKey == entryKey

    Box(
        modifier =
            Modifier
                .requiredSize(state.iconSizeDp.dp)
                // Where the icon lies, whole, so a press can start on it and a choice can select it (not editing).
                .then(
                    if (state.isEditing) {
                        Modifier
                    } else {
                        Modifier
                            .onGloballyPositioned { coordinates ->
                                entryBoundsSink(entryKey, Rect(coordinates.positionInRoot(), coordinates.size.toSize()))
                            }
                            .dockChoiceMark(entryKey, tileShape, presentation.interactions.reducedMotion)
                    },
                )
                .then(
                    if (isOpenPage) {
                        Modifier.border(SELECTED_ENTRY_RING_DP.dp, MaterialTheme.colorScheme.primary, tileShape)
                    } else {
                        Modifier
                    },
                ),
    ) {
        LauncherAppIcon(
            identity = shortcut.appIdentity,
            label = shortcut.label,
            iconLoader = appIconLoader,
            modifier =
                Modifier.requiredSize(state.iconSizeDp.dp)
                    // The contextual mode: the app whose page is open says so, as the dynamic tiles do.
                    .then(
                        if (pinned?.contextual == true && !state.isEditing) {
                            Modifier.semantics { selected = isOpenPage }
                        } else {
                            Modifier
                        },
                    )
                    .showInStreamAction(shortcut, pinned, enabled = !state.isEditing)
                    .then(
                        if (state.isEditing) {
                            Modifier.clickable(onClick = { isContextMenuExpanded.value = true })
                        } else {
                            Modifier.combinedClickable(
                                onClick = {
                                    val override =
                                        presentation.interactions.staticItemTapOverride(shortcut.appIdentity)
                                    when {
                                        // The contextual mode: a tap switches to the app's page, as on every icon.
                                        pinned?.contextual == true && override == null ->
                                            pinned.onShow(shortcut.appIdentity)
                                        else ->
                                            presentation.interactions.onAction(override ?: shortcut.launchAction())
                                    }
                                },
                                onLongClick = {
                                    presentation.interactions.haptics.longPress()
                                    isContextMenuExpanded.value = true
                                },
                                onLongClickLabel = "Show ${shortcut.label} actions",
                                // In the contextual mode a tap shows the page, and opens the app when it is showing.
                                onClickLabel =
                                    if (pinned?.contextual == true) {
                                        stringResource(
                                            if (isOpenPage) {
                                                R.string.dock_live_app_open_action
                                            } else {
                                                R.string.dock_live_app_show_action
                                            },
                                            shortcut.label,
                                        )
                                    } else {
                                        null
                                    },
                            )
                        },
                    )
                    .then(LocalDockSlotDrag.current),
        )

        if (!state.isEditing) {
            NotificationCountBadge(
                count = state.notificationCount,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
        ShortcutContextMenu(
            expanded = isContextMenuExpanded.value,
            items =
                dockShortcutContextMenuItems(
                    shortcut = shortcut,
                    appShortcuts = state.appShortcuts,
                    isEditing = state.isEditing,
                    shortcutIndex = state.shortcutIndex,
                    shortcutCount = state.shortcutCount,
                    modeItems = presentation.interactions.staticItemMenuExtras.forApp(shortcut.appIdentity),
                    text = rememberSettingsText(),
                    summon = LocalSummonRing.current,
                ),
            onDismissRequest = { isContextMenuExpanded.value = false },
            onAction = presentation.interactions.onAction,
        )
    }
}

internal fun dockShortcutContextMenuItems(
    shortcut: AppShortcutItem,
    appShortcuts: List<AppShortcut> = emptyList(),
    isEditing: Boolean = false,
    shortcutIndex: Int = 0,
    shortcutCount: Int = 1,
    modeItems: List<ShortcutContextMenuItem> = emptyList(),
    text: SettingsText,
    summon: SummonSettings? = null,
): List<ShortcutContextMenuItem> {
    val editItems =
        if (isEditing) {
            listOf(
                ShortcutContextMenuItem(
                    label = text.text(R.string.menu_move_left),
                    action =
                        LauncherShellAction.MoveDockShortcut(
                            itemId = shortcut.id,
                            direction = DockItemMoveDirection.LEFT,
                        ),
                    enabled = shortcutIndex > 0,
                ),
                ShortcutContextMenuItem(
                    label = text.text(R.string.menu_move_right),
                    action =
                        LauncherShellAction.MoveDockShortcut(
                            itemId = shortcut.id,
                            direction = DockItemMoveDirection.RIGHT,
                        ),
                    enabled = shortcutIndex < shortcutCount - 1,
                ),
                ShortcutContextMenuItem(
                    label = text.text(R.string.menu_move_to_start),
                    action = LauncherShellAction.MoveDockShortcutToIndex(shortcut.id, targetIndex = 0),
                    enabled = shortcutIndex > 0,
                ),
                ShortcutContextMenuItem(
                    label = text.text(R.string.menu_move_to_end),
                    action =
                        LauncherShellAction.MoveDockShortcutToIndex(
                            shortcut.id,
                            targetIndex = shortcutCount - 1,
                        ),
                    enabled = shortcutIndex < shortcutCount - 1,
                ),
            )
        } else {
            emptyList()
        }

    // A tap on a pinned app opens it in every mode (#1212), so the menu no longer repeats "Open".
    // What the active mode adds (Cards: "Show stage", "Pin stage") leads the browsing menu.
    val browsingModeItems = if (isEditing) emptyList() else modeItems

    return editItems +
        browsingModeItems +
        shortcutContextMenuItems(
            shortcut = shortcut,
            surface = ShortcutContextSurface.DOCK,
            appShortcuts = appShortcuts,
            text = text,
            summon = summon,
        )
}

/** How far along the room the Dock's alignment puts a body: 0 at the start, a half centred, 1 at the end. */
private fun DockAlignment.fraction(): Float =
    when (this) {
        DockAlignment.START -> 0f
        DockAlignment.CENTER -> 0.5f
        DockAlignment.END -> 1f
    }
