@file:Suppress("LongParameterList", "TooManyFunctions")

package com.riffle.app.launcher

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.app.launcher.expressions.NoExpressionImageLoader
import com.riffle.app.launcher.glance.GlanceHost
import com.riffle.app.launcher.glance.LocalGlanceHost
import com.riffle.app.launcher.library.LibraryPagedView
import com.riffle.app.launcher.library.LibrarySheet
import com.riffle.app.launcher.library.libraryState
import com.riffle.app.launcher.search.DockSearchSurface
import com.riffle.app.launcher.stream.LocalStreamViewButton
import com.riffle.app.launcher.stream.StreamDestination
import com.riffle.app.launcher.stream.StreamDockLink
import com.riffle.app.launcher.stream.StreamHost
import com.riffle.app.launcher.summon.LocalSummonCategorySymbols
import com.riffle.app.launcher.summon.LocalSummonIconShape
import com.riffle.app.launcher.summon.LocalSummonImages
import com.riffle.app.launcher.summon.SummonHome
import com.riffle.core.domain.launcher.HomeRoleStatus
import com.riffle.core.domain.launcher.LauncherShellState
import com.riffle.core.domain.launcher.ShellDestination
import com.riffle.core.domain.launcher.cards.AdaptiveStageWindowLayout
import com.riffle.core.domain.launcher.dock.DockMotionTuning
import com.riffle.core.domain.launcher.dock.DockRing
import com.riffle.core.domain.launcher.dockpull.pullDirection
import com.riffle.core.domain.launcher.hints.Hint
import com.riffle.core.domain.launcher.hints.HintContext
import com.riffle.core.domain.launcher.home.DockPosition
import com.riffle.core.domain.launcher.home.HomeEditMode
import com.riffle.core.domain.launcher.home.HomeHandle
import com.riffle.core.domain.launcher.home.HomeHandleLayout
import com.riffle.core.domain.launcher.home.LauncherViewMode
import com.riffle.core.domain.launcher.home.ModeDockEdges
import com.riffle.core.domain.launcher.home.ModeSurface
import com.riffle.core.domain.launcher.home.dockEdgeFor
import com.riffle.core.domain.launcher.home.handleAxis
import com.riffle.core.domain.launcher.home.isHorizontalEdge
import com.riffle.core.domain.launcher.home.modeSurface
import com.riffle.core.domain.launcher.library.LibraryView
import com.riffle.core.domain.launcher.settings.AppsBehindCards
import com.riffle.core.domain.launcher.settings.EffectiveFeatures
import com.riffle.core.domain.launcher.settings.HomeMode
import com.riffle.core.domain.launcher.settings.LauncherFeature
import com.riffle.core.domain.launcher.settings.LayoutPosture
import com.riffle.core.domain.launcher.settings.PostureLayoutSettings
import com.riffle.core.domain.launcher.settings.effectiveFeatures
import com.riffle.core.domain.launcher.settings.forAppLibraryHome
import com.riffle.core.domain.launcher.settings.layoutPosture
import com.riffle.core.domain.launcher.settings.without
import com.riffle.core.domain.launcher.stream.OpenCardEvent
import com.riffle.core.domain.launcher.stream.StreamColumnRect
import com.riffle.core.domain.launcher.stream.StreamFocusTarget
import kotlinx.coroutines.delay

/**
 * Home and what stands on it (the Dock, the Stream, the Library). The Stream switch (and Simple mode) is applied
 * here: a Stream that is switched off is never handed on, so no press, live page, tile or hint is left to reach it.
 */
@Composable
fun HomeDestination(
    state: LauncherShellState,
    appIconLoader: AppIconLoader,
    widgetRenderers: LauncherWidgetRenderers = LauncherWidgetRenderers(),
    haptics: LauncherHaptics = NoopLauncherHaptics,
    adaptiveStageWindowLayout: AdaptiveStageWindowLayout? = null,
    /** The Stream (ADR 0003); with [streamShown] it replaces the Home surface and the Dock stays under it. */
    stream: StreamHost? = null,
    streamShown: Boolean = false,
    /**
     * The one-time Dock hints (ADR 0003, Amendment 12): what they have seen, and where this reports what the person
     * does. Null where the host shows no hints (a preview, a test).
     */
    hints: HintsHost? = LocalHintsHost.current,
    onAction: (LauncherShellAction) -> Unit,
) {
    val streamOn = state.launcherSettings.effectiveFeatures().stream
    HomeDestinationContent(
        state = state,
        appIconLoader = appIconLoader,
        widgetRenderers = widgetRenderers,
        haptics = haptics,
        adaptiveStageWindowLayout = adaptiveStageWindowLayout,
        stream = stream.takeIf { streamOn },
        streamShown = streamShown && streamOn,
        hints = hints,
        onAction = onAction,
    )
}

@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
private fun HomeDestinationContent(
    state: LauncherShellState,
    appIconLoader: AppIconLoader,
    widgetRenderers: LauncherWidgetRenderers = LauncherWidgetRenderers(),
    haptics: LauncherHaptics = NoopLauncherHaptics,
    adaptiveStageWindowLayout: AdaptiveStageWindowLayout? = null,
    /** The Stream (ADR 0003); with [streamShown] it replaces the Home surface and the Dock stays under it. */
    stream: StreamHost? = null,
    streamShown: Boolean = false,
    /**
     * The one-time Dock hints (ADR 0003, Amendment 12): what they have seen, and where this reports what the person
     * does. Null where the host shows no hints (a preview, a test).
     */
    hints: HintsHost? = LocalHintsHost.current,
    onAction: (LauncherShellAction) -> Unit,
) {
    // The feature switches (Simple mode applied): a feature that is off is not offered, so it has no entry point left.
    val features = state.launcherSettings.effectiveFeatures()
    val dockHost = rememberHomeDockHostState()
    val dockPull = rememberDockPullState()
    // The trampoline and the fan: the Dock's own motion between Home and the Stream (not on an expanded posture).
    val motion = rememberDockMotionState()
    // The adjustable motion (Settings > Motion): the springs, the press and the stack read it; defaults change nothing.
    val dockMotionSettings = state.launcherSettings.motion.dock
    val dockTuning = remember(dockMotionSettings) { dockMotionSettings.tuning() }
    SideEffect { motion.tuning = dockTuning }
    // The light ticks (a card landing, an icon passed while choosing) have their own switch on top of the strength.
    val tickHaptics = remember(haptics, dockMotionSettings.ticks) { haptics.withTicks(dockMotionSettings.ticks) }
    // Hold to choose: the selection while a press on the Dock is choosing.
    val choice = remember { DockChoiceState() }
    // "Connect Todoist" in the Tasks section: Settings > Stream > Tasks.
    val openTasksSettings = { onAction(LauncherShellAction.OpenSettingsPage(SettingsPage.STREAM_TASKS)) }
    // Unfolded, the Stream is the same contextual mode as folded, drawn as an upright column attached to the
    // Dock over a Home that stays in place (ADR 0003, Amendment 2): there is no split pane and no second layout.
    val deviceClass = state.homeLayoutSet.activeKey.deviceClass
    val unfolded = deviceClass.layoutPosture() == LayoutPosture.UNFOLDED
    val columnMode = stream != null && unfolded
    // Home stays on screen behind the Stream: always unfolded (beside the column), and folded when "Show apps behind
    // the cards" is on; its grid then fades under the stack cell by cell. Off folded, Home fades out as it always did.
    val homeBehind = columnMode || (stream != null && state.postureLayout().appPeekThrough)
    val plan = rememberHomeSurfacePlan(state)
    // Home's entrance: the Dock and the page handle fade in with a small rise from the Dock's own edge when Home
    // appears (a cold start, or Home coming back after it was hidden), never because a sheet came and went over it.
    val entrance = rememberHomeEntrance(plan.dockEdge, state.reducedMotion(), dockTuning)
    // A committed pull stands in for the shell's answer until the shell shows it, so the surfaces do not flicker back.
    val shownStream = rememberStreamShown(dockPull, streamShown)
    // Unfolded with the Stream out, the column stands where the handle does: the handle is not drawn then.
    val presentation = standardHomePresentation(state, widgetRenderers).copy(handleHidden = homeBehind && shownStream)
    // What the shell shows moving away from where the motion is heading (Home pressed, say) ends it where it is.
    LaunchedEffect(shownStream) { motion.syncShell(shownStream) }
    // The Library is a sheet over Home or the Stream; a committed pull to it stands in for the shell the same way.
    val shownLibrary = rememberLibraryShown(dockPull, state.destination.isLibrary)
    // Glance widgets on Home read the Stream's provider and gateway, and open the Stream the way the Dock does.
    val openStreamFromGlance by rememberUpdatedState<(StreamFocusTarget) -> Unit> { target ->
        openStream(
            stream,
            StreamSwitch(motion),
            target,
            shownStream,
            state.reducedMotion(),
        )
    }
    val glanceHost =
        remember(stream, state.installedApps, appIconLoader, state.reducedMotion()) {
            stream?.let { host ->
                GlanceHost(
                    stream = host,
                    installedApps = state.installedApps,
                    appIconLoader = appIconLoader,
                    reducedMotion = state.reducedMotion(),
                    openStream = { target -> openStreamFromGlance(target) },
                )
            }
        }
    // The dynamic side is the Stream's: live apps and now playing, and in the contextual mode a tile per page.
    val dockInterpreter =
        rememberDockDynamicSide(
            stream = stream,
            shown = shownStream,
            liveAppSlots = state.homeLayout.dock.liveAppSlots,
            installedApps = state.installedApps,
            deviceClass = state.homeLayoutSet.activeKey.deviceClass,
            onOpenStream = { target ->
                if (state.destination.isLibrary) {
                    // The Library is open: a tile or a live app leaves it for the Stream, no transition to animate.
                    target?.let { stream?.focus?.request(it) }
                    onAction(LauncherShellAction.OpenStream)
                } else {
                    openStream(
                        stream,
                        StreamSwitch(motion),
                        target,
                        shownStream,
                        state.reducedMotion(),
                    )
                }
            },
            onLaunchApp = { identity -> onAction(LauncherShellAction.LaunchApp(identity)) },
            modeInterpreter = HomeDockInterpreter(),
            appShortcuts = state.appShortcutsByApp,
            // The ring gives way to the selection's while choosing or sliding along the Dock (no tile recomposes).
            choosing = choice.choosing || choice.scrubbing,
            pinnedApps = state.homeLayout.visibleTo(state.installedApps).pinnedApps(),
            showLiveApps = features.dockLiveApps,
            closing = motion.isClosing,
        )
    val pull =
        rememberHomeDockPullBinding(
            state = state,
            dockEdge = plan.dockEdge,
            stream =
                StreamPullInputs(
                    available = stream != null,
                    shown = shownStream,
                    homeStays = homeBehind,
                    focus = stream?.focus,
                    // Pressing the Dock down and releasing toggles the Home and the contextual mode: from Home it opens
                    // the Stream on the page of the icon the press started on (else the last page), from the Stream it
                    // goes back to Home.
                    onPress = { entryKey ->
                        if (shownStream) {
                            // With a card open the press is the card's first: it closes and the Stream stays, the
                            // Dock springing back from its dip without the Stream leaving.
                            if (stream?.dock?.openCards?.closeByPress() == true) {
                                motion.revert()
                            } else {
                                StreamSwitch(motion).close(state.reducedMotion())
                            }
                        } else {
                            openStream(
                                stream,
                                StreamSwitch(motion),
                                entryKey?.let(::dockDynamicEntryTarget),
                                shownStream,
                                state.reducedMotion(),
                            )
                        }
                    },
                    // Choosing while the Stream is out: it stays and lands on the chosen page, as a tap on a tile does.
                    onSwitchPage = { entryKey -> dockInterpreter.onDynamicEntryDelegated(entryKey) },
                    // Sliding along the Dock: the Stream lands on each tile's page as the finger enters it (the same
                    // landing a tap makes; the latest request wins). Never the tap's "second tap opens the app".
                    scrubPages = { keys -> scrubPagesOf(stream?.dock, keys) },
                    onScrubTo = { entryKey ->
                        dockDynamicEntryTarget(entryKey)?.let { target -> stream?.focus?.request(target) }
                    },
                    // The press's accessible equivalents close an open card before they close the Stream.
                    openCard =
                        OpenCardPress(
                            isOpen = stream?.dock?.openCards?.state?.isOpen == true,
                            close = { stream?.dock?.openCards?.closeByPress() == true },
                        ),
                ),
            dockPull = dockPull,
            motion = motion,
            hostState = dockHost,
            choice = choice,
            haptics = tickHaptics,
            onAction = onAction,
        )

    // The dock draws from the same state the surfaces do; there is no longer a switch in flight between two of them.
    val dockHostState = plan.stateFor(plan.shownMode)
    val dockPresentation = standardHomePresentation(dockHostState, widgetRenderers)
    // Choosing from Home composes the Stream, unseen, so the Dock can draw a tile for each of its pages.
    val streamForTiles = pull.isChoosingFromHome && !shownStream
    val showStream = stream != null && (shownStream || pull.isTransitioning || streamForTiles)
    val cardOpen = stream?.dock?.openCards?.state?.isOpen == true
    val closeStream = { StreamSwitch(motion).close(state.reducedMotion()) }
    // Unfolded, Home stays under and beside the column whatever the Stream does.
    val showHome = homeBehind || !shownStream || pull.isTransitioning || pull.motionShowsHome
    val showLibrary = shownLibrary || pull.isLibraryTransitioning
    val searchOpenNow by rememberUpdatedState(state.destination == ShellDestination.SEARCH)
    val shownLibraryNow by rememberUpdatedState(shownLibrary)
    // Search is its own surface, opened from the Dock: it is the Library's destination but not its sheet.
    val searchOpen = state.destination == ShellDestination.SEARCH
    // Once the Library's sheet covers Home or the Stream they are invisible, so assistive technology skips them too.
    val covered = shownLibrary && !pull.isLibraryTransitioning
    // An app carried from the Library to Home: the Library has closed to the finger, and Home is what it is dropped on.
    val shownLibraryForHome = shownLibrary && !dockHost.libraryDragActive.value
    val coveredSemantics = if (covered) Modifier.clearAndSetSemantics {} else Modifier
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    // The Stream's column and the fade of Home's grid beneath it (see StreamColumn and GridFadeField). Folded, the same
    // rectangle stands for the stack when apps show behind the cards.
    // The Dock's body as it stands at rest: the column touches that edge, so a press's dip does not move it.
    val dockBodyNow = dockHost.bodyBounds.value
    val restDockBody = remember { mutableStateOf<Rect?>(null) }
    SideEffect { if (!motion.running) restDockBody.value = dockBodyNow }
    val column =
        rememberStreamColumnGeometry(
            columnMode = homeBehind,
            streamShown = shownStream,
            closing = motion.isClosing,
            openProgress = { stream?.dock?.openCards?.motion?.progress ?: 0f },
            peekThrough = state.postureLayout().appPeekThrough,
            around = state.postureLayout().appsBehind == AppsBehindCards.AROUND,
            cardRects = stream?.dock?.cardRects,
            reducedMotion = state.reducedMotion(),
            dockEdge = plan.dockEdge,
            dockExtent =
                dockHost.reservedExtentWithActions(
                    dockHostState.homeLayout.visibleTo(dockHostState.installedApps),
                    plan.dockEdge,
                ),
            insets = cardsPanelInsetPolicy(state).safeDrawingPanelInsets().asPaddingValues(),
            dockBounds = dockBodyNow,
            dockRestBounds = restDockBody.value ?: dockBodyNow,
            hinges =
                adaptiveStageWindowLayout?.separatingHinges.orEmpty().filter { it.isVertical }.map {
                    StreamColumnRect(
                        it.leftDp.toFloat(),
                        it.topDp.toFloat(),
                        it.rightDp.toFloat(),
                        it.bottomDp.toFloat(),
                    )
                },
            rootSize = rootSize,
            unfolded = unfolded,
            dockBodyLengthDp = dockHost.contextualLengthDp.value,
        )
    // The shared backdrop every liquid-glass surface on Home samples from (see `LiquidGlassBackdrop.kt`): installed
    // here, around this content specifically, since this is exactly the wallpaper-plus-surface subtree every glass
    // surface on Home floats above.
    CompositionLocalProvider(
        LocalGlanceHost provides glanceHost,
        LocalSummonRing provides state.launcherSettings.summon.forMenus(),
        LocalCardRects provides stream?.dock?.cardRects,
        LocalDockFan provides pull.fanSource,
        LocalLauncherHaptics provides tickHaptics,
        LocalDockMotionTuning provides dockTuning,
        LocalHomeEntrance provides entrance,
        LocalStreamViewButton provides features.streamViewButton,
    ) {
        // The hint on screen and the touches that end it (ADR 0003, Amendment 21): the press hint draws the Stream
        // handle while it stands, and any touch anywhere under the root puts a hint away.
        val hintStage = remember { HintStage() }
        val summonDock = features.summon && state.launcherSettings.summon.showsDock
        ProvideLiquidGlassBackdrop { backdropCapture ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .then(hintStage.observe())
                        .then(pull.rootModifier)
                        .onSizeChanged { size -> rootSize = size }
                        .then(backdropCapture),
            ) {
                // The one dock, outside the mode surface: composed at the same place whichever surface runs below
                // (#1205, Decision 2). Composed first so the mode's overlays cover it; the grid's own frame sits
                // beneath it (see HOME_CONTENT_Z_INDEX). The dock never moves with a pull: it is the handle.
                // Under Summon the Dock stands only docked and showing; floating, Summon's Favourites row holds it.
                if (!features.summon || summonDock) {
                    HomeDockHost(
                        layout = dockHostState.homeLayout,
                        installedApps = dockHostState.installedApps,
                        presentation = dockPresentation,
                        position = plan.dockEdge,
                        hostState = dockHost,
                        appIconLoader = appIconLoader,
                        onAction = onAction,
                        interpreter = dockInterpreter,
                        haptics = haptics,
                        dockModifier = pull.dockModifier,
                        dockDipDp = pull::dockDipDp,
                        choice = choice,
                        entrance = entrance,
                    )
                }
                // Home first, then the Stream over it: while the Dock's change runs both are composed, and the
                // Stream's cards rise out of the Dock over Home. Both stay direct siblings of the dock, so their zIndex
                // ranks them against it (see HOME_CONTENT_Z_INDEX) and the dock keeps the touches where they overlap.
                val homeContent: @Composable () -> Unit = {
                    CompositionLocalProvider(
                        LocalGridFade provides column.fade.takeIf { homeBehind },
                        LocalSummonImages provides (stream?.imageLoader ?: NoExpressionImageLoader),
                        LocalSummonCategorySymbols provides state.launcherSettings.summon.categorySymbols,
                        LocalSummonIconShape provides state.launcherSettings.icons.shape,
                    ) {
                        key(plan.currentMode, features.homeMode, features.summon) {
                            if (features.summon) {
                                SummonHome(
                                    windowLayout = adaptiveStageWindowLayout,
                                    onDropTarget = { dockHost.externalDrag = it },
                                    state = plan.stateFor(plan.currentMode),
                                    features = features,
                                    appIconLoader = appIconLoader,
                                    haptics = haptics,
                                    widgetRenderers = widgetRenderers,
                                    onAction = onAction,
                                    modifier =
                                        Modifier
                                            .zIndex(HOME_CONTENT_Z_INDEX)
                                            .then(pull.homeModifier(libraryShown = shownLibraryForHome))
                                            .then(coveredSemantics)
                                            .then(
                                                if (summonDock) {
                                                    // Summon keeps clear of the Dock, which keeps its own touches.
                                                    Modifier.dockInteractionPadding(
                                                        plan.dockEdge,
                                                        dockHost.reservedExtent(
                                                            dockHostState.homeLayout,
                                                            plan.dockEdge,
                                                        ),
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                )
                            } else if (features.homeMode == HomeMode.AppLibrary) {
                                AppLibraryHome(
                                    state = plan.stateFor(plan.currentMode),
                                    features = features,
                                    dockHost = dockHost,
                                    dockPosition = plan.edges.edgeFor(plan.currentMode.modeSurface),
                                    surfaceModifier =
                                        pull.homeModifier(libraryShown = shownLibraryForHome).then(coveredSemantics),
                                    handleHidden = presentation.handleHidden,
                                    appIconLoader = appIconLoader,
                                    haptics = haptics,
                                    onAction = onAction,
                                )
                            } else {
                                ModeSurfaceContent(
                                    state = plan.stateFor(plan.currentMode),
                                    dockEdge = plan.edges.edgeFor(plan.currentMode.modeSurface),
                                    surfaceModifier =
                                        pull.homeModifier(libraryShown = shownLibraryForHome).then(coveredSemantics),
                                    dockHost = dockHost,
                                    presentation = presentation,
                                    appIconLoader = appIconLoader,
                                    widgetRenderers = widgetRenderers,
                                    haptics = haptics,
                                    onAction = onAction,
                                )
                            }
                        }
                    }
                }
                if (showHome) {
                    // Home takes no input while it is drawn at nothing or covered by search or the Library: the gate
                    // is a full-size sibling over it that swallows every touch.
                    // Unfolded with the Stream out, a tap on Home's empty room (not an app, a folder or a widget)
                    // closes the Stream; the apps beside the column stay live.
                    val emptyTapClosesStream = columnMode && shownStream && !cardOpen
                    val latestCloseStream by rememberUpdatedState(closeStream)
                    val emptyTap: (() -> Unit)? =
                        if (emptyTapClosesStream) remember { { latestCloseStream() } } else null
                    Box(modifier = Modifier.fillMaxSize().zIndex(HOME_CONTENT_Z_INDEX)) {
                        CompositionLocalProvider(LocalHomeEmptyTap provides emptyTap) { homeContent() }
                        HomeInputGate(blocked = { searchOpenNow || pull.homeInputBlocked(shownLibraryNow) })
                    }
                    // A card open: a tap anywhere outside it closes it and does nothing else (the app grid, the room
                    // beside the column, the wallpaper). Under the Stream and the Dock in the draw order, over Home.
                    if (cardOpen && stream != null) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .zIndex(HOME_CONTENT_Z_INDEX)
                                    .testTag(OPEN_CARD_SCRIM_TEST_TAG)
                                    .clearAndSetSemantics {}
                                    .pointerInput(Unit) {
                                        detectTapGestures { stream.dock.openCards.dispatch(OpenCardEvent.CloseByTap) }
                                    },
                        )
                    }
                }
                if (showStream && stream != null) {
                    val streamSurfaceModifier =
                        pull.streamModifier(libraryShown = shownLibrary)
                            .then(if (streamForTiles) Modifier.clearAndSetSemantics {} else coveredSemantics)
                    if (columnMode) {
                        // Unfolded: the same Stream, in a column attached to the Dock, over the Home that stays.
                        StreamColumnSurface(
                            stream = stream,
                            state = dockHostState,
                            bounds = column.bounds,
                            restBounds = column.restBounds,
                            onCloseStream = closeStream,
                            appIconLoader = appIconLoader,
                            onConnectTasks = openTasksSettings,
                            quickActionsInDock = plan.dockEdge.isHorizontalEdge,
                            modifier = streamSurfaceModifier,
                        )
                    } else {
                        StreamHomeSurface(
                            stream = stream,
                            state = dockHostState,
                            dockHost = dockHost,
                            dockPosition = plan.dockEdge,
                            appIconLoader = appIconLoader,
                            onConnectTasks = openTasksSettings,
                            onCloseStream = closeStream,
                            modifier = streamSurfaceModifier,
                        )
                    }
                }
                if (showLibrary) {
                    LibraryHomeSurface(
                        search = searchOpen,
                        // Unfolded, search stands in the Stream column's own rectangle (against the Dock's inner edge).
                        searchColumn = if (unfolded && rootSize != IntSize.Zero) column.restBounds else null,
                        stream = stream,
                        tuning = dockTuning,
                        state = dockHostState,
                        dockHost = dockHost,
                        dockPosition = plan.dockEdge,
                        appIconLoader = appIconLoader,
                        haptics = haptics,
                        pull = pull,
                        onAction = onAction,
                    )
                }
                // The Stream handle: off unless Settings > Dock turns it on; drawn once while the press hint stands.
                val handleClearance =
                    if (plan.dockEdge == DockPosition.BOTTOM) {
                        val layout = state.postureLayout()
                        HomeHandleLayout.reservedDp(
                            DockPosition.BOTTOM,
                            layout.pageScroll.handleAxis,
                            state.homeLayout.pages.size,
                            layout.showsDots && HomeHandle.showsDots(state.homeLayout.pages.size),
                        ).dp
                    } else {
                        0.dp
                    }
                DockStreamHandleLayer(
                    enabled = {
                        (features.dockStreamHandle || hintStage.hint == Hint.DOCK_PRESS) && stream != null &&
                            !shownStream && !showLibrary
                    },
                    busy = {
                        motion.running || choice.choosing || choice.scrubbing || dockPull.running ||
                            dockHost.isHomeDragInProgress.value || dockHost.isWidgetDragInProgress.value
                    },
                    dockBounds = { dockHost.bounds.value },
                    pull = plan.dockEdge.pullDirection,
                    libraryAvailable = features.library,
                    actions =
                        StreamHandleActions(
                            onOpenStream = {
                                openStream(stream, StreamSwitch(motion), null, shownStream, state.reducedMotion())
                            },
                            onOpenLibrary = { onAction(LauncherShellAction.OpenAppDrawer) },
                            onHide = {
                                onAction(
                                    LauncherShellAction.SetFeatureEnabled(LauncherFeature.DOCK_STREAM_HANDLE, false),
                                )
                            },
                        ),
                )
                // The Dock hints: at most one at a time, each shown once and gone by itself (ADR 0003, Amendment 21).
                DockHintLayer(
                    hints = hints,
                    legacyPressSeen = state.launcherSettings.hints.dockPressSeen,
                    stage = hintStage,
                    facts =
                        HintContext(
                            simpleMode = features.simpleMode,
                            streamAvailable = stream != null,
                            streamShown = shownStream,
                            libraryAvailable = features.library,
                            libraryShown = showLibrary,
                            dockHasItems = state.homeLayout.dock.items.isNotEmpty(),
                        ),
                    live =
                        HintLiveInputs(
                            dragging = { dockHost.isHomeDragInProgress.value || dockHost.isWidgetDragInProgress.value },
                            dockBusy = {
                                motion.running || choice.choosing || choice.scrubbing || dockPull.running
                            },
                            stackCount = { stream?.dock?.pages?.size ?: 0 },
                        ),
                    // The Home handle stands just above a bottom Dock; the hint sits above the handle.
                    placement = HintPlacement(dockHost.bounds.value, plan.dockEdge.pullDirection, handleClearance),
                )
                DockHintEvents(
                    hints = hints,
                    atHome = state.destination == ShellDestination.HOME,
                    streamShown = shownStream,
                    libraryShown = shownLibrary,
                    dockPull = dockPull,
                    choice = choice,
                )
            }
        }
    }
}

/**
 * Home's input gate: while [blocked] it covers Home with a node that takes every touch (a tap, a press, a drag, a page
 * swipe or a Home swipe all stop here), so a Home that is hidden under search or the Library, or drawn at nothing,
 * cannot open a menu or launch an app. Over it, the surface that covers Home (search's room, the Library's sheet) and
 * the Dock keep their own touches.
 */
@Composable
private fun HomeInputGate(blocked: () -> Boolean) {
    val isBlocked by remember { derivedStateOf(blocked) }
    if (isBlocked) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .zIndex(HOME_INPUT_GATE_Z_INDEX)
                    .testTag(HOME_INPUT_GATE_TEST_TAG)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { change -> change.consume() }
                            }
                        }
                    },
        )
    }
}

private const val HOME_INPUT_GATE_Z_INDEX = 1f

/** The Library's scrim: the room around the sheet, which a tap closes and a long-press opens its menu from. */
internal const val LIBRARY_SCRIM_TEST_TAG = "library-scrim"

/** The test tag of the scrim that takes a tap outside an open card. */
internal const val OPEN_CARD_SCRIM_TEST_TAG = "open-card-scrim"
internal const val HOME_INPUT_GATE_TEST_TAG = "home-input-gate"

private fun LauncherShellState.reducedMotion(): Boolean = launcherSettings.motion.reducedMotion

/** How the Stream is opened and closed from outside a gesture's own release: the Dock's trampoline. */
private class StreamSwitch(
    private val motion: DockMotionState,
) {
    /** Whether a closing is already under way, so a request to open takes it back. */
    val closing: Boolean get() = motion.isClosing

    fun open(reducedMotion: Boolean) = motion.run(open = true, reducedMotion = reducedMotion, shown = false)

    fun close(reducedMotion: Boolean) = motion.run(open = false, reducedMotion = reducedMotion, shown = true)
}

/**
 * Opens the Stream from a Dock entry: records where it should land, then, when it is not showing (or is on its way
 * out), runs the Dock's change to it. When it already shows, only the landing moves.
 */
private fun openStream(
    stream: StreamHost?,
    switch: StreamSwitch,
    target: StreamFocusTarget?,
    shown: Boolean,
    reducedMotion: Boolean,
) {
    if (stream == null) return
    target?.let(stream.focus::request)
    if (!shown || switch.closing) switch.open(reducedMotion)
}

/**
 * Whether the Stream shows, counting a committed pull that the shell has not shown yet. The stand-in clears the moment
 * the shell agrees (or answers with anything else) and after a timeout, so a refused switch cannot stick.
 */
@Composable
private fun rememberStreamShown(
    dockPull: DockPullState,
    shellShown: Boolean,
): Boolean {
    val pending = dockPull.pendingStreamShown
    if (pending != null && pending == shellShown) {
        SideEffect { dockPull.pendingStreamShown = null }
    }
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(DOCK_PULL_PENDING_TIMEOUT_MILLIS)
            dockPull.pendingStreamShown = null
        }
    }
    return pending ?: shellShown
}

/**
 * Whether the Library shows, counting a committed pull to it that the shell has not shown yet. The stand-in clears the
 * moment the shell agrees and after a timeout, so a refused switch cannot stick.
 */
@Composable
private fun rememberLibraryShown(
    dockPull: DockPullState,
    shellShown: Boolean,
): Boolean {
    val pending = dockPull.pendingLibraryShown
    if (pending && shellShown) {
        SideEffect { dockPull.pendingLibraryShown = false }
    }
    LaunchedEffect(pending) {
        if (pending) {
            delay(DOCK_PULL_PENDING_TIMEOUT_MILLIS)
            dockPull.pendingLibraryShown = false
        }
    }
    return pending || shellShown
}

/**
 * The Library (ADR 0003) over the Dock's room, as the Stream is: laid out inside what the Dock reserves on its edge,
 * under the Dock in the draw order so the Dock stays tappable, and inside the system bar insets (the keyboard's too, so
 * the field stays visible while typing). Launching an app from it closes it.
 */
@Composable
@Suppress("LongMethod")
private fun LibraryHomeSurface(
    search: Boolean,
    searchColumn: (() -> StreamColumnRect?)?,
    stream: StreamHost?,
    tuning: DockMotionTuning,
    state: LauncherShellState,
    dockHost: HomeDockHostState,
    dockPosition: DockPosition,
    appIconLoader: AppIconLoader,
    haptics: LauncherHaptics,
    pull: HomeDockPullBinding,
    onAction: (LauncherShellAction) -> Unit,
) {
    val visibleLayout = state.homeLayout.visibleTo(state.installedApps)
    val dockExtent = dockHost.reservedExtent(visibleLayout, dockPosition)
    val insets = cardsPanelInsetPolicy(state).safeDrawingPanelInsets().asPaddingValues()
    val libraryState = remember(state) { state.libraryState() }
    val latestOnAction = rememberUpdatedState(onAction)
    DisposableEffect(dockHost) { onDispose { dockHost.libraryDragActive.value = false } }
    val close: () -> Unit = {
        latestOnAction.value(
            if (libraryState.overStream) LauncherShellAction.OpenStream else LauncherShellAction.OpenHome,
        )
    }
    val context =
        AppListContext(
            homeLayout = state.homeLayout,
            overlayDock = state.launcherSettings.overlayDock,
            notificationGroupsByApp = state.notificationGroupsByApp,
            appShortcutsByApp = state.appShortcutsByApp,
            appIconLoader = appIconLoader,
            haptics = haptics,
            onAction = { action ->
                latestOnAction.value(action)
                if (action.closesLibrary()) close()
            },
            summon = state.launcherSettings.summon.takeIf { state.launcherSettings.effectiveFeatures().summon },
            // A held app can be carried to Home (not while the Library is over the Stream: no Home is showing).
            homeDrag =
                if (libraryState.overStream) {
                    null
                } else {
                    LibraryHomeDrag(
                        externalDrag = { dockHost.externalDrag },
                        active = dockHost.libraryDragActive,
                        onFinished = close,
                        slopDp = state.launcherSettings.home.dragTuning.coerced().libraryDragSlopDp,
                    )
                },
        )
    if (search) {
        // Search rises from the Dock (the handle above it, or the Dock's own action), field on the Dock's edge. Its
        // press catcher covers the whole window; the panel keeps clear of the Dock's room and the insets itself.
        val ltr = LayoutDirection.Ltr

        fun extra(edge: DockPosition): Dp = if (dockPosition == edge) dockExtent else 0.dp
        val room =
            PaddingValues.Absolute(
                left = insets.calculateLeftPadding(ltr) + extra(DockPosition.LEFT),
                top = insets.calculateTopPadding() + extra(DockPosition.TOP),
                right = insets.calculateRightPadding(ltr) + extra(DockPosition.RIGHT),
                bottom = insets.calculateBottomPadding() + extra(DockPosition.BOTTOM),
            )
        Box(modifier = Modifier.fillMaxSize().zIndex(HOME_CONTENT_Z_INDEX)) {
            DockSearchSurface(
                state = libraryState,
                context = context,
                reducedMotion = state.reducedMotion(),
                direction = dockPosition.pullDirection,
                tuning = tuning,
                onClose = close,
                contentPadding = room,
                column = searchColumn,
                stream = stream,
            )
        }
        return
    }
    // The Library's one "Show as" menu: the sheet's own space opens it, and so does the margin around the sheet.
    val showAs = remember { PressMenuState() }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .zIndex(HOME_CONTENT_Z_INDEX)
                // Carrying an app to Home, the Library has closed: it stays composed (it holds the finger) and draws
                // nothing. Read in the draw phase.
                .graphicsLayer { alpha = if (dockHost.libraryDragActive.value) 0f else 1f },
    ) {
        // The room around the sheet belongs to it, all the way to the edges of the window (under the system bars and
        // beside the Dock's own room too): a tap there closes the Library instead of reaching what is under, and a
        // long-press there is the sheet's menu.
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .testTag(LIBRARY_SCRIM_TEST_TAG)
                    .pressMenu(
                        state = showAs,
                        haptics = haptics,
                        longClickLabel = stringResource(R.string.library_header_long_press_label),
                        onTap = close,
                        onClickLabel = stringResource(R.string.library_close_action),
                    ),
        )
        Box(modifier = Modifier.fillMaxSize().dockInteractionPadding(dockPosition, dockExtent)) {
            LibrarySheet(
                // The paged View has no sheet to inset: its grid starts where Home's does.
                modifier =
                    if (libraryState.view == LibraryView.Paged) {
                        Modifier.padding(insets)
                    } else {
                        Modifier.padding(insets).padding(RiffleSpacing.s)
                    },
                state = libraryState,
                context = context,
                reducedMotion = state.reducedMotion(),
                direction = dockPosition.pullDirection,
                awayFraction = pull::libraryAwayFraction,
                onClose = close,
                dockEdge = dockPosition,
                menu = showAs,
            )
        }
    }
}

/**
 * Home in Simple mode: the paged Library View in Home's place, laid out as Home is (inside what the Dock reserves,
 * under it in the draw order, inside the system bar insets). The arranged Home is untouched and comes back when Simple
 * mode is turned off. (A stored app-library Home mode shows it too until the one-time migration to an arranged Home has
 * run, see `AppLibraryHomeMigration`.) Home's gestures still work, except the ones that act on the placed pages.
 * Long-pressing the empty space offers Settings.
 */
@Composable
private fun AppLibraryHome(
    state: LauncherShellState,
    features: EffectiveFeatures,
    dockHost: HomeDockHostState,
    dockPosition: DockPosition,
    surfaceModifier: Modifier,
    handleHidden: Boolean,
    appIconLoader: AppIconLoader,
    haptics: LauncherHaptics,
    onAction: (LauncherShellAction) -> Unit,
) {
    val visibleLayout = state.homeLayout.visibleTo(state.installedApps)
    val dockExtent = dockHost.reservedExtent(visibleLayout, dockPosition)
    // Home ignores the keyboard: the system bars and the cutout only.
    val insets = cardsPanelInsetPolicy(state).contentInsets().asPaddingValues()
    val libraryState = remember(state) { state.libraryState() }
    val latestOnAction = rememberUpdatedState(onAction)
    val context =
        AppListContext(
            homeLayout = state.homeLayout,
            overlayDock = state.launcherSettings.overlayDock,
            notificationGroupsByApp = state.notificationGroupsByApp,
            appShortcutsByApp = state.appShortcutsByApp,
            appIconLoader = appIconLoader,
            haptics = haptics,
            onAction = { action -> latestOnAction.value(action) },
            summon = state.launcherSettings.summon.takeIf { state.launcherSettings.effectiveFeatures().summon },
        )
    val settingsLabel = stringResource(R.string.home_mode_settings)
    val actions =
        listOf(
            CustomAccessibilityAction(settingsLabel) {
                onAction(LauncherShellAction.OpenSettings)
                true
            },
        )
    // The view lays out inside the system bars and the Dock's reserve, like Home's grid; its empty-space handler (the
    // menu) covers the whole window, under them too.
    val ltr = LayoutDirection.Ltr

    fun room(edge: DockPosition): Dp = if (dockPosition == edge) dockExtent else 0.dp
    val contentPadding =
        PaddingValues.Absolute(
            left = insets.calculateLeftPadding(ltr) + room(DockPosition.LEFT),
            top = insets.calculateTopPadding() + room(DockPosition.TOP),
            right = insets.calculateRightPadding(ltr) + room(DockPosition.RIGHT),
            bottom = insets.calculateBottomPadding() + room(DockPosition.BOTTOM),
        )
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .zIndex(HOME_CONTENT_Z_INDEX)
                .then(surfaceModifier)
                .homeGestureInput(
                    enabled = state.homeLayout.editMode == HomeEditMode.Browsing,
                    settings =
                        state.launcherSettings.gestures.homeGestures.without(features).forAppLibraryHome(),
                    onAction = onAction,
                ),
    ) {
        LibraryPagedView(
            state = libraryState,
            context = context,
            reducedMotion = state.reducedMotion(),
            onOpenSearch = { onAction(LauncherShellAction.OpenSearch) },
            backgroundActions = actions,
            dockEdge = dockPosition,
            handleHidden = handleHidden,
            contentPadding = contentPadding,
        ) { dismiss ->
            DropdownMenuItem(
                text = { Text(settingsLabel) },
                onClick = {
                    dismiss()
                    onAction(LauncherShellAction.OpenSettings)
                },
            )
        }
    }
}

/** What launching does to the Library: starting an app, a shortcut or a web search closes it. */
private fun LauncherShellAction.closesLibrary(): Boolean =
    this is LauncherShellAction.LaunchApp ||
        this is LauncherShellAction.LaunchAppShortcut ||
        this is LauncherShellAction.SearchWeb

/**
 * The Stream over the Dock's room: laid out inside what the Dock reserves on its edge (as the Cards stage is),
 * under the
 * Dock in the draw order so the Dock stays tappable. Content scrolls inside the system bar insets.
 */
@Composable
private fun StreamHomeSurface(
    stream: StreamHost,
    state: LauncherShellState,
    dockHost: HomeDockHostState,
    dockPosition: DockPosition,
    appIconLoader: AppIconLoader,
    onConnectTasks: () -> Unit,
    onCloseStream: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleLayout = state.homeLayout.visibleTo(state.installedApps)
    val dockExtent = dockHost.reservedExtentWithActions(visibleLayout, dockPosition)
    val insets = cardsPanelInsetPolicy(state).safeDrawingPanelInsets().asPaddingValues()
    // The stack lays out inside the system bars and the Dock's reserve, but its empty room (a tap closes, a long-press
    // is the page's options) is the whole window: the surface is not inset, its content is.
    val ltr = LayoutDirection.Ltr

    fun room(edge: DockPosition): Dp = if (dockPosition == edge) dockExtent else 0.dp
    val contentPadding =
        PaddingValues.Absolute(
            left = insets.calculateLeftPadding(ltr) + room(DockPosition.LEFT),
            top = insets.calculateTopPadding() + room(DockPosition.TOP),
            right = insets.calculateRightPadding(ltr) + room(DockPosition.RIGHT),
            bottom = insets.calculateBottomPadding() + room(DockPosition.BOTTOM),
        )
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .zIndex(HOME_CONTENT_Z_INDEX)
                .then(modifier),
    ) {
        StreamDestination(
            host = stream,
            deviceClass = state.homeLayoutSet.activeKey.deviceClass,
            installedApps = state.installedApps,
            appIconLoader = appIconLoader,
            reducedMotion = state.launcherSettings.motion.reducedMotion,
            contentPadding = contentPadding,
            liveAppSlots = state.homeLayout.dock.liveAppSlots,
            onConnectTasks = onConnectTasks,
            pinnedApps = visibleLayout.pinnedApps(),
            appShortcuts = state.appShortcutsByApp,
            launcherRole = state.homeRoleStatus != HomeRoleStatus.NOT_DEFAULT_HOME,
            streamSettings = state.launcherSettings.stream,
            dockCanHoldActions = dockPosition.isHorizontalEdge,
            quickActionsInDock = dockPosition.isHorizontalEdge,
            // A tap on the stack's empty room closes the Stream (folded, a tap on a card or a control is theirs).
            onEmptyTap = onCloseStream,
        )
    }
}

@Composable
private fun ModeSurfaceContent(
    state: LauncherShellState,
    dockEdge: DockPosition,
    surfaceModifier: Modifier,
    dockHost: HomeDockHostState,
    presentation: StandardHomePresentation,
    appIconLoader: AppIconLoader,
    widgetRenderers: LauncherWidgetRenderers,
    haptics: LauncherHaptics,
    onAction: (LauncherShellAction) -> Unit,
) {
    StandardHome(
        layout = state.homeLayout,
        installedApps = state.installedApps,
        interactions = StandardHomeInteractions(haptics = haptics),
        presentation = presentation,
        appIconLoader = appIconLoader,
        widgetPreviewImageLoader = widgetRenderers.previewImageLoader,
        deviceClass = state.settingsLayoutDeviceClass,
        dockHost = dockHost,
        dockEdge = dockEdge,
        surfaceModifier = surfaceModifier,
        onAction = onAction,
    )
}

/** What [HomeDestination] composes for one shell state: the shell's mode, and the edge its dock stands on. */
private class HomeSurfacePlan(
    val currentMode: LauncherViewMode,
    /** Each surface's dock edge: Home's is the shared dock's, Library's its own (ModeDockEdges.kt). */
    val edges: ModeDockEdges,
    private val state: LauncherShellState,
) {
    val shownMode: LauncherViewMode get() = currentMode

    /** The edge the dock stands on: the shown surface's. */
    val dockEdge: DockPosition get() = edges.edgeFor(currentMode.modeSurface)

    /** The shell state [mode]'s surface draws from. */
    @Suppress("UnusedParameter")
    fun stateFor(mode: LauncherViewMode): LauncherShellState = state
}

@Composable
private fun rememberHomeSurfacePlan(state: LauncherShellState): HomeSurfacePlan {
    val deviceClass = state.homeLayoutSet.activeKey.deviceClass
    val edges =
        ModeDockEdges(
            // Home's edge is the shared dock's: the user's configured edge if any, else the device class's template
            // default, exactly as every mode read it before the edge was per mode.
            home =
                resolveDockPosition(
                    state.homeLayout.dock.position,
                    state.settingsLayoutDeviceClass.templateDockPosition,
                ),
            library = state.homeLayoutSet.dockEdgeFor(deviceClass, ModeSurface.LIBRARY),
        )
    return HomeSurfacePlan(currentMode = state.homeLayout.viewMode, edges = edges, state = state)
}

/**
 * Keeps the stage clear of the shared dock [HomeDockHost] draws over it, on
 * whichever physical edge the dock sits on -- an absolute edge, so this uses [absolutePadding]
 * rather than [Modifier.padding]'s start/end, which would mirror in RTL.
 */
private fun Modifier.dockInteractionPadding(
    position: DockPosition,
    extent: Dp,
): Modifier =
    when (position) {
        DockPosition.TOP -> absolutePadding(top = extent)
        DockPosition.BOTTOM -> absolutePadding(bottom = extent)
        DockPosition.LEFT -> absolutePadding(left = extent)
        DockPosition.RIGHT -> absolutePadding(right = extent)
    }

/** What the home grid and the shared dock both render from, whichever mode is showing. */
private fun standardHomePresentation(
    state: LauncherShellState,
    widgetRenderers: LauncherWidgetRenderers,
): StandardHomePresentation =
    StandardHomePresentation(
        notificationGroupsByApp = state.notificationGroupsByApp,
        notificationAccessStatus = state.notificationAccessStatus,
        installedApps = state.installedApps,
        appShortcutsByApp = state.appShortcutsByApp,
        homeGestures = state.launcherSettings.gestures.homeGestures.without(state.launcherSettings.effectiveFeatures()),
        reducedMotion = state.launcherSettings.motion.reducedMotion,
        motionPerformanceTargetFps = state.launcherSettings.motion.performanceTargetFps,
        widgetViewFactory = widgetRenderers.viewFactory,
        widgetPicker =
            StandardHomeWidgetPickerState(
                providers = state.installedWidgetProviders,
                profileContentVisibility = state.profileContentVisibility,
                catalogStatus = state.widgetProviderCatalogStatus,
                isOpen = state.isWidgetPickerOpen,
                isTargetingDockPanel = state.isWidgetPickerTargetingDockPanel,
                stackItemId = state.widgetPickerStackItemId,
                stackEditorItemId = state.widgetStackEditorItemId,
                stackRemovalItemId = state.widgetStackRemovalItemId,
            ),
        homeInsetPolicy = homeInsetPolicy(state.launcherSettings.appearance),
        layout = state.postureLayout(),
        libraryEnabled = state.launcherSettings.effectiveFeatures().library,
        dragTuning = state.launcherSettings.home.dragTuning,
    )

/** The layout of the posture the device is being held in (ADR 0003, Amendment 2). */
internal fun LauncherShellState.postureLayout(): PostureLayoutSettings =
    launcherSettings.layout.forDeviceClass(homeLayoutSet.activeKey.deviceClass)

internal fun cardsPanelInsetPolicy(state: LauncherShellState): HomeInsetPolicy {
    return homeInsetPolicy(state.launcherSettings.appearance)
}

/** How long a committed switch stands in for the shell's answer before giving up on it. */
private const val DOCK_PULL_PENDING_TIMEOUT_MILLIS = 2_000L

/**
 * What a slide along the Dock may land on: the entries that stand for a page the Stream lists (a pair, or a pinned app
 * with no page, stands for none and is passed over), and the one of the page in front (ringed).
 */
internal fun scrubPagesOf(
    link: StreamDockLink?,
    entryKeys: Collection<String>,
): DockChoiceState.DockScrubPages {
    val pages = link?.pages.orEmpty()
    val selectable = pages.mapNotNull { page -> DockRing.entryKeyFor(page, entryKeys) }.toSet()
    val ringed = DockRing.entryKeyFor(pages.firstOrNull { page -> page.key == link?.currentKey }, entryKeys)
    return DockChoiceState.DockScrubPages(selectable, ringed)
}
