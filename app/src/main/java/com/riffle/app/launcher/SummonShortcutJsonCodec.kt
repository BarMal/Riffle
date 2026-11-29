package com.riffle.app.launcher

import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonLauncherAction
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.TravelMode
import org.json.JSONObject

// The `type` strings are stored contracts, as the slot kinds are: never rename one, only add.
// Launcher actions were first called places; their stored type and field keep that name.
private const val SHORTCUT_PLACE = "place"
private const val SHORTCUT_DIRECTIONS = "directions"
private const val SHORTCUT_LINK = "link"
private const val SHORTCUT_PAIR = "pair"
private const val SHORTCUT_APP_ACTION = "app_action"

// Enum values are stored by name: like the kinds, never rename one.
internal fun encodeSummonShortcut(shortcut: SummonShortcut): JSONObject =
    when (shortcut) {
        is SummonShortcut.Launcher -> JSONObject().put("type", SHORTCUT_PLACE).put("place", shortcut.action.name)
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
        is SummonShortcut.Pair ->
            JSONObject()
                .put("type", SHORTCUT_PAIR)
                .put("first", encodeAppIdentity(shortcut.first))
                .put("second", encodeAppIdentity(shortcut.second))
        is SummonShortcut.AppAction ->
            JSONObject()
                .put("type", SHORTCUT_APP_ACTION)
                .put("app", encodeAppIdentity(shortcut.app))
                .put("id", shortcut.shortcutId)
                .put("label", shortcut.label)
    }

internal fun JSONObject.toSummonShortcut(): SummonShortcut? =
    when (optString("type")) {
        SHORTCUT_PLACE -> enumNamed<SummonLauncherAction>(optString("place"))?.let(SummonShortcut::Launcher)
        SHORTCUT_DIRECTIONS -> toDirections()
        SHORTCUT_LINK -> optString("uri").takeIf(String::isNotBlank)?.let { SummonShortcut.Link(optString("name"), it) }
        SHORTCUT_PAIR -> toPair()
        SHORTCUT_APP_ACTION -> toAppAction()
        else -> null
    }

private fun JSONObject.toPair(): SummonShortcut.Pair? {
    val first = optJSONObject("first")?.toAppIdentityOrNull()
    val second = optJSONObject("second")?.toAppIdentityOrNull()
    return if (first == null || second == null) null else SummonShortcut.Pair(first, second)
}

private fun JSONObject.toAppAction(): SummonShortcut.AppAction? {
    val app = optJSONObject("app")?.toAppIdentityOrNull()
    val id = optString("id").takeIf(String::isNotBlank)
    return if (app == null || id == null) null else SummonShortcut.AppAction(app, id, optString("label"))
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
