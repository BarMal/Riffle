package com.riffle.app.launcher.summon

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.riffle.app.R
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppShortcutsByApp
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.dock.PairApp
import com.riffle.core.domain.launcher.dock.PairLaunch
import com.riffle.core.domain.launcher.settings.EffectiveFeatures
import com.riffle.core.domain.launcher.summon.CITYMAPPER_PACKAGE
import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GOOGLE_MAPS_PACKAGE
import com.riffle.core.domain.launcher.summon.SummonRifflePlace
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.launch

/**
 * What shortcuts on the ring need: the Riffle places that are switched on, the shortcuts each app offers now, and
 * each shortcut's name.
 */
internal data class SummonShortcutSource(
    val places: Set<SummonRifflePlace> = SummonRifflePlace.entries.toSet(),
    val appShortcuts: AppShortcutsByApp = emptyMap(),
    val label: (SummonShortcut) -> String = { it.toString() },
)

/** A shortcut as something letting go runs; null when it has nowhere to go, or what it opens is gone or off. */
internal fun summonShortcutEntry(
    shortcut: SummonShortcut,
    source: SummonShortcutSource,
    installed: List<InstalledApp>,
): SummonEntry.Action? {
    val apps = installed.filter { it.enabled }.associateBy { it.identity }
    return when (shortcut) {
        is SummonShortcut.Place ->
            shortcut.place.takeIf { it in source.places }?.let {
                SummonEntry.Action(
                    null,
                    source.label(shortcut),
                    it.action,
                )
            }
        is SummonShortcut.Directions -> {
            val app = installed.firstOrNull { it.enabled && it.identity.packageName.value == shortcut.app.packageName }
            shortcut.launch()?.let {
                SummonEntry.Action(app?.identity, source.label(shortcut), LauncherShellAction.OpenSummonLink(it))
            }
        }
        is SummonShortcut.Link ->
            shortcut.launch()?.let {
                SummonEntry.Action(
                    null,
                    source.label(shortcut),
                    LauncherShellAction.OpenSummonLink(it),
                )
            }
        is SummonShortcut.Pair -> pairEntry(shortcut, apps, source)
        is SummonShortcut.AppAction -> appActionEntry(shortcut, apps, source)
    }
}

private fun pairEntry(
    pair: SummonShortcut.Pair,
    apps: Map<AppIdentity, InstalledApp>,
    source: SummonShortcutSource,
): SummonEntry.Action? {
    val first = apps[pair.first]
    val second = apps[pair.second]
    return if (first == null || second == null) {
        null
    } else {
        val launch = PairLaunch(PairApp(first.identity, first.label), PairApp(second.identity, second.label))
        SummonEntry.Action(
            first.identity,
            source.label(pair),
            LauncherShellAction.LaunchAppPair(launch),
            second.identity,
        )
    }
}

private fun appActionEntry(
    action: SummonShortcut.AppAction,
    apps: Map<AppIdentity, InstalledApp>,
    source: SummonShortcutSource,
): SummonEntry.Action? =
    source.appShortcuts[action.app]
        ?.firstOrNull { it.id.value == action.shortcutId && it.enabled }
        ?.takeIf { action.app in apps }
        ?.let { live -> SummonEntry.Action(action.app, live.shortLabel, LauncherShellAction.LaunchAppShortcut(live)) }

private val SummonRifflePlace.action: LauncherShellAction
    get() =
        when (this) {
            SummonRifflePlace.SEARCH -> LauncherShellAction.OpenSearch
            SummonRifflePlace.LIBRARY -> LauncherShellAction.OpenAppDrawer
            SummonRifflePlace.STREAM -> LauncherShellAction.OpenStream
            SummonRifflePlace.SETTINGS -> LauncherShellAction.OpenSettings
        }

internal val DirectionsApp.packageName: String
    get() =
        when (this) {
            DirectionsApp.GOOGLE_MAPS -> GOOGLE_MAPS_PACKAGE
            DirectionsApp.CITYMAPPER -> CITYMAPPER_PACKAGE
        }

/** The Riffle places this build has switched on. */
internal fun EffectiveFeatures.summonPlaces(): Set<SummonRifflePlace> =
    SummonRifflePlace.entries
        .filter {
            when (it) {
                SummonRifflePlace.LIBRARY -> library
                SummonRifflePlace.STREAM -> stream
                SummonRifflePlace.SEARCH, SummonRifflePlace.SETTINGS -> true
            }
        }.toSet()

/**
 * A shortcut's name: a place's own, the name the user gave directions or a link, a pair's two apps, or an app
 * shortcut's app and name. [appLabel] names an installed app.
 */
internal fun summonShortcutLabel(
    context: Context,
    shortcut: SummonShortcut,
    appLabel: (AppIdentity) -> String?,
): String =
    when (shortcut) {
        is SummonShortcut.Place -> context.getString(shortcut.place.labelRes)
        is SummonShortcut.Directions -> shortcut.name.ifBlank { shortcut.address }
        is SummonShortcut.Link -> shortcut.name.ifBlank { shortcut.uri }
        is SummonShortcut.Pair ->
            context.getString(
                R.string.summon_pair_label,
                appLabel(shortcut.first) ?: shortcut.first.packageName.value,
                appLabel(shortcut.second) ?: shortcut.second.packageName.value,
            )
        is SummonShortcut.AppAction ->
            context.getString(
                R.string.summon_app_action_label,
                appLabel(shortcut.app) ?: shortcut.app.packageName.value,
                shortcut.label,
            )
    }

private val SummonRifflePlace.labelRes: Int
    get() =
        when (this) {
            SummonRifflePlace.SEARCH -> R.string.summon_menu_search
            SummonRifflePlace.LIBRARY -> R.string.summon_menu_library
            SummonRifflePlace.STREAM -> R.string.summon_menu_stream
            SummonRifflePlace.SETTINGS -> R.string.summon_menu_settings
        }

/** The glyph for an action with no app icon to show: App info, a Riffle place, a link, or a request (a lock). */
internal fun LauncherShellAction.summonGlyph(): ImageVector =
    when (this) {
        is LauncherShellAction.OpenAppInfo -> Icons.Filled.Info
        LauncherShellAction.OpenSearch -> Icons.Filled.Search
        LauncherShellAction.OpenAppDrawer -> Icons.AutoMirrored.Filled.List
        LauncherShellAction.OpenStream -> Icons.Filled.Notifications
        LauncherShellAction.OpenSettings -> Icons.Filled.Settings
        is LauncherShellAction.OpenSummonLink ->
            if (launch.packageName == null) Icons.AutoMirrored.Filled.Send else Icons.Filled.Place
        else -> Icons.Filled.Lock
    }

/** The glyph a shortcut shows where there is no app icon for it. */
internal fun SummonShortcut.glyph(): ImageVector =
    when (this) {
        is SummonShortcut.Place -> place.action.summonGlyph()
        is SummonShortcut.Directions -> Icons.Filled.Place
        is SummonShortcut.Link -> Icons.AutoMirrored.Filled.Send
        is SummonShortcut.Pair, is SummonShortcut.AppAction -> Icons.AutoMirrored.Filled.List
    }

/** The app whose icon a shortcut shows in the editor: an app shortcut's app, or a pair's first. */
internal fun SummonShortcut.iconApp(): AppIdentity? =
    when (this) {
        is SummonShortcut.AppAction -> app
        is SummonShortcut.Pair -> first
        is SummonShortcut.Place, is SummonShortcut.Directions, is SummonShortcut.Link -> null
    }
