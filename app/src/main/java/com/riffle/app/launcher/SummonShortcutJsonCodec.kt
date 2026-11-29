package com.riffle.app.launcher

import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonRifflePlace
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.TravelMode
import org.json.JSONObject

// The `type` strings are stored contracts, as the slot kinds are: never rename one, only add.
private const val SHORTCUT_PLACE = "place"
private const val SHORTCUT_DIRECTIONS = "directions"
private const val SHORTCUT_LINK = "link"

// Enum values are stored by name: like the kinds, never rename one.
internal fun encodeSummonShortcut(shortcut: SummonShortcut): JSONObject =
    when (shortcut) {
        is SummonShortcut.Place -> JSONObject().put("type", SHORTCUT_PLACE).put("place", shortcut.place.name)
        is SummonShortcut.Directions ->
            JSONObject()
                .put("type", SHORTCUT_DIRECTIONS)
                .put("name", shortcut.name)
                .put("address", shortcut.address)
                .put("app", shortcut.app.name)
                .put("mode", shortcut.mode.name)
                .apply { shortcut.point?.let { put("latitude", it.latitude).put("longitude", it.longitude) } }
        is SummonShortcut.Link ->
            JSONObject()
                .put("type", SHORTCUT_LINK)
                .put("name", shortcut.name)
                .put("uri", shortcut.uri)
    }

internal fun JSONObject.toSummonShortcut(): SummonShortcut? =
    when (optString("type")) {
        SHORTCUT_PLACE -> enumNamed<SummonRifflePlace>(optString("place"))?.let(SummonShortcut::Place)
        SHORTCUT_DIRECTIONS -> toDirections()
        SHORTCUT_LINK -> optString("uri").takeIf(String::isNotBlank)?.let { SummonShortcut.Link(optString("name"), it) }
        else -> null
    }

private fun JSONObject.toDirections(): SummonShortcut.Directions? {
    val app = enumNamed<DirectionsApp>(optString("app"))
    val mode = enumNamed<TravelMode>(optString("mode"))
    val point =
        if (has("latitude") && has("longitude")) GeoPoint(optDouble("latitude"), optDouble("longitude")) else null
    return if (app == null || mode == null) {
        null
    } else {
        SummonShortcut.Directions(optString("name"), optString("address"), point, app, mode)
    }
}

private inline fun <reified E : Enum<E>> enumNamed(name: String): E? = enumValues<E>().firstOrNull { it.name == name }
