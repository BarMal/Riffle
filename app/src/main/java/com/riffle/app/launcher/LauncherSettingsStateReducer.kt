package com.riffle.app.launcher

import com.riffle.app.launcher.rss.FeedArticleCacheRepository
import com.riffle.app.launcher.rss.NoopFeedArticleCacheRepository
import com.riffle.core.domain.launcher.LauncherShellState
import com.riffle.core.domain.launcher.ShellDestination
import com.riffle.core.domain.launcher.apps.AppVisibilityRepository
import com.riffle.core.domain.launcher.home.HomeArrangement
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.HomeLayoutRepository
import com.riffle.core.domain.launcher.settings.HintSettings
import com.riffle.core.domain.launcher.settings.LauncherSettingsRepository
import com.riffle.core.domain.launcher.settings.LayoutSettings
import com.riffle.core.domain.launcher.settings.SettingsReset
import com.riffle.core.domain.launcher.settings.StreamSettings
import com.riffle.core.domain.launcher.settings.coerced
import com.riffle.core.domain.launcher.settings.with
import com.riffle.core.domain.launcher.settings.withReducedTransparency
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.summonSeedApps
import com.riffle.core.domain.launcher.summon.withHomeFoldersCopied
import com.riffle.core.domain.launcher.summon.withSlotIn
import com.riffle.core.domain.launcher.summon.withSlotInsertedIn

internal class LauncherSettingsStateReducer(
    private val homeLayoutRepository: HomeLayoutRepository,
    private val launcherSettingsRepository: LauncherSettingsRepository,
    private val appVisibilityRepository: AppVisibilityRepository,
    private val feedArticleCacheRepository: FeedArticleCacheRepository = NoopFeedArticleCacheRepository,
) {
    fun reduce(
        state: LauncherShellState,
        action: LauncherShellAction,
    ): LauncherShellState =
        when (val route = action.launcherSettingsActionRoute()) {
            is LauncherSettingsActionRoute.SettingsState ->
                if (route.action.isIconSettingsAction) {
                    state.withIconSettingsAction(route.action, launcherSettingsRepository)
                } else {
                    reduceSettingsStateAction(state, route.action)
                }
            else -> state
        }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private fun reduceSettingsStateAction(
        state: LauncherShellState,
        action: LauncherShellAction,
    ): LauncherShellState =
        if (action.isAppearanceSettingsAction) {
            state.withAppearanceSettingsAction(
                action = action,
                launcherSettingsRepository = launcherSettingsRepository,
            )
        } else {
            state.withAppDrawerSettingsAction(action, launcherSettingsRepository) ?: when (action) {
                is LauncherShellAction.SelectHomeSwipeGestureAction ->
                    state.withHomeSwipeGestureAction(action.direction, action.action, launcherSettingsRepository)

                is LauncherShellAction.SelectHomeGestureAction ->
                    state.withHomeGestureAction(
                        action.gesture,
                        action.action,
                        action.launchTarget,
                        launcherSettingsRepository,
                    )

                LauncherShellAction.ResetHomeSwipeGestureActions ->
                    state.withDefaultHomeSwipes(
                        repo = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectHapticFeedbackStrength ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                haptics =
                                    state.launcherSettings.haptics.copy(
                                        feedbackStrength = action.strength,
                                    ),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectReducedMotionPreference,
                is LauncherShellAction.SelectMotionPerformanceTargetFps,
                ->
                    state.withMotionSettingsAction(
                        action = action,
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectReducedTransparency ->
                    state.withLauncherSettings(
                        settings = state.launcherSettings.withReducedTransparency(action.reduced),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectLiquidGlassSpotlightFlow ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                liquidGlass =
                                    state.launcherSettings.liquidGlass
                                        .copy(spotlightFlowMillis = action.millis)
                                        .coerced(),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectReturnBehavior ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                home = state.launcherSettings.home.copy(returnBehavior = action.behavior),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetScreenContentProtection ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                privacy = state.launcherSettings.privacy.copy(protectScreenContent = action.enabled),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectPairsMode ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                stream = state.launcherSettings.stream.copy(showPairs = action.mode),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectSearchResultPresentation ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                search = state.launcherSettings.search.copy(resultPresentation = action.presentation),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetSearchSettings ->
                    state.withLauncherSettings(
                        settings = state.launcherSettings.copy(search = action.settings),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectStreamCardTint ->
                    state.withStreamSettings(launcherSettingsRepository) { it.copy(cardTintPercent = action.percent) }

                is LauncherShellAction.SetStreamCardTopGlow ->
                    state.withStreamSettings(launcherSettingsRepository) { it.copy(cardTopGlow = action.enabled) }

                is LauncherShellAction.SelectOpenCardPlacement ->
                    state.withStreamSettings(launcherSettingsRepository) {
                        it.copy(openCardPlacement = action.placement)
                    }

                is LauncherShellAction.SelectCardActionsPlacement ->
                    state.withStreamSettings(launcherSettingsRepository) {
                        it.copy(cardActionsPlacement = action.placement)
                    }

                is LauncherShellAction.SetDockMotion ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                motion = state.launcherSettings.motion.copy(dock = action.settings.coerced()),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetPairRecipe ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                diagnostics = state.launcherSettings.diagnostics.copy(pairRecipe = action.recipe),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                LauncherShellAction.RevealDeveloperOptions ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                diagnostics =
                                    state.launcherSettings.diagnostics.copy(developerOptionsRevealed = true),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetDeveloperOptions ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                diagnostics =
                                    state.launcherSettings.diagnostics.copy(
                                        developerOptionsRevealed = true,
                                        developerOptions = action.enabled,
                                    ),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetDragTuning ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                home = state.launcherSettings.home.copy(dragTuning = action.tuning.coerced()),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetAddNewApps ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                home = state.launcherSettings.home.copy(addNewApps = action.enabled),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                LauncherShellAction.ResetSettings ->
                    state.withLauncherSettings(
                        settings = SettingsReset.reset(state.launcherSettings),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.RestoreSettings ->
                    state.withLauncherSettings(
                        settings = action.before,
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                LauncherShellAction.AddAllAppsToHome ->
                    HomeArrangement.addAll(state.bulkEditLayout, state.installedApps)
                        .takeIf { it.added > 0 }
                        ?.let { state.withBulkEditLayout(it.layout, homeLayoutRepository) }
                        ?: state

                LauncherShellAction.ArrangeHomeAtoZ ->
                    state.withBulkEditLayout(
                        HomeArrangement.arrange(state.bulkEditLayout, state.launcherSettings.home.compactArrange),
                        homeLayoutRepository,
                    )

                is LauncherShellAction.UndoHomeBulkEdit ->
                    state.withBulkEditLayout(action.before, homeLayoutRepository)

                is LauncherShellAction.SetCompactArrange ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                home = state.launcherSettings.home.copy(compactArrange = action.enabled),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                LauncherShellAction.DismissEmptyHomeHint ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                home = state.launcherSettings.home.copy(emptyHomeHintDismissed = true),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectPageScroll ->
                    state.withLayoutSettings(launcherSettingsRepository) {
                        it.withPageScroll(action.posture, action.direction)
                    }

                is LauncherShellAction.SelectPageIndicator ->
                    state.withLayoutSettings(launcherSettingsRepository) {
                        it.withIndicator(action.posture, action.placement)
                    }

                is LauncherShellAction.SetQuickScroll ->
                    state.withLayoutSettings(launcherSettingsRepository) {
                        it.withQuickScroll(action.posture, action.enabled)
                    }

                is LauncherShellAction.SetAppsBehindCards ->
                    state.withLayoutSettings(launcherSettingsRepository) {
                        it.withAppsBehind(action.posture, action.choice)
                    }

                is LauncherShellAction.SetFeatureEnabled ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                features = state.launcherSettings.features.with(action.feature, action.enabled),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetSimpleMode ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                features = state.launcherSettings.features.copy(simpleMode = action.enabled),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetSummonMode ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                features = state.launcherSettings.features.copy(summon = action.enabled),
                                summon =
                                    if (action.enabled) {
                                        state.launcherSettings.summon
                                            .seeded(summonSeedApps(state.homeLayout))
                                            .withHomeFoldersCopied(state.homeLayout)
                                    } else {
                                        state.launcherSettings.summon
                                    },
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.AddAppToSummon ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                summon =
                                    state.launcherSettings.summon.let { summon ->
                                        val slot = SummonSlot.App(action.identity)
                                        val index = action.index
                                        if (index == null) {
                                            summon.withSlotIn(action.destination, slot)
                                        } else {
                                            summon.withSlotInsertedIn(action.destination, slot, index)
                                        }
                                    },
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SetSummonSettings ->
                    state.withLauncherSettings(
                        settings =
                            state.launcherSettings.copy(
                                summon =
                                    action.settings
                                        .withSlotCount(action.settings.slotCount)
                                        .withIconSize(action.settings.iconSizeDp)
                                        .copy(timings = action.settings.timings.clamped())
                                        .withHomeFoldersCopied(state.homeLayout),
                            ),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.ShowHintsAgain ->
                    state.withLauncherSettings(
                        settings = state.launcherSettings.copy(hints = HintSettings()),
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectOverlayDockEnabled,
                is LauncherShellAction.SelectOverlayDockEdge,
                is LauncherShellAction.SelectOverlayDockHandleThickness,
                is LauncherShellAction.SelectOverlayDockHandleHeight,
                is LauncherShellAction.SelectOverlayDockVerticalOffset,
                is LauncherShellAction.SelectOverlayDockHandleAlpha,
                is LauncherShellAction.SelectOverlayDockExpandedIconSize,
                is LauncherShellAction.SelectOverlayDockExpandedOrientation,
                is LauncherShellAction.SelectOverlayDockShowLabels,
                is LauncherShellAction.AddAppToFloatingDock,
                is LauncherShellAction.AddAppShortcutToFloatingDock,
                is LauncherShellAction.RemoveFloatingDockShortcut,
                is LauncherShellAction.MoveFloatingDockShortcut,
                ->
                    state.withOverlayDockSettingsAction(
                        action = action,
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.AddRssFeed,
                is LauncherShellAction.RemoveRssFeed,
                is LauncherShellAction.SetRssFeedEnabled,
                is LauncherShellAction.SelectRssRefreshInterval,
                is LauncherShellAction.SetRssBackgroundWifiOnly,
                is LauncherShellAction.SetRssBackgroundChargingOnly,
                ->
                    state.withRssSettingsAction(
                        action = action,
                        launcherSettingsRepository = launcherSettingsRepository,
                        feedArticleCacheRepository = feedArticleCacheRepository,
                    )

                is LauncherShellAction.AddNotificationHideRule,
                is LauncherShellAction.RemoveNotificationHideRule,
                ->
                    state.withNotificationHidingAction(
                        action = action,
                        launcherSettingsRepository = launcherSettingsRepository,
                    )

                is LauncherShellAction.SelectSettingsLayoutDeviceClass ->
                    state.withSettingsLayoutDeviceClass(action.deviceClass)

                is LauncherShellAction.ImportLauncherBackup ->
                    state
                        .withImportedBackup(
                            document = action.document,
                            homeLayoutRepository = homeLayoutRepository,
                            launcherSettingsRepository = launcherSettingsRepository,
                            appVisibilityRepository = appVisibilityRepository,
                        )
                        .withoutUnavailableApps(homeLayoutRepository)

                else -> state
            }
        }
}

private fun LauncherShellState.withAppDrawerSettingsAction(
    action: LauncherShellAction,
    launcherSettingsRepository: LauncherSettingsRepository,
): LauncherShellState? =
    when (action) {
        is LauncherShellAction.SelectLibraryView ->
            withLauncherSettings(
                settings =
                    launcherSettings.copy(
                        appDrawer =
                            launcherSettings.appDrawer.withLibraryView(
                                deviceClass = action.deviceClass ?: homeLayoutSet.activeKey.deviceClass,
                                view = action.view,
                            ),
                    ),
                launcherSettingsRepository = launcherSettingsRepository,
            )

        is LauncherShellAction.SelectAppDrawerIconGridColumns ->
            withLauncherSettings(
                settings =
                    launcherSettings.copy(
                        appDrawer = launcherSettings.appDrawer.copy(iconGridColumns = action.columns).coerced(),
                    ),
                launcherSettingsRepository = launcherSettingsRepository,
            )

        else -> null
    }

private val LauncherShellAction.isAppearanceSettingsAction: Boolean
    get() =
        when (this) {
            is LauncherShellAction.SelectWallpaperSource,
            is LauncherShellAction.SelectLauncherThemeMode,
            is LauncherShellAction.SelectLauncherThemeAccent,
            is LauncherShellAction.SelectCustomAccent,
            is LauncherShellAction.SelectLauncherThemeCornerStyle,
            is LauncherShellAction.SelectLauncherThemeTypography,
            is LauncherShellAction.SelectWallpaperScrollMode,
            is LauncherShellAction.SelectFullscreenHomeEnabled,
            is LauncherShellAction.SelectHomeStatusBarHidden,
            is LauncherShellAction.SelectHomeNavigationBarHidden,
            -> true

            else -> false
        }

/** The state with its Stream settings changed by [change] (held to their ranges) and saved. */
private fun LauncherShellState.withStreamSettings(
    repository: LauncherSettingsRepository,
    change: (StreamSettings) -> StreamSettings,
): LauncherShellState =
    withLauncherSettings(
        settings = launcherSettings.copy(stream = change(launcherSettings.stream).coerced()),
        launcherSettingsRepository = repository,
    )

/** The state with its layout-per-posture settings changed by [change] and saved. */
private fun LauncherShellState.withLayoutSettings(
    repository: LauncherSettingsRepository,
    change: (LayoutSettings) -> LayoutSettings,
): LauncherShellState =
    withLauncherSettings(
        settings = launcherSettings.copy(layout = change(launcherSettings.layout)),
        launcherSettingsRepository = repository,
    )

/** The layout "Add all apps" and "Arrange A to Z" act on: the one Settings shows, or the one on screen elsewhere. */
private val LauncherShellState.bulkEditLayout: HomeLayout
    get() = if (destination == ShellDestination.SETTINGS) settingsTargetLayout else homeLayout

private fun LauncherShellState.withBulkEditLayout(
    layout: HomeLayout,
    homeLayoutRepository: HomeLayoutRepository,
): LauncherShellState =
    if (destination == ShellDestination.SETTINGS) {
        withSettingsTargetLayout(layout, homeLayoutRepository)
    } else {
        withHomeLayout(layout, homeLayoutRepository)
    }
