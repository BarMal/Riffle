package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity
import java.net.URLEncoder

const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
const val CITYMAPPER_PACKAGE = "com.citymapper.app.release"

private const val MAX_LATITUDE = 90.0
private const val MAX_LONGITUDE = 180.0

/** Something Riffle itself does from the ring: a place it opens, or a change to the launcher. Stored by name. */
enum class SummonLauncherAction {
    SEARCH,
    LIBRARY,
    STREAM,
    SETTINGS,
    SUMMON_SETTINGS,
    TURN_OFF_SUMMON,
    CHANGE_WALLPAPER,

    /** Shows or hides a docked Dock; offered only while the Dock is docked. */
    TOGGLE_DOCK,
}

enum class DirectionsApp { GOOGLE_MAPS, CITYMAPPER }

/** How to travel; Citymapper picks its own, so only Google Maps reads it. */
enum class TravelMode { DRIVE, TRANSIT, WALK, CYCLE }

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

/** Something a ring item does other than open an app: everything it needs is stored on it, and stays on the phone. */
sealed interface SummonShortcut {
    data class Launcher(val action: SummonLauncherAction) : SummonShortcut

    /**
     * Directions to [address], named [name] on the ring. [point] is where [address] was found when it was saved:
     * Citymapper only takes coordinates, so without one it has nowhere to go.
     */
    data class Directions(
        val name: String,
        val address: String,
        val point: GeoPoint?,
        val app: DirectionsApp,
        val mode: TravelMode,
    ) : SummonShortcut

    /** Any link or app URI, opened by whatever handles it. */
    data class Link(
        val name: String,
        val uri: String,
    ) : SummonShortcut

    /** Two apps opened side by side, [first] on the start (left) pane. */
    data class Pair(
        val first: AppIdentity,
        val second: AppIdentity,
    ) : SummonShortcut

    /**
     * One of [app]'s own shortcuts, by the id the app gives it. [label] is its name when it was added; the ring shows
     * what the app calls it now, and leaves it off once the app no longer offers it.
     */
    data class AppAction(
        val app: AppIdentity,
        val shortcutId: String,
        val label: String,
    ) : SummonShortcut
}

/** A URI to view, in [packageName] when set; [fallbackUri] (in anything) when that app cannot take it. */
data class SummonLaunch(
    val uri: String,
    val packageName: String?,
    val fallbackUri: String?,
)

fun SummonShortcut.Link.launch(): SummonLaunch? =
    uri.trim().takeIf {
        it.isNotEmpty()
    }?.let { SummonLaunch(it, null, null) }

fun SummonShortcut.Directions.launch(): SummonLaunch? =
    when (app) {
        DirectionsApp.GOOGLE_MAPS -> googleMaps()
        DirectionsApp.CITYMAPPER -> point?.let { citymapper(it) }
    }

private fun SummonShortcut.Directions.googleMaps(): SummonLaunch {
    val destination = encode(address.trim())
    val routes = "https://www.google.com/maps/dir/?api=1&destination=$destination&travelmode=${mode.googleTravelMode}"
    // Google Maps navigates turn by turn for every mode but public transport, for which it shows the routes.
    return if (mode == TravelMode.TRANSIT) {
        SummonLaunch(routes, GOOGLE_MAPS_PACKAGE, routes)
    } else {
        SummonLaunch(
            "google.navigation:q=$destination&mode=${mode.googleNavigationMode}",
            GOOGLE_MAPS_PACKAGE,
            "$routes&dir_action=navigate",
        )
    }
}

private fun SummonShortcut.Directions.citymapper(point: GeoPoint): SummonLaunch {
    val uri =
        "https://citymapper.com/directions?endcoord=${encode("${point.latitude},${point.longitude}")}" +
            "&endname=${encode(name.trim())}&endaddress=${encode(address.trim())}"
    return SummonLaunch(uri, CITYMAPPER_PACKAGE, uri)
}

private val TravelMode.googleNavigationMode: String
    get() =
        when (this) {
            TravelMode.DRIVE, TravelMode.TRANSIT -> "d"
            TravelMode.WALK -> "w"
            TravelMode.CYCLE -> "b"
        }

private val TravelMode.googleTravelMode: String
    get() =
        when (this) {
            TravelMode.DRIVE -> "driving"
            TravelMode.TRANSIT -> "transit"
            TravelMode.WALK -> "walking"
            TravelMode.CYCLE -> "bicycling"
        }

private fun encode(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name())

/** "latitude, longitude" as typed; null unless both are numbers on the globe. */
fun parseGeoPoint(text: String): GeoPoint? {
    val parts = text.split(',').map { it.trim().toDoubleOrNull() }
    val latitude = parts.getOrNull(0)
    val longitude = parts.getOrNull(1)
    return if (parts.size != 2 || latitude == null || longitude == null) {
        null
    } else {
        GeoPoint(latitude, longitude).takeIf {
            latitude in -MAX_LATITUDE..MAX_LATITUDE && longitude in -MAX_LONGITUDE..MAX_LONGITUDE
        }
    }
}
