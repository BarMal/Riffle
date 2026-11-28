package com.riffle.app.launcher

import com.riffle.core.domain.launcher.settings.HapticFeedbackStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSettingsActionHandlerTest {
    @Test
    fun handlesSettingsStateActions() {
        val calls = mutableListOf<LauncherShellAction>()
        val handler =
            handler(
                callbacks =
                    callbacks(
                        applySettingsState = calls::add,
                    ),
            )
        val action = LauncherShellAction.SelectHapticFeedbackStrength(HapticFeedbackStrength.LIGHT)

        assertTrue(handler.handle(action))

        assertEquals(listOf(action), calls)
    }

    @Test
    fun handlesSettingsSideEffects() {
        val calls = mutableListOf<String>()
        val handler =
            handler(
                callbacks =
                    callbacks(
                        requestNotificationAccess = { calls += "notifications" },
                        requestOverlayDockPermission = { calls += "overlay" },
                        changeWallpaper = { calls += "wallpaper" },
                        exportBackup = { calls += "export" },
                        importBackup = { calls += "import" },
                    ),
            )

        assertTrue(handler.handle(LauncherShellAction.RequestNotificationAccess))
        assertTrue(handler.handle(LauncherShellAction.RequestOverlayDockPermission))
        assertTrue(handler.handle(LauncherShellAction.ChangeWallpaper))
        assertTrue(handler.handle(LauncherShellAction.ExportLauncherBackup))
        assertTrue(handler.handle(LauncherShellAction.RequestImportLauncherBackup))

        assertEquals(listOf("notifications", "overlay", "wallpaper", "export", "import"), calls)
    }

    @Test
    fun calendarAccessIsRequestedOnlyWhenTheActionIsHandled() {
        var requests = 0
        val handler = handler(callbacks = callbacks().copy(requestCalendarAccess = { requests++ }))

        assertEquals(0, requests)
        assertTrue(handler.handle(LauncherShellAction.RequestCalendarAccess))
        assertEquals(1, requests)
    }

    @Test
    fun usageAccessIsRequestedOnlyWhenTheActionIsHandled() {
        var requests = 0
        val handler = handler(callbacks = callbacks().copy(requestUsageAccess = { requests++ }))

        assertEquals(0, requests)
        assertTrue(handler.handle(LauncherShellAction.RequestUsageAccess))
        assertEquals(1, requests)
    }

    @Test
    fun ignoresNonSettingsActions() {
        val handler = handler()

        assertFalse(handler.handle(LauncherShellAction.RefreshInstalledApps))
    }

    private fun handler(callbacks: LauncherSettingsActionCallbacks = callbacks()): LauncherSettingsActionHandler =
        DefaultLauncherSettingsActionHandler(callbacks = callbacks)

    private fun callbacks(
        applySettingsState: (LauncherShellAction) -> Unit = {},
        requestNotificationAccess: () -> Unit = {},
        requestOverlayDockPermission: () -> Unit = {},
        changeWallpaper: () -> Unit = {},
        exportBackup: () -> Unit = {},
        importBackup: () -> Unit = {},
    ): LauncherSettingsActionCallbacks =
        LauncherSettingsActionCallbacks(
            applySettingsState = applySettingsState,
            requestNotificationAccess = requestNotificationAccess,
            requestOverlayDockPermission = requestOverlayDockPermission,
            changeWallpaper = changeWallpaper,
            exportBackup = exportBackup,
            importBackup = importBackup,
        )
}
