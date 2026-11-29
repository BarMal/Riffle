package com.riffle.app.launcher.summon

import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonDirectionsDraftTest {
    private val found = GeoPoint(51.5, -0.12)
    private val draft = SummonDirectionsDraft("Home", "1 High St", DirectionsApp.GOOGLE_MAPS, TravelMode.WALK, "")

    @Test
    fun anAddressIsLookedUpUnlessCoordinatesWereTyped() {
        assertTrue(draft.needsLookup())
        assertFalse(draft.copy(coordinates = "51.5, -0.12").needsLookup())
        assertFalse(draft.copy(address = " ").needsLookup())
    }

    @Test
    fun whereTheAddressWasFoundIsKept() {
        assertEquals(
            SummonDirectionsOutcome.Ready(
                SummonShortcut.Directions("Home", "1 High St", found, DirectionsApp.GOOGLE_MAPS, TravelMode.WALK),
            ),
            draft.finish(found),
        )
    }

    @Test
    fun googleMapsGoesByTheAddressWhenItCannotBeFound() {
        val ready = draft.finish(null) as SummonDirectionsOutcome.Ready
        assertEquals(null, ready.shortcut.point)
    }

    @Test
    fun citymapperNeedsCoordinatesWhenTheAddressCannotBeFound() {
        val citymapper = draft.copy(app = DirectionsApp.CITYMAPPER)
        assertEquals(SummonDirectionsOutcome.NeedsCoordinates, citymapper.finish(null))
        val typed = citymapper.copy(coordinates = "51.5, -0.12").finish(null) as SummonDirectionsOutcome.Ready
        assertEquals(found, typed.shortcut.point)
    }

    @Test
    fun typedCoordinatesMustReadAndAnAddressIsNeeded() {
        assertEquals(SummonDirectionsOutcome.BadCoordinates, draft.copy(coordinates = "here").finish(null))
        assertEquals(SummonDirectionsOutcome.NeedsAddress, draft.copy(address = "  ").finish(found))
    }

    @Test
    fun aDraftStartsFromTheDirectionsBeingEdited() {
        val saved = SummonShortcut.Directions("Work", "2 Low Rd", found, DirectionsApp.CITYMAPPER, TravelMode.TRANSIT)
        assertEquals(
            SummonDirectionsDraft("Work", "2 Low Rd", DirectionsApp.CITYMAPPER, TravelMode.TRANSIT, "51.5, -0.12"),
            SummonDirectionsDraft.of(saved),
        )
    }
}
