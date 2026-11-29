package com.riffle.app.launcher.summon

import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.TravelMode
import com.riffle.core.domain.launcher.summon.parseGeoPoint

/** Directions as the form holds them; [coordinates] is typed text, blank to look the address up. */
internal data class SummonDirectionsDraft(
    val name: String,
    val address: String,
    val app: DirectionsApp,
    val mode: TravelMode,
    val coordinates: String,
) {
    fun needsLookup(): Boolean = coordinates.isBlank() && address.isNotBlank()

    /** The directions to save, given where the address was [found] (null: not looked up, or not found). */
    fun finish(found: GeoPoint?): SummonDirectionsOutcome {
        val point = if (coordinates.isBlank()) found else parseGeoPoint(coordinates)
        return when {
            address.isBlank() -> SummonDirectionsOutcome.NeedsAddress
            coordinates.isNotBlank() && point == null -> SummonDirectionsOutcome.BadCoordinates
            point == null && app == DirectionsApp.CITYMAPPER -> SummonDirectionsOutcome.NeedsCoordinates
            else ->
                SummonDirectionsOutcome.Ready(
                    SummonShortcut.Directions(name.trim(), address.trim(), point, app, mode),
                )
        }
    }

    companion object {
        fun new(name: String): SummonDirectionsDraft =
            SummonDirectionsDraft(name, "", DirectionsApp.GOOGLE_MAPS, TravelMode.DRIVE, "")

        fun of(directions: SummonShortcut.Directions): SummonDirectionsDraft =
            SummonDirectionsDraft(
                directions.name,
                directions.address,
                directions.app,
                directions.mode,
                directions.point?.let { "${it.latitude}, ${it.longitude}" }.orEmpty(),
            )
    }
}

internal sealed interface SummonDirectionsOutcome {
    data class Ready(val shortcut: SummonShortcut.Directions) : SummonDirectionsOutcome

    data object NeedsAddress : SummonDirectionsOutcome

    data object BadCoordinates : SummonDirectionsOutcome

    /** Citymapper only takes coordinates, and the address could not be found. */
    data object NeedsCoordinates : SummonDirectionsOutcome
}
