package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.home.DockModel
import com.riffle.core.domain.launcher.home.GridDimensions
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.LauncherPage
import com.riffle.core.domain.launcher.home.LauncherPageId
import com.riffle.core.domain.launcher.home.LauncherViewMode
import com.riffle.core.domain.launcher.summon.CITYMAPPER_PACKAGE
import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GOOGLE_MAPS_PACKAGE
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonRifflePlace
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.TravelMode
import com.riffle.core.domain.launcher.summon.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummonShortcutEntriesTest {
    private val maps = AppIdentity(AppPackageName(GOOGLE_MAPS_PACKAGE), AppActivityName("$GOOGLE_MAPS_PACKAGE.Main"))

    private val layout =
        HomeLayout(
            viewMode = LauncherViewMode.STANDARD_APP_DRAWER,
            pages = listOf(LauncherPage(LauncherPageId("p0"), grid = GridDimensions(4, 5))),
            selectedPageId = LauncherPageId("p0"),
            dock = DockModel(capacity = 4, items = emptyList()),
        )

    private val home =
        SummonShortcut.Directions(
            "Home",
            "1 High St",
            GeoPoint(51.5, -0.1),
            DirectionsApp.GOOGLE_MAPS,
            TravelMode.DRIVE,
        )

    private fun level(
        vararg shortcuts: SummonShortcut,
        places: Set<SummonRifflePlace> = SummonRifflePlace.entries.toSet(),
    ) = SummonRingModel
        .from(
            settings = SummonSettings(slots = shortcuts.map(SummonSlot::Shortcut)),
            layout = layout,
            installed = listOf(InstalledApp(maps, "Maps")),
            glanceLabel = { "" },
            favouritesLabel = "Favourites",
            extras = SummonRingExtras(shortcuts = SummonShortcutSource(places = places, label = { "label" })),
        ).level(emptyList())

    @Test
    fun aRifflePlaceOpensThatPlace() {
        val entries =
            level(*SummonRifflePlace.entries.map(SummonShortcut::Place).toTypedArray()).map {
                (it as SummonEntry.Action).action
            }
        assertEquals(
            listOf(
                LauncherShellAction.OpenSearch,
                LauncherShellAction.OpenAppDrawer,
                LauncherShellAction.OpenStream,
                LauncherShellAction.OpenSettings,
            ),
            entries,
        )
    }

    @Test
    fun aPlaceThatIsSwitchedOffIsLeftOff() {
        val entries = level(SummonShortcut.Place(SummonRifflePlace.LIBRARY), places = setOf(SummonRifflePlace.SEARCH))
        assertEquals(emptyList<SummonEntry>(), entries)
    }

    @Test
    fun directionsShowTheMapsAppsIconAndOpenItsLink() {
        val entry = level(home).single() as SummonEntry.Action
        assertEquals(maps, entry.app)
        assertEquals("label", entry.label)
        assertEquals(LauncherShellAction.OpenSummonLink(home.launch()!!), entry.action)
    }

    @Test
    fun directionsInAMapsAppThatIsNotInstalledStillOpenWithoutItsIcon() {
        val citymapper = home.copy(app = DirectionsApp.CITYMAPPER)
        val entry = level(citymapper).single() as SummonEntry.Action
        assertNull(entry.app)
        assertEquals(CITYMAPPER_PACKAGE, (entry.action as LauncherShellAction.OpenSummonLink).launch.packageName)
    }

    @Test
    fun aShortcutWithNowhereToGoIsLeftOff() {
        val nowhere = home.copy(app = DirectionsApp.CITYMAPPER, point = null)
        assertEquals(emptyList<SummonEntry>(), level(nowhere, SummonShortcut.Link("Empty", " ")))
    }
}
