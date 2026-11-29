package com.riffle.app.launcher

import com.riffle.app.launcher.notifications.NotificationStageAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppDrawerProfileFilter
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.AppProfile
import com.riffle.core.domain.launcher.apps.AppProfileType
import com.riffle.core.domain.launcher.apps.AppSearchContentFilter
import com.riffle.core.domain.launcher.apps.AppShortcut
import com.riffle.core.domain.launcher.apps.AppShortcutId
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.dock.PairApp
import com.riffle.core.domain.launcher.dock.PairLaunch
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.home.DockAlignment
import com.riffle.core.domain.launcher.home.DockBackgroundSizing
import com.riffle.core.domain.launcher.home.DockExpandAffordance
import com.riffle.core.domain.launcher.home.DockItemMoveDirection
import com.riffle.core.domain.launcher.home.DockPosition
import com.riffle.core.domain.launcher.home.FolderItemMoveDirection
import com.riffle.core.domain.launcher.home.GridCell
import com.riffle.core.domain.launcher.home.GridDimensions
import com.riffle.core.domain.launcher.home.GridSpan
import com.riffle.core.domain.launcher.home.HomeDragTuning
import com.riffle.core.domain.launcher.home.HomeLabelSizing
import com.riffle.core.domain.launcher.home.HomeLayoutDefaults
import com.riffle.core.domain.launcher.home.HomeLayoutDeviceClass
import com.riffle.core.domain.launcher.home.HomeLayoutSet
import com.riffle.core.domain.launcher.home.HostedWidgetId
import com.riffle.core.domain.launcher.home.LauncherItemId
import com.riffle.core.domain.launcher.home.LauncherPageId
import com.riffle.core.domain.launcher.home.LauncherTemplateCatalogDefaults
import com.riffle.core.domain.launcher.home.LauncherViewMode
import com.riffle.core.domain.launcher.home.LibraryExitTrigger
import com.riffle.core.domain.launcher.home.WallpaperScrollMode
import com.riffle.core.domain.launcher.home.WallpaperSource
import com.riffle.core.domain.launcher.icons.IconPackDrawableRef
import com.riffle.core.domain.launcher.icons.IconShape
import com.riffle.core.domain.launcher.icons.LegacyIconHandling
import com.riffle.core.domain.launcher.library.LibraryView
import com.riffle.core.domain.launcher.notifications.LauncherNotificationKey
import com.riffle.core.domain.launcher.notifications.NotificationHideRule
import com.riffle.core.domain.launcher.notifications.NotificationHideRuleId
import com.riffle.core.domain.launcher.rss.FeedId
import com.riffle.core.domain.launcher.rss.FeedUrl
import com.riffle.core.domain.launcher.settings.AppsBehindCards
import com.riffle.core.domain.launcher.settings.CardActionsPlacement
import com.riffle.core.domain.launcher.settings.DockMotionSettings
import com.riffle.core.domain.launcher.settings.FeedRefreshIntervalOption
import com.riffle.core.domain.launcher.settings.HapticFeedbackStrength
import com.riffle.core.domain.launcher.settings.HomeGesture
import com.riffle.core.domain.launcher.settings.HomeSwipeGestureDirection
import com.riffle.core.domain.launcher.settings.LauncherFeature
import com.riffle.core.domain.launcher.settings.LauncherGestureAction
import com.riffle.core.domain.launcher.settings.LauncherSettings
import com.riffle.core.domain.launcher.settings.LauncherThemeAccent
import com.riffle.core.domain.launcher.settings.LauncherThemeCornerStyle
import com.riffle.core.domain.launcher.settings.LauncherThemeTypography
import com.riffle.core.domain.launcher.settings.LayoutPosture
import com.riffle.core.domain.launcher.settings.MotionPerformanceTargetFps
import com.riffle.core.domain.launcher.settings.OpenCardPlacement
import com.riffle.core.domain.launcher.settings.OverlayDockEdge
import com.riffle.core.domain.launcher.settings.OverlayDockExpandedOrientation
import com.riffle.core.domain.launcher.settings.OverlayDockItemMoveDirection
import com.riffle.core.domain.launcher.settings.PageIndicatorPlacement
import com.riffle.core.domain.launcher.settings.PageScrollDirection
import com.riffle.core.domain.launcher.settings.PairRecipeKind
import com.riffle.core.domain.launcher.settings.PairsMode
import com.riffle.core.domain.launcher.settings.ReducedMotionPreference
import com.riffle.core.domain.launcher.settings.SearchResultPresentation
import com.riffle.core.domain.launcher.settings.SearchSettings
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonLaunch
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.widgets.WidgetProviderClassName
import com.riffle.core.domain.launcher.widgets.WidgetProviderDimensions
import com.riffle.core.domain.launcher.widgets.WidgetProviderIdentity
import com.riffle.core.domain.launcher.workspace.ReturnBehavior
import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherActionDomainTest {
    @Test
    fun routeOwnershipTableDocumentsEveryCurrentActionRepresentative() {
        assertEquals(
            "Update routeOwnershipTable when LauncherShellAction changes.",
            currentLauncherShellActionNames(),
            routeOwnershipTable.map { it.name }.toSet(),
        )
    }

    @Test
    fun routeOwnershipTableMapsRepresentativesToExpectedDomains() {
        routeOwnershipTable.forEach { row ->
            assertEquals(row.name, row.expectedDomain, row.action.launcherActionDomain())
        }
    }

    @Test
    fun routeOwnershipTableRepresentativesMatchExactlyOneRouteHelperOrAreUnhandled() {
        val failures =
            routeOwnershipTable.mapNotNull { row ->
                val matchedHelpers = row.action.matchedRouteHelpers()
                val expectedHelpers =
                    row.expectedDomain
                        ?.let { domain -> listOf(RouteHelper.forDomain(domain)) }
                        ?: emptyList()

                when (matchedHelpers) {
                    expectedHelpers -> null
                    else -> "${row.name}: expected $expectedHelpers but matched $matchedHelpers"
                }
            }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun documentsNoUnhandledCurrentActionRepresentatives() {
        assertEquals(
            emptyList<String>(),
            routeOwnershipTable
                .filter { it.expectedDomain == null }
                .map { it.name },
        )
    }

    private data class ActionRouteOwnership(
        val name: String,
        val action: LauncherShellAction,
        val expectedDomain: LauncherActionDomain?,
    )

    private enum class RouteHelper(
        val domain: LauncherActionDomain,
    ) {
        ACTIVITY(LauncherActionDomain.ACTIVITY),
        NOTIFICATION(LauncherActionDomain.NOTIFICATION),
        SETTINGS(LauncherActionDomain.SETTINGS),
        APP(LauncherActionDomain.APP),
        ;

        companion object {
            fun forDomain(domain: LauncherActionDomain): RouteHelper {
                return entries.single { routeHelper -> routeHelper.domain == domain }
            }
        }
    }

    private companion object {
        val appIdentity =
            AppIdentity(
                packageName = AppPackageName("com.example.app"),
                activityName = AppActivityName(".MainActivity"),
            )
        val installedApp = InstalledApp(identity = appIdentity, label = "Example")
        val appShortcut =
            AppShortcut(
                id = AppShortcutId("shortcut"),
                appIdentity = appIdentity,
                shortLabel = "Shortcut",
            )
        val itemId = LauncherItemId("item")
        val pageId = LauncherPageId("page")
        val backupDocument =
            LauncherBackupDocument(
                homeLayoutSet = HomeLayoutSet.standard(),
                launcherSettings = LauncherSettings(),
            )
        val widgetProvider =
            WidgetProviderIdentity(
                packageName = AppPackageName("com.example.widgets"),
                className = WidgetProviderClassName(".Weather"),
            )

        val routeOwnershipTable =
            listOf(
                activity("RequestDefaultHome", LauncherShellAction.RequestDefaultHome),
                activity("OpenHome", LauncherShellAction.OpenHome),
                activity("OpenDefaultHome", LauncherShellAction.OpenDefaultHome),
                activity("OpenAppDrawer", LauncherShellAction.OpenAppDrawer),
                activity("OpenSearch", LauncherShellAction.OpenSearch),
                activity("OpenSettings", LauncherShellAction.OpenSettings),
                activity("OpenStream", LauncherShellAction.OpenStream),
                activity("OpenSettingsPage", LauncherShellAction.OpenSettingsPage(SettingsPage.APPEARANCE)),
                settings("RequestNotificationAccess", LauncherShellAction.RequestNotificationAccess),
                settings("RequestOverlayDockPermission", LauncherShellAction.RequestOverlayDockPermission),
                settings("RequestCalendarAccess", LauncherShellAction.RequestCalendarAccess),
                settings("RequestUsageAccess", LauncherShellAction.RequestUsageAccess),
                settings("ChangeWallpaper", LauncherShellAction.ChangeWallpaper),
                settings("ExportLauncherBackup", LauncherShellAction.ExportLauncherBackup),
                settings("RequestImportLauncherBackup", LauncherShellAction.RequestImportLauncherBackup),
                settings("ImportLauncherBackup", LauncherShellAction.ImportLauncherBackup(backupDocument)),
                settings("UndoLastBackupImport", LauncherShellAction.UndoLastBackupImport),
                settings("DismissLastBackupImportUndo", LauncherShellAction.DismissLastBackupImportUndo),
                settings("ResetSettings", LauncherShellAction.ResetSettings),
                settings("RestoreSettings", LauncherShellAction.RestoreSettings(LauncherSettings())),
                activity("EnterHomeEditMode", LauncherShellAction.EnterHomeEditMode),
                activity("ExitHomeEditMode", LauncherShellAction.ExitHomeEditMode),
                activity("EnterHomePageOverview", LauncherShellAction.EnterHomePageOverview),
                activity("AddHomePage", LauncherShellAction.AddHomePage),
                activity("DiscardEmptyHomePage", LauncherShellAction.DiscardEmptyHomePage(pageId)),
                activity("DuplicateSelectedHomePage", LauncherShellAction.DuplicateSelectedHomePage),
                activity("SelectHomePage", LauncherShellAction.SelectHomePage(pageId)),
                activity("SelectPreviousHomePage", LauncherShellAction.SelectPreviousHomePage),
                activity("SelectNextHomePage", LauncherShellAction.SelectNextHomePage),
                activity("MoveSelectedHomePageLeft", LauncherShellAction.MoveSelectedHomePageLeft),
                activity("MoveSelectedHomePageRight", LauncherShellAction.MoveSelectedHomePageRight),
                activity("MoveHomePage", LauncherShellAction.MoveHomePage(pageId, targetIndex = 1)),
                activity("DeleteSelectedHomePage", LauncherShellAction.DeleteSelectedHomePage),
                activity("ToggleSelectedHomePagePinned", LauncherShellAction.ToggleSelectedHomePagePinned),
                activity(
                    "SelectSelectedHomePageGridDimensions",
                    LauncherShellAction.SelectSelectedHomePageGridDimensions(GridDimensions(4, 6)),
                ),
                activity(
                    "SelectHomeGridDimensions",
                    LauncherShellAction.SelectHomeGridDimensions(GridDimensions(4, 6)),
                ),
                activity(
                    "SelectHomeGridMargin",
                    LauncherShellAction.SelectHomeGridMargin(horizontalDp = 12, verticalDp = 16),
                ),
                activity(
                    "SelectHomeLabelBackgroundAlpha",
                    LauncherShellAction.SelectHomeLabelBackgroundAlpha(alphaPercent = 48),
                ),
                activity(
                    "SelectHomeLabelBackgroundVisible",
                    LauncherShellAction.SelectHomeLabelBackgroundVisible(visible = true),
                ),
                activity("SelectHomeIconSize", LauncherShellAction.SelectHomeIconSize(sizeDp = 56)),
                activity("SelectHomeLabelTextSize", LauncherShellAction.SelectHomeLabelTextSize(textSizeSp = 12)),
                activity("SelectHomeLabelTextVisible", LauncherShellAction.SelectHomeLabelTextVisible(visible = true)),
                activity("SelectHomeLabelMaxWidth", LauncherShellAction.SelectHomeLabelMaxWidth(maxWidthDp = 80)),
                activity("SelectHomeLabelMaxLines", LauncherShellAction.SelectHomeLabelMaxLines(maxLines = 2)),
                activity("SelectHomeLabelSizing", LauncherShellAction.SelectHomeLabelSizing(HomeLabelSizing.DYNAMIC)),
                activity(
                    "SelectLauncherViewMode",
                    LauncherShellAction.SelectLauncherViewMode(LauncherViewMode.HOME_SCREEN_LIBRARY),
                ),
                activity(
                    "SelectHomeSurfaceMode",
                    LauncherShellAction.SelectHomeSurfaceMode(LauncherViewMode.STANDARD_APP_DRAWER),
                ),
                activity(
                    "SelectLauncherTemplate",
                    LauncherShellAction.SelectLauncherTemplate(
                        templateId = LauncherTemplateCatalogDefaults.conservativeGeneratedPagesId,
                        mode = LauncherViewMode.HOME_SCREEN_LIBRARY,
                    ),
                ),
                activity(
                    "SelectHomeLayoutDeviceClass",
                    LauncherShellAction.SelectHomeLayoutDeviceClass(HomeLayoutDeviceClass.TABLET),
                ),
                activity("LeaveLibrary", LauncherShellAction.LeaveLibrary(LibraryExitTrigger.BACK)),
                settings(
                    "SelectSettingsLayoutDeviceClass",
                    LauncherShellAction.SelectSettingsLayoutDeviceClass(HomeLayoutDeviceClass.FOLDABLE),
                ),
                app("LaunchApp", LauncherShellAction.LaunchApp(appIdentity)),
                app("LaunchAppShortcut", LauncherShellAction.LaunchAppShortcut(appShortcut)),
                app("SearchWeb", LauncherShellAction.SearchWeb("weather")),
                app(
                    "LaunchAppPair",
                    LauncherShellAction.LaunchAppPair(PairLaunch(PairApp(appIdentity, "A"), PairApp(appIdentity, "B"))),
                ),
                app(
                    "OpenSummonLink",
                    LauncherShellAction.OpenSummonLink(SummonLaunch("https://example.com", null, null)),
                ),
                app("OpenAppInfo", LauncherShellAction.OpenAppInfo(appIdentity)),
                app("UninstallApp", LauncherShellAction.UninstallApp(appIdentity)),
                app("HideApp", LauncherShellAction.HideApp(appIdentity)),
                app("UnhideApp", LauncherShellAction.UnhideApp(appIdentity)),
                app("AddAppToHome", LauncherShellAction.AddAppToHome(installedApp)),
                activity("AddAppShortcutToHome", LauncherShellAction.AddAppShortcutToHome(appShortcut)),
                activity("AddAppToDock", LauncherShellAction.AddAppToDock(installedApp)),
                settings("AddAppToFloatingDock", LauncherShellAction.AddAppToFloatingDock(installedApp)),
                settings("AddAppShortcutToFloatingDock", LauncherShellAction.AddAppShortcutToFloatingDock(appShortcut)),
                settings("RemoveFloatingDockShortcut", LauncherShellAction.RemoveFloatingDockShortcut(itemId)),
                settings(
                    "MoveFloatingDockShortcut",
                    LauncherShellAction.MoveFloatingDockShortcut(itemId, OverlayDockItemMoveDirection.DOWN),
                ),
                activity("SelectDockEnabled", LauncherShellAction.SelectDockEnabled(enabled = true)),
                activity(
                    "SelectDockExpandable",
                    LauncherShellAction.SelectDockExpandable(expandable = false),
                ),
                activity(
                    "SelectDockExpandAffordance",
                    LauncherShellAction.SelectDockExpandAffordance(DockExpandAffordance.BUTTON),
                ),
                activity("SelectDockPanelEnabled", LauncherShellAction.SelectDockPanelEnabled(enabled = true)),
                activity("SelectDockPosition", LauncherShellAction.SelectDockPosition(DockPosition.TOP)),
                activity(
                    "SelectPostureDockEdge",
                    LauncherShellAction.SelectPostureDockEdge(LayoutPosture.UNFOLDED, DockPosition.RIGHT),
                ),
                activity("SelectDockCapacity", LauncherShellAction.SelectDockCapacity(capacity = 6)),
                activity("SelectDockIconSize", LauncherShellAction.SelectDockIconSize(sizeDp = 52)),
                activity("SelectDockBackgroundAlpha", LauncherShellAction.SelectDockBackgroundAlpha(alphaPercent = 80)),
                activity(
                    "SelectDockBackgroundSizing",
                    LauncherShellAction.SelectDockBackgroundSizing(DockBackgroundSizing.FIXED),
                ),
                activity("SelectDockAlignment", LauncherShellAction.SelectDockAlignment(DockAlignment.END)),
                activity("SelectDockItemSpacing", LauncherShellAction.SelectDockItemSpacing(spacingDp = 12)),
                activity("SelectDockCornerRadius", LauncherShellAction.SelectDockCornerRadius(cornerRadiusDp = 20)),
                activity(
                    "SelectDockHomeControlsSpacing",
                    LauncherShellAction.SelectDockHomeControlsSpacing(spacingDp = 16),
                ),
                activity("SelectDockLiveAppSlots", LauncherShellAction.SelectDockLiveAppSlots(slots = 2)),
                app("AppDrawerQueryChanged", LauncherShellAction.AppDrawerQueryChanged("query")),
                app("RefreshInstalledApps", LauncherShellAction.RefreshInstalledApps),
                app(
                    "AppDrawerProfileFilterSelected",
                    LauncherShellAction.AppDrawerProfileFilterSelected(AppDrawerProfileFilter.WORK),
                ),
                activity("RemoveHomeShortcut", LauncherShellAction.RemoveHomeShortcut(itemId)),
                activity("CreateEmptyHomeFolder", LauncherShellAction.CreateEmptyHomeFolder(label = "Folder")),
                activity("CreateHomeFolder", LauncherShellAction.CreateHomeFolder(listOf(itemId), label = "Folder")),
                activity("RenameHomeFolder", LauncherShellAction.RenameHomeFolder(itemId, label = "Renamed")),
                activity("AddAppToFolder", LauncherShellAction.AddAppToFolder(itemId, installedApp)),
                activity("RemoveAppFromFolder", LauncherShellAction.RemoveAppFromFolder(itemId, itemId)),
                activity(
                    "MoveAppInFolder",
                    LauncherShellAction.MoveAppInFolder(itemId, itemId, FolderItemMoveDirection.DOWN),
                ),
                activity("MoveAppOutOfFolder", LauncherShellAction.MoveAppOutOfFolder(itemId, itemId)),
                activity("RemoveDockShortcut", LauncherShellAction.RemoveDockShortcut(itemId)),
                activity("RemoveDockPanelItem", LauncherShellAction.RemoveDockPanelItem(itemId)),
                activity("MoveDockShortcut", LauncherShellAction.MoveDockShortcut(itemId, DockItemMoveDirection.RIGHT)),
                activity(
                    "MoveDockShortcutToIndex",
                    LauncherShellAction.MoveDockShortcutToIndex(itemId, targetIndex = 2),
                ),
                activity("MoveHomeItemToDock", LauncherShellAction.MoveHomeItemToDock(itemId)),
                activity("MoveDockItemToHome", LauncherShellAction.MoveDockItemToHome(itemId, GridCell(1, 2))),
                activity("MoveHomeShortcutToCell", LauncherShellAction.MoveHomeShortcutToCell(itemId, GridCell(1, 2))),
                activity(
                    "MoveHomeItemToPage",
                    LauncherShellAction.MoveHomeItemToPage(itemId, pageId, LauncherPageId("page-2"), GridCell(1, 2)),
                ),
                activity(
                    "DropHomeItem",
                    LauncherShellAction.DropHomeItem(
                        itemId,
                        pageId,
                        LauncherPageId("page-2"),
                        GridCell(1, 2),
                        mapOf(itemId to GridCell(2, 2)),
                    ),
                ),
                activity(
                    "DropExternalHomeItem",
                    LauncherShellAction.DropExternalHomeItem(
                        ExternalHomeDragSource.Dock(itemId),
                        pageId,
                        GridCell(1, 2),
                    ),
                ),
                activity("DropHomeGroup", LauncherShellAction.DropHomeGroup(pageId, GridCell(1, 2))),
                activity("ToggleHomeSelection", LauncherShellAction.ToggleHomeSelection(itemId)),
                activity("SelectAllOnHomePage", LauncherShellAction.SelectAllOnHomePage),
                activity("ClearHomeSelection", LauncherShellAction.ClearHomeSelection),
                activity("ConfirmRemoveSelectedHomeItems", LauncherShellAction.ConfirmRemoveSelectedHomeItems),
                activity("RemoveSelectedHomeItems", LauncherShellAction.RemoveSelectedHomeItems),
                activity("MakeFolderOfSelected", LauncherShellAction.MakeFolderOfSelected("Dossier")),
                activity("ResizeHomeWidget", LauncherShellAction.ResizeHomeWidget(itemId, GridSpan(2, 2))),
                activity("ShowStackedWidget", LauncherShellAction.ShowStackedWidget(itemId, 1)),
                activity("MoveStackedWidget", LauncherShellAction.MoveStackedWidget(itemId, 0, 1)),
                activity("RemoveStackedWidget", LauncherShellAction.RemoveStackedWidget(itemId, 0)),
                activity("MoveStackedWidgetOut", LauncherShellAction.MoveStackedWidgetOut(itemId, 0)),
                activity(
                    "AddHostedWidgetToStack",
                    LauncherShellAction.AddHostedWidgetToStack(itemId, HostedWidgetId(7), "Weather"),
                ),
                activity(
                    "BindHostedWidgetToPlaceholder",
                    LauncherShellAction.BindHostedWidgetToPlaceholder(itemId, 0, HostedWidgetId(7), "Weather"),
                ),
                activity(
                    "AddGlanceWidgetToStack",
                    LauncherShellAction.AddGlanceWidgetToStack(itemId, GlanceWidgetKind.NOW_PLAYING, "Now playing"),
                ),
                app("OpenWidgetPickerForStack", LauncherShellAction.OpenWidgetPickerForStack(itemId)),
                app("OpenWidgetStackEditor", LauncherShellAction.OpenWidgetStackEditor(itemId)),
                app("CloseWidgetStackEditor", LauncherShellAction.CloseWidgetStackEditor),
                app("ConfirmRemoveWidgetStack", LauncherShellAction.ConfirmRemoveWidgetStack(itemId)),
                app("DismissRemoveWidgetStack", LauncherShellAction.DismissRemoveWidgetStack),
                app("OpenWidgetPicker", LauncherShellAction.OpenWidgetPicker),
                app("OpenWidgetPickerForDockPanel", LauncherShellAction.OpenWidgetPickerForDockPanel),
                app("CloseWidgetPicker", LauncherShellAction.CloseWidgetPicker),
                app(
                    "RequestAddWidget",
                    LauncherShellAction.RequestAddWidget(
                        provider = widgetProvider,
                        label = "Weather",
                        dimensions = WidgetProviderDimensions(minWidthDp = 100, minHeightDp = 50),
                    ),
                ),
                activity(
                    "AddHostedWidgetToHome",
                    LauncherShellAction.AddHostedWidgetToHome(HostedWidgetId(42), label = "Weather"),
                ),
                activity(
                    "AddGlanceWidgetToHome",
                    LauncherShellAction.AddGlanceWidgetToHome(GlanceWidgetKind.NOW_PLAYING, label = "Now playing"),
                ),
                activity(
                    "AddHostedWidgetToDock",
                    LauncherShellAction.AddHostedWidgetToDock(HostedWidgetId(42), label = "Weather"),
                ),
                activity(
                    "AddHostedWidgetToDockPanel",
                    LauncherShellAction.AddHostedWidgetToDockPanel(HostedWidgetId(42), label = "Weather"),
                ),
                app("SearchQueryChanged", LauncherShellAction.SearchQueryChanged("query")),
                app(
                    "SearchProfileFilterSelected",
                    LauncherShellAction.SearchProfileFilterSelected(AppDrawerProfileFilter.PERSONAL),
                ),
                app(
                    "ToggleSearchContentFilter",
                    LauncherShellAction.ToggleSearchContentFilter(AppSearchContentFilter.SHORTCUTS),
                ),
                app(
                    "ToggleSearchProfileFilter",
                    LauncherShellAction.ToggleSearchProfileFilter(AppProfileType.WORK),
                ),
                app("ResetSearchFilters", LauncherShellAction.ResetSearchFilters),
                settings("SelectPairsMode", LauncherShellAction.SelectPairsMode(PairsMode.OFF)),
                settings(
                    "SelectSearchResultPresentation",
                    LauncherShellAction.SelectSearchResultPresentation(SearchResultPresentation.LIST),
                ),
                settings(
                    "SetSearchSettings",
                    LauncherShellAction.SetSearchSettings(SearchSettings(contacts = true)),
                ),
                settings(
                    "SelectReturnBehavior",
                    LauncherShellAction.SelectReturnBehavior(ReturnBehavior.START_PAGE),
                ),
                settings("SelectStreamCardTint", LauncherShellAction.SelectStreamCardTint(percent = 30)),
                settings("SetStreamCardTopGlow", LauncherShellAction.SetStreamCardTopGlow(enabled = true)),
                settings(
                    "SelectOpenCardPlacement",
                    LauncherShellAction.SelectOpenCardPlacement(OpenCardPlacement.ABOVE_DOCK),
                ),
                settings(
                    "SelectCardActionsPlacement",
                    LauncherShellAction.SelectCardActionsPlacement(CardActionsPlacement.ON_CARD),
                ),
                settings("SetDockMotion", LauncherShellAction.SetDockMotion(DockMotionSettings(speedMillis = 300))),
                settings("SetAddNewApps", LauncherShellAction.SetAddNewApps(enabled = false)),
                settings("AddAllAppsToHome", LauncherShellAction.AddAllAppsToHome),
                settings("ArrangeHomeAtoZ", LauncherShellAction.ArrangeHomeAtoZ),
                settings("SetCompactArrange", LauncherShellAction.SetCompactArrange(enabled = false)),
                settings("UndoHomeBulkEdit", LauncherShellAction.UndoHomeBulkEdit(HomeLayoutDefaults.standard())),
                settings("DismissEmptyHomeHint", LauncherShellAction.DismissEmptyHomeHint),
                settings("SetDragTuning", LauncherShellAction.SetDragTuning(HomeDragTuning())),
                settings("SetPairRecipe", LauncherShellAction.SetPairRecipe(PairRecipeKind.TWO_STARTS)),
                settings("RevealDeveloperOptions", LauncherShellAction.RevealDeveloperOptions),
                settings("SetDeveloperOptions", LauncherShellAction.SetDeveloperOptions(enabled = true)),
                settings(
                    "SelectPageScroll",
                    LauncherShellAction.SelectPageScroll(LayoutPosture.FOLDED, PageScrollDirection.VERTICAL),
                ),
                settings(
                    "SelectPageIndicator",
                    LauncherShellAction.SelectPageIndicator(LayoutPosture.FOLDED, PageIndicatorPlacement.OFF),
                ),
                settings("SetQuickScroll", LauncherShellAction.SetQuickScroll(LayoutPosture.UNFOLDED, enabled = false)),
                settings(
                    "SetAppsBehindCards",
                    LauncherShellAction.SetAppsBehindCards(LayoutPosture.UNFOLDED, AppsBehindCards.AROUND),
                ),
                settings(
                    "SetFeatureEnabled",
                    LauncherShellAction.SetFeatureEnabled(LauncherFeature.STREAM, enabled = false),
                ),
                settings("SetSimpleMode", LauncherShellAction.SetSimpleMode(enabled = true)),
                settings("SetSummonMode", LauncherShellAction.SetSummonMode(enabled = true)),
                settings("SetSummonSettings", LauncherShellAction.SetSummonSettings(SummonSettings())),
                settings(
                    "AddAppToSummon",
                    LauncherShellAction.AddAppToSummon(
                        AppIdentity(AppPackageName("pkg.mail"), AppActivityName("pkg.mail.Main")),
                        SummonDestination.Ring,
                    ),
                ),
                settings("ShowHintsAgain", LauncherShellAction.ShowHintsAgain),
                settings(
                    "SetScreenContentProtection",
                    LauncherShellAction.SetScreenContentProtection(enabled = true),
                ),
                settings(
                    "SelectLibraryView",
                    LauncherShellAction.SelectLibraryView(LibraryView.Grid),
                ),
                settings(
                    "SelectAppDrawerIconGridColumns",
                    LauncherShellAction.SelectAppDrawerIconGridColumns(columns = 5),
                ),
                settings(
                    "AddRssFeed",
                    LauncherShellAction.AddRssFeed(FeedUrl.parse("https://example.com/feed.xml").getOrThrow()),
                ),
                settings("RemoveRssFeed", LauncherShellAction.RemoveRssFeed(FeedId("feed-1"))),
                settings(
                    "SetRssFeedEnabled",
                    LauncherShellAction.SetRssFeedEnabled(FeedId("feed-1"), enabled = false),
                ),
                settings(
                    "SelectRssRefreshInterval",
                    LauncherShellAction.SelectRssRefreshInterval(FeedRefreshIntervalOption.HOURS_1),
                ),
                settings("SetRssBackgroundWifiOnly", LauncherShellAction.SetRssBackgroundWifiOnly(enabled = false)),
                settings(
                    "SetRssBackgroundChargingOnly",
                    LauncherShellAction.SetRssBackgroundChargingOnly(enabled = true),
                ),
                settings(
                    "AddNotificationHideRule",
                    LauncherShellAction.AddNotificationHideRule(
                        packageName = AppPackageName("com.example.chat"),
                        profileId = AppProfile.personal().id,
                        kind = NotificationHideRule.Kind.APP,
                    ),
                ),
                settings(
                    "RemoveNotificationHideRule",
                    LauncherShellAction.RemoveNotificationHideRule(NotificationHideRuleId("rule-1")),
                ),
                settings(
                    "SelectWallpaperSource",
                    LauncherShellAction.SelectWallpaperSource(WallpaperSource.SOLID_COLOR),
                ),
                settings(
                    "SelectLauncherThemeMode",
                    LauncherShellAction.SelectLauncherThemeMode(
                        com.riffle.core.domain.launcher.settings.LauncherThemeMode.DARK,
                    ),
                ),
                settings(
                    "SelectLauncherThemeAccent",
                    LauncherShellAction.SelectLauncherThemeAccent(LauncherThemeAccent.TEAL),
                ),
                settings("SelectCustomAccent", LauncherShellAction.SelectCustomAccent(0xFF405060.toInt())),
                settings(
                    "SelectLauncherThemeCornerStyle",
                    LauncherShellAction.SelectLauncherThemeCornerStyle(LauncherThemeCornerStyle.ROUNDED),
                ),
                settings(
                    "SelectLauncherThemeTypography",
                    LauncherShellAction.SelectLauncherThemeTypography(LauncherThemeTypography.MONOSPACE),
                ),
                settings("SelectIconShape", LauncherShellAction.SelectIconShape(IconShape.CIRCLE)),
                settings(
                    "SelectLegacyIconHandling",
                    LauncherShellAction.SelectLegacyIconHandling(LegacyIconHandling.AS_IS),
                ),
                settings("SetThemedIcons", LauncherShellAction.SetThemedIcons(enabled = true)),
                settings("SetThemeAllIcons", LauncherShellAction.SetThemeAllIcons(enabled = true)),
                settings("SelectIconPack", LauncherShellAction.SelectIconPack("com.example.pack")),
                settings(
                    "SetAppIconOverride",
                    LauncherShellAction.SetAppIconOverride(appIdentity, IconPackDrawableRef("com.example.pack", "a")),
                ),
                settings("SetAppLabelOverride", LauncherShellAction.SetAppLabelOverride(appIdentity, "Jot")),
                settings("RestoreIconOverrides", LauncherShellAction.RestoreIconOverrides(emptyMap())),
                settings("OpenChangeIcon", LauncherShellAction.OpenChangeIcon(appIdentity, "Notes")),
                settings("ResetIconChanges", LauncherShellAction.ResetIconChanges),
                settings(
                    "SelectWallpaperScrollMode",
                    LauncherShellAction.SelectWallpaperScrollMode(WallpaperScrollMode.SCROLLING),
                ),
                settings(
                    "SelectFullscreenHomeEnabled",
                    LauncherShellAction.SelectFullscreenHomeEnabled(enabled = true),
                ),
                settings("SelectHomeStatusBarHidden", LauncherShellAction.SelectHomeStatusBarHidden(hidden = true)),
                settings(
                    "SelectHomeNavigationBarHidden",
                    LauncherShellAction.SelectHomeNavigationBarHidden(hidden = true),
                ),
                settings(
                    "SelectReducedTransparency",
                    LauncherShellAction.SelectReducedTransparency(reduced = true),
                ),
                settings(
                    "SelectLiquidGlassSpotlightFlow",
                    LauncherShellAction.SelectLiquidGlassSpotlightFlow(millis = 600),
                ),
                settings(
                    "SelectHomeSwipeGestureAction",
                    LauncherShellAction.SelectHomeSwipeGestureAction(
                        direction = HomeSwipeGestureDirection.UP,
                        action = LauncherGestureAction.OPEN_SEARCH,
                    ),
                ),
                settings(
                    "SelectHomeGestureAction",
                    LauncherShellAction.SelectHomeGestureAction(
                        gesture = HomeGesture.TWO_FINGER_UP,
                        action = LauncherGestureAction.OPEN_SEARCH,
                    ),
                ),
                settings("ResetHomeSwipeGestureActions", LauncherShellAction.ResetHomeSwipeGestureActions),
                settings(
                    "SelectHapticFeedbackStrength",
                    LauncherShellAction.SelectHapticFeedbackStrength(HapticFeedbackStrength.LIGHT),
                ),
                settings(
                    "SelectReducedMotionPreference",
                    LauncherShellAction.SelectReducedMotionPreference(ReducedMotionPreference.ON),
                ),
                settings(
                    "SelectMotionPerformanceTargetFps",
                    LauncherShellAction.SelectMotionPerformanceTargetFps(MotionPerformanceTargetFps.FPS_120),
                ),
                settings("SelectOverlayDockEnabled", LauncherShellAction.SelectOverlayDockEnabled(enabled = true)),
                settings("SelectOverlayDockEdge", LauncherShellAction.SelectOverlayDockEdge(OverlayDockEdge.START)),
                settings(
                    "SelectOverlayDockHandleThickness",
                    LauncherShellAction.SelectOverlayDockHandleThickness(thicknessDp = 24),
                ),
                settings(
                    "SelectOverlayDockHandleHeight",
                    LauncherShellAction.SelectOverlayDockHandleHeight(heightDp = 96),
                ),
                settings(
                    "SelectOverlayDockVerticalOffset",
                    LauncherShellAction.SelectOverlayDockVerticalOffset(offsetDp = -48),
                ),
                settings(
                    "SelectOverlayDockHandleAlpha",
                    LauncherShellAction.SelectOverlayDockHandleAlpha(alphaPercent = 65),
                ),
                settings(
                    "SelectOverlayDockExpandedIconSize",
                    LauncherShellAction.SelectOverlayDockExpandedIconSize(sizeDp = 64),
                ),
                settings(
                    "SelectOverlayDockExpandedOrientation",
                    LauncherShellAction.SelectOverlayDockExpandedOrientation(OverlayDockExpandedOrientation.TALL),
                ),
                settings(
                    "SelectOverlayDockShowLabels",
                    LauncherShellAction.SelectOverlayDockShowLabels(showLabels = true),
                ),
                notification(
                    "DismissNotifications",
                    LauncherShellAction.DismissNotifications(listOf(LauncherNotificationKey("notification"))),
                ),
                notification(
                    "PerformNotificationStageAction",
                    LauncherShellAction.PerformNotificationStageAction(
                        LauncherNotificationKey("notification"),
                        NotificationStageAction.Open,
                    ),
                ),
            )

        private fun activity(
            name: String,
            action: LauncherShellAction,
        ): ActionRouteOwnership {
            return ActionRouteOwnership(name, action, LauncherActionDomain.ACTIVITY)
        }

        private fun app(
            name: String,
            action: LauncherShellAction,
        ): ActionRouteOwnership {
            return ActionRouteOwnership(name, action, LauncherActionDomain.APP)
        }

        private fun notification(
            name: String,
            action: LauncherShellAction,
        ): ActionRouteOwnership {
            return ActionRouteOwnership(name, action, LauncherActionDomain.NOTIFICATION)
        }

        private fun settings(
            name: String,
            action: LauncherShellAction,
        ): ActionRouteOwnership {
            return ActionRouteOwnership(name, action, LauncherActionDomain.SETTINGS)
        }
    }

    private fun currentLauncherShellActionNames(): Set<String> =
        checkNotNull(LauncherShellAction::class.java.permittedSubclasses) {
            "LauncherShellAction sealed subclasses are required for ownership table coverage."
        }
            .map { subclass -> subclass.simpleName }
            .toSet()

    private fun LauncherShellAction.matchedRouteHelpers(): List<RouteHelper> =
        buildList {
            if (launcherActivityRoute() != null) add(RouteHelper.ACTIVITY)
            if (launcherNotificationActionRoute() != null) add(RouteHelper.NOTIFICATION)
            if (launcherSettingsActionRoute() != null) add(RouteHelper.SETTINGS)
            if (launcherAppActionRoute() != null) add(RouteHelper.APP)
        }
}
