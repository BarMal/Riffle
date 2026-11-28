package com.riffle.app

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.riffle.app.launcher.DefaultHomeRoleRequestHandler
import com.riffle.app.launcher.DefaultLauncherNotificationActionHandler
import com.riffle.app.launcher.DefaultLauncherSettingsActionHandler
import com.riffle.app.launcher.HomeLayoutDeviceClassEvent
import com.riffle.app.launcher.HomeRoleRequestStateCallbacks
import com.riffle.app.launcher.HostedWidgetAddAction
import com.riffle.app.launcher.HostedWidgetAddCompletionResult
import com.riffle.app.launcher.LauncherActionRouter
import com.riffle.app.launcher.LauncherActivityActionHandler
import com.riffle.app.launcher.LauncherAppActionCallbacks
import com.riffle.app.launcher.LauncherAppActionHandler
import com.riffle.app.launcher.LauncherAppLaunchCallbacks
import com.riffle.app.launcher.LauncherBackupImportHandlingResult
import com.riffle.app.launcher.LauncherSettingsActionCallbacks
import com.riffle.app.launcher.LauncherShell
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.LauncherShellViewModel
import com.riffle.app.launcher.LauncherShellViewModelFactory
import com.riffle.app.launcher.LauncherWidgetAddHandlingResult
import com.riffle.app.launcher.LauncherWidgetRenderers
import com.riffle.app.launcher.LocalFeedRefreshCoordinator
import com.riffle.app.launcher.SettingsTextHolder
import com.riffle.app.launcher.WallpaperPickerLaunchResult
import com.riffle.app.launcher.apps.AppCatalogChange
import com.riffle.app.launcher.calendar.CalendarAccessCoordinator
import com.riffle.app.launcher.canPerformStageAction
import com.riffle.app.launcher.completeGlanceStackAdd
import com.riffle.app.launcher.completeGlanceWidgetAdd
import com.riffle.app.launcher.completeWidgetAdd
import com.riffle.app.launcher.deleteHostedWidgetIdWhenRejected
import com.riffle.app.launcher.diagnostics.AfterUpdateProcess
import com.riffle.app.launcher.diagnostics.StartMilestones
import com.riffle.app.launcher.diagnostics.StartupTimeline
import com.riffle.app.launcher.diagnostics.pair.PairActivityHub
import com.riffle.app.launcher.failureMessage
import com.riffle.app.launcher.fallbackWallpaperSourceAction
import com.riffle.app.launcher.handOverMisrootedTaskToHome
import com.riffle.app.launcher.isLauncherHomeIntent
import com.riffle.app.launcher.isWidgetProviderGone
import com.riffle.app.launcher.notifications.AndroidNotificationDismissalGateway
import com.riffle.app.launcher.notifications.AndroidNotificationStageActionGateway
import com.riffle.app.launcher.notifications.launchNotificationListenerSettings
import com.riffle.app.launcher.onboarding.androidOnboardingHost
import com.riffle.app.launcher.overlay.AndroidUsageAccessSettingsAction
import com.riffle.app.launcher.pool.POOL_HOME_RECOVERY_NOTICE
import com.riffle.app.launcher.pool.showBlockedHomeEdits
import com.riffle.app.launcher.refreshInstalledApps
import com.riffle.app.launcher.refreshNotifications
import com.riffle.app.launcher.refreshWidgetProviders
import com.riffle.app.launcher.rss.startFeedBackgroundSync
import com.riffle.app.launcher.search.wider.LocalWiderSearchHost
import com.riffle.app.launcher.search.wider.WiderSearchAccess
import com.riffle.app.launcher.startScreenContentProtectionSync
import com.riffle.app.launcher.startSystemUiSync
import com.riffle.app.launcher.startWallpaperOffsetSync
import com.riffle.app.launcher.widgetAddFailedText
import com.riffle.app.launcher.widgetSetUpGoneText
import com.riffle.app.launcher.widgets.PendingWidgetAddStep
import com.riffle.app.launcher.widgets.WidgetAddRecoveryResult
import com.riffle.app.launcher.widgets.WidgetBindPermissionResult
import com.riffle.app.launcher.widgets.WidgetConfigurationResult
import com.riffle.app.launcher.workspace.SourceAccessLaunchers
import com.riffle.app.launcher.workspace.SourcesHost
import com.riffle.core.domain.launcher.FirstRunStatus
import com.riffle.core.domain.launcher.HomeRoleStatus
import com.riffle.core.domain.launcher.OverlayDockPermissionStatus
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.AppProfile
import com.riffle.core.domain.launcher.cards.AdaptiveStageWindowLayout
import com.riffle.core.domain.launcher.home.HostedWidgetId
import com.riffle.core.domain.launcher.notifications.NotificationAccessStatus
import com.riffle.core.domain.launcher.widgets.WidgetProviderIdentity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions") // The activity owns the platform callbacks the launcher shell asks for.
class MainActivity : ComponentActivity() {
    private var adaptiveStageWindowLayout by mutableStateOf<AdaptiveStageWindowLayout?>(null)
    private val dependencies by lazy { MainActivityDependencies(this) }
    private val homeLayoutRepository get() = dependencies.homeLayoutRepository
    private val launcherSettingsRepository get() = dependencies.launcherSettingsRepository
    private val shellViewModel: LauncherShellViewModel by viewModels {
        LauncherShellViewModelFactory(
            firstRunRepository = dependencies.firstRunRepository,
            installedAppRepository = dependencies.installedAppRepository,
            appVisibilityRepository = dependencies.appVisibilityRepository,
            homeLayoutRepository = homeLayoutRepository,
            launcherSettingsRepository = launcherSettingsRepository,
            platformDependencies = dependencies.platformDependencies(),
        )
    }

    /** Built once, on first use, and kept for the process's activity. */
    private val sourcesRuntime by lazy {
        dependencies.sourcesRuntime { shellViewModel.state.value.launcherSettings }
    }
    private val sourcesHost by lazy {
        SourcesHost(
            workspaceVersion = dependencies.workspaceRepository.version,
            runtime = { sourcesRuntime },
            onRequestSourceAccess = { sourceId -> sourceAccessLaunchers.request(sourceId) },
        )
    }

    /**
     * The Stream (ADR 0003): sources, layouts and actions behind the surface that replaces Home. It shares the Sources
     * page's enablement and the Privacy page's content levels, and reaches access through the existing explicit flows.
     */
    private val streamHost by lazy {
        dependencies.streamHost(
            launcherSettings = { shellViewModel.state.value.launcherSettings },
            enablement = sourcesRuntime.enablement,
            contentPrivacy = sourcesRuntime.contentPrivacy,
            requestAccess = { sourceId -> sourceAccessLaunchers.request(sourceId) },
        )
    }

    /** The "Allow access" buttons lead only to the existing explicit user-initiated flows. */
    private val sourceAccessLaunchers by lazy {
        SourceAccessLaunchers(
            calendar = { launcherActionRouter.handle(LauncherShellAction.RequestCalendarAccess) },
            notificationAccess = { launcherActionRouter.handle(LauncherShellAction.RequestNotificationAccess) },
            usageAccess = {
                if (!AndroidUsageAccessSettingsAction(this).open()) {
                    Toast.makeText(this, "Usage access settings are unavailable on this device.", Toast.LENGTH_SHORT)
                        .show()
                }
            },
        )
    }

    /**
     * The four-step first-run set-up. Permissions go only through [sourceAccessLaunchers] (the existing explicit
     * flows), from an "Allow" tap in the Stream step.
     */
    private val onboardingHost by lazy {
        androidOnboardingHost(
            context = this,
            homeLayoutRuntime = dependencies.homeLayoutRuntime,
            workspaces = dependencies.workspaceRepository,
            launchPermission = { permission -> sourceAccessLaunchers.request(permission.source) },
        )
    }
    private val homeRoleGateway get() = dependencies.homeRoleGateway
    private val appLauncher get() = dependencies.appLauncher
    private val webSearchLauncher get() = dependencies.webSearchLauncher
    private val appVersionLabel by lazy {
        packageManager
            .getPackageInfo(packageName, 0)
            .let { packageInfo ->
                launcherVersionLabel(
                    versionName = packageInfo.versionName,
                    versionCode = packageInfo.longVersionCode,
                )
            }
    }
    private val appBuildIdentityLabel by lazy {
        launcherBuildIdentityLabel(
            appVersionLabel = appVersionLabel,
            packageName = packageName,
            buildType = packageName.launcherBuildTypeLabel(),
        )
    }
    private val appIconLoader get() = dependencies.appIconLoader
    private val packageChangeObserver by lazy {
        dependencies.packageChangeObserver { change ->
            handleAppCatalogChange(
                change = change,
                invalidateWidgetPreviews = dependencies.widgetPreviewImageLoader::invalidatePreviews,
                refreshInstalledApps = { shellViewModel.refreshInstalledApps() },
                refreshWidgetProviders = { shellViewModel.refreshWidgetProviders() },
                onConfirmedPackageRemoved = shellViewModel::onConfirmedPackageRemoved,
                onPackageInstalled = shellViewModel::onPackageInstalled,
            )
        }
    }
    private val wallpaperController get() = dependencies.wallpaperController
    private val wallpaperPickerGateway get() = dependencies.wallpaperPickerGateway
    private val notificationAccessGateway get() = dependencies.notificationAccessGateway
    private val calendarAccessGateway get() = dependencies.calendarAccessGateway
    private val calendarAccessChanges get() = dependencies.calendarAccessChanges
    private val overlayDockPermissionGateway get() = dependencies.overlayDockPermissionGateway
    private val overlayDockServiceController get() = dependencies.overlayDockServiceController
    private val activeNotificationRepository get() = dependencies.activeNotificationRepository
    private val homeLayoutDeviceClassObserver get() = dependencies.homeLayoutDeviceClassObserver
    private val activeNotificationRefreshCoordinator by lazy {
        dependencies.activeNotificationRefreshCoordinator(
            refreshNotifications = { shellViewModel.refreshNotifications() },
            refreshPlatformStatuses = ::refreshPlatformStatuses,
        )
    }
    private val backupDocumentHandler by lazy {
        dependencies.backupDocumentHandler { shellViewModel.state.value }
    }
    private val widgetHostGateway get() = dependencies.widgetHostGateway
    private val widgetBindingCoordinator get() = dependencies.widgetBindingCoordinator
    private val widgetAddRequestHandler by lazy {
        dependencies.widgetAddRequestHandler(
            selectedGrid = { shellViewModel.state.value.homeLayout.selectedPage.grid },
            completeWidgetAdd = shellViewModel::completeWidgetAdd,
            completeGlanceAdd = shellViewModel::completeGlanceWidgetAdd,
            completeGlanceStackAdd = shellViewModel::completeGlanceStackAdd,
            isProviderGone = { provider -> shellViewModel.state.value.isWidgetProviderGone(provider) },
        )
    }

    private val requestHomeRole =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) {
            shellViewModel.onDefaultHomeRequestReturned()
            refreshPlatformStatuses()
        }

    private val requestOverlayDockPermission =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) {
            refreshPlatformStatuses()
        }

    private val requestNotificationAccess =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) {
            refreshPlatformStatuses()
        }

    /** Wider search: the optional contacts and media permissions, asked only from the inline "Allow" row. */
    private val widerSearch = WiderSearchAccess(this)

    /** Only ever launched from an explicit user action via [calendarAccessCoordinator]; never at startup. */
    private val requestCalendarPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            calendarAccessGateway.recordRequestResult(granted)
            refreshPlatformStatuses()
        }

    private val calendarAccessCoordinator by lazy {
        CalendarAccessCoordinator(
            gateway = calendarAccessGateway,
            launchPermissionRequest = { requestCalendarPermission.launch(Manifest.permission.READ_CALENDAR) },
            openAppSettings = {
                val launched =
                    runCatching { startActivity(calendarAccessGateway.createAppSettingsIntent()) }.isSuccess
                if (!launched) {
                    Toast.makeText(this, "App settings are unavailable on this device.", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    private val requestWidgetBind =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            val expectedHostedWidgetId =
                widgetBindingCoordinator.pendingActivityResult
                    ?.takeIf { it.step == PendingWidgetAddStep.PERMISSION }
                    ?.hostedWidgetId
            if (expectedHostedWidgetId == null) {
                showWidgetAddRecoveryMessage()
                return@registerForActivityResult
            }
            val hostedWidgetId = result.hostedWidgetIdOr(expectedHostedWidgetId)
            val permissionResult =
                widgetBindingCoordinator.onPermissionResult(
                    hostedWidgetId = hostedWidgetId,
                    granted = result.resultCode == Activity.RESULT_OK,
                )
            when (permissionResult) {
                is WidgetBindPermissionResult.Bound ->
                    completeConfiguredWidgetAdd(permissionResult.action)

                is WidgetBindPermissionResult.RequiresConfiguration ->
                    launchWidgetConfiguration(permissionResult.hostedWidgetId)

                WidgetBindPermissionResult.Cancelled -> showWidgetAddRecoveryMessage()

                WidgetBindPermissionResult.Ignored,
                -> Unit
            }
        }

    private val completeConfiguredWidgetAdd: (HostedWidgetAddAction) -> Unit = { action ->
        when (
            val completion =
                shellViewModel.completeWidgetAdd(action)
                    .deleteHostedWidgetIdWhenRejected(
                        action,
                        dependencies.hostIdDeletion::ifAllowed,
                    )
        ) {
            is HostedWidgetAddCompletionResult.Placed ->
                completion.message?.let { message ->
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                }

            HostedWidgetAddCompletionResult.Rejected -> Unit
        }
    }

    private val requestWidgetConfiguration =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            val expectedHostedWidgetId =
                widgetBindingCoordinator.pendingActivityResult
                    ?.takeIf { it.step == PendingWidgetAddStep.CONFIGURATION }
                    ?.hostedWidgetId
            if (expectedHostedWidgetId == null) {
                showWidgetAddRecoveryMessage()
                return@registerForActivityResult
            }
            val hostedWidgetId = result.hostedWidgetIdOr(expectedHostedWidgetId)
            val configurationResult =
                widgetBindingCoordinator.onConfigurationResult(
                    hostedWidgetId = hostedWidgetId,
                    configured = result.resultCode == Activity.RESULT_OK,
                )
            when (configurationResult) {
                is WidgetConfigurationResult.Bound -> completeConfiguredWidgetAdd(configurationResult.action)
                WidgetConfigurationResult.Cancelled -> showWidgetAddRecoveryMessage()

                WidgetConfigurationResult.Ignored,
                -> Unit
            }
        }

    private val activityActionHandler by lazy {
        LauncherActivityActionHandler(
            requestDefaultHome = {
                defaultHomeRoleRequestHandler.request()
            },
            navigate = shellViewModel::onNavigationActionSelected,
            editHomePage = shellViewModel::onHomePageEdited,
            editHomeShortcut = shellViewModel::onHomeShortcutEdited,
            editDock = shellViewModel::onDockEdited,
        )
    }

    private val defaultHomeRoleRequestHandler by lazy {
        DefaultHomeRoleRequestHandler(
            requestStateCallbacks =
                HomeRoleRequestStateCallbacks(
                    canStartRequest = {
                        shellViewModel.state.value.firstRunStatus != FirstRunStatus.REQUESTING_HOME_ROLE
                    },
                    onRequestStarted = shellViewModel::onDefaultHomeRequestStarted,
                    onRequestLaunchFailed = shellViewModel::onDefaultHomeRequestLaunchFailed,
                ),
            createRequestIntent = homeRoleGateway::createResolvableHomeRoleRequestIntent,
            launchRequest = requestHomeRole::launch,
            refreshPlatformStatuses = ::refreshPlatformStatuses,
            showUnavailable = {
                Toast.makeText(this, "Home app settings are unavailable on this device.", Toast.LENGTH_SHORT).show()
            },
            logLaunchFailure = { failure ->
                Log.w(FOLDABLE_LAYOUT_LOG_TAG, "Home role request could not be launched", failure)
            },
        )
    }

    private val launcherActionRouter by lazy {
        LauncherActionRouter(
            activityActionHandler = activityActionHandler,
            notificationActionHandler =
                DefaultLauncherNotificationActionHandler(
                    notificationDismissalGateway = AndroidNotificationDismissalGateway,
                    refreshNotifications = { shellViewModel.refreshNotifications() },
                    canPerformStageAction = { key -> shellViewModel.state.value.canPerformStageAction(key) },
                    stageActionGateway = AndroidNotificationStageActionGateway,
                ),
            settingsActionHandler =
                DefaultLauncherSettingsActionHandler(
                    callbacks =
                        LauncherSettingsActionCallbacks(
                            applySettingsState = { action ->
                                shellViewModel.onLauncherSettingsActionSelected(action)
                                val wallpaperResult =
                                    wallpaperController.applySource(
                                        shellViewModel.state.value.launcherSettings.appearance.wallpaper.source,
                                    )
                                if (action is LauncherShellAction.SelectWallpaperSource) {
                                    wallpaperResult.fallbackWallpaperSourceAction()?.let { fallbackAction ->
                                        shellViewModel.onLauncherSettingsActionSelected(fallbackAction)
                                    }
                                    wallpaperResult.failureMessage()?.let { message ->
                                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                                syncOverlayDockService()
                            },
                            requestNotificationAccess = {
                                val launched =
                                    launchNotificationListenerSettings(
                                        candidates =
                                            notificationAccessGateway.createNotificationListenerSettingsIntents(),
                                        launch = requestNotificationAccess::launch,
                                    )
                                if (!launched) {
                                    Toast.makeText(
                                        this,
                                        "Notification access settings are unavailable on this device.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            requestOverlayDockPermission = {
                                val launched =
                                    runCatching {
                                        requestOverlayDockPermission.launch(
                                            overlayDockPermissionGateway.createOverlayPermissionSettingsIntent(),
                                        )
                                    }.isSuccess
                                if (!launched) {
                                    Toast.makeText(
                                        this,
                                        "Overlay permission settings are unavailable on this device.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            requestCalendarAccess = { calendarAccessCoordinator.request() },
                            requestUsageAccess = {
                                if (!AndroidUsageAccessSettingsAction(this).open()) {
                                    Toast.makeText(
                                        this,
                                        "Usage access settings are unavailable on this device.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            changeWallpaper = {
                                when (wallpaperPickerGateway.launchWallpaperPicker()) {
                                    WallpaperPickerLaunchResult.Launched -> Unit
                                    WallpaperPickerLaunchResult.Unavailable ->
                                        Toast.makeText(
                                            this,
                                            "No wallpaper picker is available on this device.",
                                            Toast.LENGTH_SHORT,
                                        ).show()

                                    WallpaperPickerLaunchResult.Failed ->
                                        Toast.makeText(
                                            this,
                                            "Wallpaper picker could not be opened.",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            },
                            exportBackup = {
                                // Starts reading stored workspace data while the file picker is open.
                                backupDocumentHandler.prepareExport()
                                createBackupDocument.launch(BACKUP_DOCUMENT_NAME)
                            },
                            importBackup = { openBackupDocument.launch(BACKUP_DOCUMENT_OPEN_MIME_TYPES) },
                            undoImportBackup = ::undoLastImport,
                            dismissImportUndo = { dependencies.beforeImportCopies.clear() },
                        ),
                ),
            appActionHandler =
                LauncherAppActionHandler(
                    callbacks =
                        LauncherAppActionCallbacks(
                            launch =
                                LauncherAppLaunchCallbacks(
                                    // S9: launching an app never switches the shown mode or workspace (#1323).
                                    launchApp = { action -> appLauncher.launch(action.identity) },
                                    launchAppShortcut = { action -> appLauncher.launchShortcut(action.shortcut) },
                                    searchWeb = { action -> webSearchLauncher.launch(action.query) },
                                    openAppInfo = { action -> appLauncher.openAppInfo(action.identity) },
                                    uninstallApp = { action -> appLauncher.uninstall(action.identity) },
                                ),
                            addAppToHome = { action -> shellViewModel.onAddAppToHome(action.app) },
                            requestAddWidget = ::handleWidgetAddRequest,
                            applyAppState = { action -> shellViewModel.onAppActionSelected(action) },
                            appListRefreshed = {
                                Toast.makeText(this, "App list refreshed", Toast.LENGTH_SHORT).show()
                            },
                        ),
                ),
        )
    }

    private val createBackupDocument =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument(BACKUP_DOCUMENT_MIME_TYPE),
        ) { uri ->
            uri?.let { selectedUri ->
                backupDocumentHandler
                    .exportBackup { contentResolver.openOutputStream(selectedUri) }
                    .message
                    .let { message -> Toast.makeText(this, message.textRes, Toast.LENGTH_SHORT).show() }
            }
        }

    private val openBackupDocument =
        registerForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            uri?.let { selectedUri ->
                val result =
                    backupDocumentHandler.importBackup {
                        contentResolver.openInputStream(selectedUri)
                    }
                if (applyImport(result)) {
                    // "Backup imported" with Undo is shown by Settings (the Undo window).
                    dependencies.beforeImportCopies.announceImport()
                } else {
                    Toast.makeText(this, result.message.textRes, Toast.LENGTH_SHORT).show()
                }
            }
        }

    /** Applies an imported document to the shell; false (and nothing changed) when the import did not happen. */
    private fun applyImport(result: LauncherBackupImportHandlingResult): Boolean =
        when (result) {
            is LauncherBackupImportHandlingResult.Imported -> {
                shellViewModel.onLauncherSettingsActionSelected(result.action)
                wallpaperController.applySource(
                    shellViewModel.state.value.launcherSettings.appearance.wallpaper.source,
                )
                syncOverlayDockService()
                true
            }

            is LauncherBackupImportHandlingResult.Failure -> false
        }

    /** Undo last import: the copy kept before it goes back through the same validated import, then is forgotten. */
    private fun undoLastImport() {
        val copies = dependencies.beforeImportCopies
        val result = backupDocumentHandler.importBackup(keepCopy = false) { copies.open() }
        if (applyImport(result)) {
            copies.clear()
            Toast.makeText(this, R.string.backup_import_undone_snackbar, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, result.message.textRes, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        StartupTimeline.mark(StartMilestones.ON_CREATE_ENTERED)
        // The launcher's own search offers every setting; its reducers have no context, so it reads text from here.
        SettingsTextHolder.install(applicationContext.resources)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A task rooted in a non-Home intent while this app is the Home app is a standard task, which the system's Home
        // gesture cannot animate to: give way to a real Home start before any start-up work (the view model reads).
        if (handOverMisrootedTaskToHome(this, isTaskRoot, intent) { homeRoleGateway.isDefaultHome() }) return
        wallpaperController.applySource(shellViewModel.state.value.launcherSettings.appearance.wallpaper.source)
        // Diagnostics only (Settings > About > After-update starts): what this start looked like.
        AfterUpdateProcess.start(this)
        activeNotificationRefreshCoordinator.start()
        lifecycle.addObserver(activeNotificationRefreshCoordinator)
        lifecycle.addObserver(packageChangeObserver)
        lifecycle.addObserver(widgetHostGateway)
        // Writes the home layout (and the placed-items pool, once the home renders from it) behind on stop, so
        // backgrounding never leaves an edit only in memory.
        lifecycle.addObserver(dependencies.homeLayoutRuntime)
        // The app pair experiment (Settings > About) reads what this window does after a launch.
        PairActivityHub.install(this)
        if (dependencies.homeLayoutRuntime.takeRecoveryNotice()) {
            Toast.makeText(this, POOL_HOME_RECOVERY_NOTICE, Toast.LENGTH_LONG).show()
        }
        showBlockedHomeEdits(dependencies.homeLayoutRuntime.readOnlyHome)
        refreshHomeLayoutDeviceClass(source = "onCreate")
        observeHomeLayoutDeviceClass()
        startSystemUiSync(shellViewModel.state)
        startScreenContentProtectionSync(shellViewModel.state)
        startFeedBackgroundSync(shellViewModel.state, dependencies.feedBackgroundRefreshScheduler)
        startWallpaperOffsetSync(
            state = shellViewModel.state,
            wallpaperController = wallpaperController,
        )

        composeLauncherShellAfterStatusRefresh(
            refreshStatuses = ::refreshPlatformStatuses,
            compose = {
                StartupTimeline.mark(StartMilestones.SET_CONTENT)
                setContent {
                    CompositionLocalProvider(
                        LocalFeedRefreshCoordinator provides dependencies.feedRefreshCoordinator,
                        LocalWiderSearchHost provides widerSearch.host,
                    ) {
                        LauncherShell(
                            viewModel = shellViewModel,
                            appVersionLabel = appVersionLabel,
                            appBuildIdentityLabel = appBuildIdentityLabel,
                            appIconLoader = appIconLoader,
                            widgetRenderers =
                                LauncherWidgetRenderers(
                                    viewFactory = widgetHostGateway,
                                    previewImageLoader = dependencies.widgetPreviewImageLoader,
                                ),
                            adaptiveStageWindowLayout = adaptiveStageWindowLayout,
                            sources = sourcesHost,
                            onboarding = onboardingHost,
                            stream = streamHost,
                            beforeImport = dependencies.beforeImportCopies,
                            onAction = launcherActionRouter::handle,
                        )
                    }
                }
            },
        )
        // S9: a cold start keeps the active workspace and its mode (#1323); the Return setting picks the page.
        if (shouldOpenDefaultHomeOnLaunch(intent.action, intent.categories)) {
            launcherActionRouter.handle(LauncherShellAction.OpenDefaultHome)
        }
    }

    override fun onResume() {
        super.onResume()
        shellViewModel.refreshInstalledApps()
        shellViewModel.refreshNotifications()
        shellViewModel.refreshWidgetProviders()
        refreshHomeLayoutDeviceClass(source = "onResume")
        refreshPlatformStatuses()
        when (val result = widgetBindingCoordinator.recoverPendingAdd()) {
            WidgetAddRecoveryResult.None -> Unit
            WidgetAddRecoveryResult.Cancelled -> showWidgetAddRecoveryMessage()
            is WidgetAddRecoveryResult.ResumeConfiguration -> launchWidgetConfiguration(result.hostedWidgetId)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AfterUpdateProcess.onNewIntent(intent)
        refreshPlatformStatuses()
        if (shouldOpenDefaultHomeOnLaunch(intent.action, intent.categories)) {
            // A Home press: back to Home's first page (closing the drawer, search and any overlay), then to the active
            // workspace's start page when it has one on a placed page (design 3.2, E2). It never changes the mode
            // or the workspace (#1323).
            launcherActionRouter.handle(LauncherShellAction.OpenDefaultHome)
            // Even when it is already selected: the pager may be on a workspace lens page and must come back.
            shellViewModel.workspaceStartPage()
                ?.let { page -> launcherActionRouter.handle(LauncherShellAction.SelectHomePage(page)) }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshHomeLayoutDeviceClass(source = "onConfigurationChanged")
    }

    private fun refreshPlatformStatuses() {
        // The person may have changed contacts or media access in system settings.
        widerSearch.host.onAccessMayHaveChanged()
        val notificationAccessStatus = notificationAccessGateway.getNotificationAccessStatus()
        val notificationAccessWasRevoked =
            shellViewModel.state.value.notificationAccessStatus == NotificationAccessStatus.REVOKED
        refreshLauncherPlatformStatuses(
            readHomeRoleStatus = homeRoleGateway::getHomeRoleStatus,
            notificationAccessStatus = notificationAccessStatus,
            overlayDockPermissionStatus = overlayDockPermissionGateway.getOverlayDockPermissionStatus(),
            publishStatuses = shellViewModel::onHomeRoleStatusChanged,
        )
        val calendarAccessStatus = calendarAccessGateway.status()
        shellViewModel.onCalendarAccessStatusChanged(calendarAccessStatus)
        calendarAccessChanges.onStatus(calendarAccessStatus)
        if (
            notificationAccessStatus == NotificationAccessStatus.REVOKED &&
            !notificationAccessWasRevoked
        ) {
            activeNotificationRepository.saveActiveNotifications(emptyList())
        }
        syncOverlayDockService()
    }

    private fun syncOverlayDockService() {
        overlayDockServiceController.sync(
            settings = shellViewModel.state.value.launcherSettings,
            permissionStatus = shellViewModel.state.value.overlayDockPermissionStatus,
        )
    }

    private fun refreshHomeLayoutDeviceClass(source: String) {
        startupPlatformValueOrNull {
            homeLayoutDeviceClassObserver.currentDeviceClassEvent(source)
        }?.let(::applyHomeLayoutDeviceClassEvent)
    }

    private fun observeHomeLayoutDeviceClass() {
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                startupPlatformFlow(homeLayoutDeviceClassObserver::deviceClassEvents)
                    .collect { event ->
                        event?.let(::applyHomeLayoutDeviceClassEvent)
                    }
            }
        }
    }

    private fun applyHomeLayoutDeviceClassEvent(event: HomeLayoutDeviceClassEvent) {
        Log.i(FOLDABLE_LAYOUT_LOG_TAG, event.logText)
        adaptiveStageWindowLayout = event.adaptiveStageWindowLayout
        shellViewModel.onHomePageEdited(
            LauncherShellAction.SelectHomeLayoutDeviceClass(
                deviceClass = event.selection.activeDeviceClass,
                availableDeviceClasses = event.selection.availableDeviceClasses,
            ),
        )
    }

    private fun handleWidgetAddRequest(action: LauncherShellAction.RequestAddWidget) {
        when (val result = widgetAddRequestHandler.handle(action)) {
            LauncherWidgetAddHandlingResult.Cancelled ->
                Toast.makeText(this, widgetAddFailedText(action), Toast.LENGTH_SHORT).show()

            LauncherWidgetAddHandlingResult.ProviderGone ->
                Toast.makeText(this, widgetSetUpGoneText(action), Toast.LENGTH_SHORT).show()

            is LauncherWidgetAddHandlingResult.Completed ->
                result.message?.let { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }

            is LauncherWidgetAddHandlingResult.RequiresPermission ->
                launchWidgetBind(result.hostedWidgetId, result.provider)

            is LauncherWidgetAddHandlingResult.RequiresConfiguration ->
                launchWidgetConfiguration(result.hostedWidgetId)
        }
    }

    private val launchWidgetBind: (HostedWidgetId, WidgetProviderIdentity) -> Unit =
        { hostedWidgetId, provider ->
            runCatching {
                requestWidgetBind.launch(widgetHostGateway.createBindHostedWidgetIntent(hostedWidgetId, provider))
            }.onFailure {
                widgetBindingCoordinator.onPermissionResult(hostedWidgetId, granted = false)
                showWidgetAddRecoveryMessage()
            }
        }

    private val launchWidgetConfiguration: (HostedWidgetId) -> Unit = { hostedWidgetId ->
        runCatching {
            requestWidgetConfiguration.launch(widgetHostGateway.createConfigureHostedWidgetIntent(hostedWidgetId))
        }.onFailure {
            widgetBindingCoordinator.onConfigurationResult(hostedWidgetId, configured = false)
            showWidgetAddRecoveryMessage()
        }
    }

    private val showWidgetAddRecoveryMessage = {
        Toast.makeText(this, "Widget setup was cancelled. Try again.", Toast.LENGTH_SHORT).show()
    }
}

internal fun shouldOpenDefaultHomeOnLaunch(
    action: String?,
    categories: Set<String>?,
): Boolean =
    isLauncherHomeIntent(
        action = action,
        categories = categories,
    )

internal fun composeLauncherShellAfterStatusRefresh(
    refreshStatuses: () -> Unit,
    compose: () -> Unit,
) {
    refreshStatuses()
    compose()
}

internal fun refreshLauncherPlatformStatuses(
    readHomeRoleStatus: () -> HomeRoleStatus,
    notificationAccessStatus: NotificationAccessStatus,
    overlayDockPermissionStatus: OverlayDockPermissionStatus,
    publishStatuses: (
        homeRoleStatus: HomeRoleStatus,
        notificationAccessStatus: NotificationAccessStatus,
        overlayDockPermissionStatus: OverlayDockPermissionStatus,
    ) -> Unit,
) {
    publishStatuses(
        startupPlatformValue(
            fallback = HomeRoleStatus.UNKNOWN,
            read = readHomeRoleStatus,
        ),
        notificationAccessStatus,
        overlayDockPermissionStatus,
    )
}

private const val BACKUP_DOCUMENT_MIME_TYPE = "application/json"
private const val BACKUP_DOCUMENT_NAME = "riffle-backup.json"
private const val FOLDABLE_LAYOUT_LOG_TAG = "RiffleFoldableLayout"

private fun androidx.activity.result.ActivityResult.hostedWidgetIdOr(fallback: HostedWidgetId): HostedWidgetId {
    val value = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    val returnedHostedWidgetId =
        value
            ?.takeIf { it != AppWidgetManager.INVALID_APPWIDGET_ID }
            ?.let(::HostedWidgetId)
    return resolveHostedWidgetResultId(returnedHostedWidgetId, fallback)
}

internal fun resolveHostedWidgetResultId(
    returnedHostedWidgetId: HostedWidgetId?,
    expectedHostedWidgetId: HostedWidgetId,
): HostedWidgetId = returnedHostedWidgetId ?: expectedHostedWidgetId

internal fun <Value> startupPlatformValue(
    fallback: Value,
    read: () -> Value,
): Value =
    runCatching(read).getOrElse { failure ->
        if (failure is CancellationException) throw failure
        fallback
    }

internal fun <Value> startupPlatformValueOrNull(read: () -> Value?): Value? =
    runCatching(read).getOrElse { failure ->
        if (failure is CancellationException) throw failure
        null
    }

internal fun <Value> startupPlatformFlow(read: () -> Flow<Value>): Flow<Value> = flow { emitAll(read()) }.catch { }

internal fun handleAppCatalogChange(
    change: AppCatalogChange,
    invalidateWidgetPreviews: () -> Unit,
    refreshInstalledApps: () -> Unit,
    refreshWidgetProviders: () -> Unit,
    onConfirmedPackageRemoved: (AppPackageName, AppProfile) -> Unit,
    onPackageInstalled: (AppPackageName, AppProfile) -> Unit = { _, _ -> refreshInstalledApps() },
) {
    invalidateWidgetPreviews()
    when (change) {
        AppCatalogChange.Refresh -> refreshInstalledApps()
        is AppCatalogChange.PackageRemoved -> onConfirmedPackageRemoved(change.packageName, change.profile)
        // Refreshes the app list too, then places the new app where a workspace asks for it.
        is AppCatalogChange.PackageAdded -> onPackageInstalled(change.packageName, change.profile)
    }
    refreshWidgetProviders()
}

private fun String.launcherBuildTypeLabel(): String =
    when {
        endsWith(".debug") -> "debug"
        else -> "release"
    }

private val BACKUP_DOCUMENT_OPEN_MIME_TYPES =
    arrayOf(
        BACKUP_DOCUMENT_MIME_TYPE,
        "text/*",
        "application/octet-stream",
    )
