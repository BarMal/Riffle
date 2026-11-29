package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.AppShortcut
import com.riffle.core.domain.launcher.apps.AppShortcutId
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.dock.PairApp
import com.riffle.core.domain.launcher.dock.PairLaunch
import com.riffle.core.domain.launcher.home.DockModel
import com.riffle.core.domain.launcher.home.GridDimensions
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.LauncherPage
import com.riffle.core.domain.launcher.home.LauncherPageId
import com.riffle.core.domain.launcher.home.LauncherViewMode
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class SummonAppShortcutEntriesTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val mail = app("mail")
    private val maps = app("maps")
    private val compose = AppShortcut(AppShortcutId("compose"), mail, "Compose")

    private val layout =
        HomeLayout(
            viewMode = LauncherViewMode.STANDARD_APP_DRAWER,
            pages = listOf(LauncherPage(LauncherPageId("p0"), grid = GridDimensions(4, 5))),
            selectedPageId = LauncherPageId("p0"),
            dock = DockModel(capacity = 4, items = emptyList()),
        )

    private fun level(
        vararg shortcuts: SummonShortcut,
        offered: List<AppShortcut> = listOf(compose),
    ) = SummonRingModel
        .from(
            settings = SummonSettings(slots = shortcuts.map(SummonSlot::Shortcut)),
            layout = layout,
            installed = listOf(InstalledApp(mail, "Mail"), InstalledApp(maps, "Maps")),
            glanceLabel = { "" },
            favouritesLabel = "Favourites",
            extras =
                SummonRingExtras(
                    shortcuts = SummonShortcutSource(appShortcuts = mapOf(mail to offered), label = { "label" }),
                ),
        ).level(emptyList())

    @Test
    fun aPairOpensBothAppsSideBySideAndShowsBothIcons() {
        val entry = level(SummonShortcut.Pair(mail, maps)).single() as SummonEntry.Action
        assertEquals(mail, entry.app)
        assertEquals(maps, entry.secondApp)
        assertEquals(
            LauncherShellAction.LaunchAppPair(PairLaunch(PairApp(mail, "Mail"), PairApp(maps, "Maps"))),
            entry.action,
        )
    }

    @Test
    fun aPairWithAnAppThatIsGoneIsLeftOff() {
        assertEquals(emptyList<SummonEntry>(), level(SummonShortcut.Pair(mail, app("gone"))))
    }

    @Test
    fun anAppShortcutRunsWhatTheAppOffersNowUnderItsCurrentName() {
        val renamed = compose.copy(shortLabel = "New message")
        val entry =
            level(SummonShortcut.AppAction(mail, "compose", "Compose"), offered = listOf(renamed)).single()
                as SummonEntry.Action
        assertEquals(mail, entry.app)
        assertEquals("New message", entry.label)
        assertEquals(LauncherShellAction.LaunchAppShortcut(renamed), entry.action)
    }

    @Test
    fun anAppShortcutTheAppNoLongerOffersOrHasTurnedOffIsLeftOff() {
        val saved = SummonShortcut.AppAction(mail, "compose", "Compose")
        assertEquals(emptyList<SummonEntry>(), level(saved, offered = emptyList()))
        assertEquals(emptyList<SummonEntry>(), level(saved, offered = listOf(compose.copy(enabled = false))))
    }
}
