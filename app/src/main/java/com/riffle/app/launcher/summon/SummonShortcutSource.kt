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
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.settings.EffectiveFeatures
import com.riffle.core.domain.launcher.summon.CITYMAPPER_PACKAGE
import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GOOGLE_MAPS_PACKAGE
import com.riffle.core.domain.launcher.summon.SummonRifflePlace
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.launch

/** What shortcuts on the ring need: the Riffle places that are switched on, and each shortcut's name. */
internal data class SummonShortcutSource(
    val places: Set<SummonRifflePlace> = SummonRifflePlace.entries.toSet(),
    val label: (SummonShortcut) -> String = { it.toString() },
)

/** A shortcut as something letting go runs; null when it has nowhere to go or its place is switched off. */
internal fun summonShortcutEntry(
    shortcut: SummonShortcut,
    source: SummonShortcutSource,
    installed: List<InstalledApp>,
): SummonEntry.Action? {
    val action: LauncherShellAction =
        when (shortcut) {
            is SummonShortcut.Place -> shortcut.place.takeIf { it in source.places }?.action
            is SummonShortcut.Directions -> shortcut.launch()?.let(LauncherShellAction::OpenSummonLink)
            is SummonShortcut.Link -> shortcut.launch()?.let(LauncherShellAction::OpenSummonLink)
        } ?: return null
    val app =
        (shortcut as? SummonShortcut.Directions)?.app?.packageName?.let { pkg ->
            installed.firstOrNull { it.enabled && it.identity.packageName == AppPackageName(pkg) }?.identity
        }
    return SummonEntry.Action(app, source.label(shortcut), action)
}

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

/** A shortcut's name: a place's own, or the name the user gave directions or a link. */
internal fun summonShortcutLabel(
    context: Context,
    shortcut: SummonShortcut,
): String =
    when (shortcut) {
        is SummonShortcut.Place -> context.getString(shortcut.place.labelRes)
        is SummonShortcut.Directions -> shortcut.name.ifBlank { shortcut.address }
        is SummonShortcut.Link -> shortcut.name.ifBlank { shortcut.uri }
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
    }
