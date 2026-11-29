package com.riffle.core.domain.launcher.summon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummonShortcutsTest {
    private val home = GeoPoint(51.5007, -0.1246)

    private fun directions(
        app: DirectionsApp,
        mode: TravelMode = TravelMode.DRIVE,
        point: GeoPoint? = home,
    ) = SummonShortcut.Directions(
        name = "Home",
        address = "Westminster, London SW1A 0AA",
        point = point,
        app = app,
        mode = mode,
    )

    @Test
    fun googleMapsNavigatesToTheAddressInTheChosenMode() {
        val launch = directions(DirectionsApp.GOOGLE_MAPS, TravelMode.WALK).launch()!!
        assertEquals("google.navigation:q=Westminster%2C+London+SW1A+0AA&mode=w", launch.uri)
        assertEquals(GOOGLE_MAPS_PACKAGE, launch.packageName)
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=Westminster%2C+London+SW1A+0AA" +
                "&travelmode=walking&dir_action=navigate",
            launch.fallbackUri,
        )
    }

    @Test
    fun googleMapsByPublicTransportShowsTheRoutesSinceItCannotNavigateThem() {
        val launch = directions(DirectionsApp.GOOGLE_MAPS, TravelMode.TRANSIT).launch()!!
        val routes =
            "https://www.google.com/maps/dir/?api=1&destination=Westminster%2C+London+SW1A+0AA&travelmode=transit"
        assertEquals(routes, launch.uri)
        assertEquals(GOOGLE_MAPS_PACKAGE, launch.packageName)
        assertEquals(routes, launch.fallbackUri)
    }

    @Test
    fun citymapperGoesToTheCoordinatesAndNamesThem() {
        val launch = directions(DirectionsApp.CITYMAPPER).launch()!!
        assertEquals(
            "https://citymapper.com/directions?endcoord=51.5007%2C-0.1246&endname=Home" +
                "&endaddress=Westminster%2C+London+SW1A+0AA",
            launch.uri,
        )
        assertEquals(CITYMAPPER_PACKAGE, launch.packageName)
        assertEquals(launch.uri, launch.fallbackUri)
    }

    @Test
    fun citymapperCannotGoAnywhereWithoutCoordinates() {
        assertNull(directions(DirectionsApp.CITYMAPPER, point = null).launch())
    }

    @Test
    fun aLinkOpensAsWrittenInWhateverHandlesIt() {
        val launch = SummonShortcut.Link("Timer", "  clock://timer?minutes=5 ").launch()!!
        assertEquals(SummonLaunch("clock://timer?minutes=5", packageName = null, fallbackUri = null), launch)
        assertNull(SummonShortcut.Link("Nothing", "   ").launch())
    }

    @Test
    fun coordinatesAreReadAsLatitudeCommaLongitude() {
        assertEquals(home, parseGeoPoint(" 51.5007, -0.1246 "))
        assertEquals(home, parseGeoPoint("51.5007,-0.1246"))
        assertNull(parseGeoPoint("51.5007"))
        assertNull(parseGeoPoint("north, south"))
        assertNull(parseGeoPoint("91, 0"))
        assertNull(parseGeoPoint("0, 181"))
    }

    @Test
    fun aShortcutCanBeSwappedForAnEditedOneWhereItStands() {
        val old = SummonSlot.Shortcut(SummonShortcut.Link("Old", "https://example.com"))
        val new = SummonSlot.Shortcut(SummonShortcut.Link("New", "https://example.org"))
        val other = SummonSlot.Shortcut(SummonShortcut.Launcher(SummonLauncherAction.SEARCH))
        val id = SummonCollectionId("c")
        val settings =
            SummonSettings(
                slots = listOf(other, old),
                collections = listOf(SummonCollection(id, "C", listOf(old, other))),
            )
        assertEquals(listOf(other, new), settings.withItemReplacedIn(SummonDestination.Ring, 1, new).slots)
        val inCollection = settings.withItemReplacedIn(SummonDestination.InCollection(id), 0, new)
        assertEquals(listOf(new, other), inCollection.collection(id)!!.items)
        assertEquals(settings, settings.withItemReplacedIn(SummonDestination.Ring, 5, new))
    }
}
