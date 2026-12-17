package com.riffle.app.launcher.summon

import androidx.annotation.StringRes
import com.riffle.app.R
import com.riffle.core.domain.launcher.apps.AppShortcutsByApp
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.home.FolderItem
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.WidgetItem
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonDockMode
import com.riffle.core.domain.launcher.summon.SummonFeel
import com.riffle.core.domain.launcher.summon.SummonFeelPreset
import com.riffle.core.domain.launcher.summon.SummonHeader
import com.riffle.core.domain.launcher.summon.SummonLauncherAction
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.collection
import com.riffle.core.domain.launcher.summon.homeFolderCollectionId
import com.riffle.core.domain.launcher.summon.withCollectionItem

/**
 * What the "Add to the ring" picker offers, by group: only what is not on the ring already. Home folders are offered as
 * themselves; saving copies each into a collection, so one already copied onto the ring is not offered again.
 */
internal data class SummonAddChoices(
    val places: List<SummonSlot>,
    val glances: List<SummonSlot>,
    val apps: List<InstalledApp>,
    /** The Riffle places; directions and links are made in the picker rather than chosen from a list. */
    val shortcuts: List<SummonSlot> = emptyList(),
    /** Each app's own shortcuts, by app as [apps] orders them, then as the app ranks them. */
    val appShortcuts: List<SummonSlot> = emptyList(),
    /** Every app a pair can be made from. */
    val pairable: List<InstalledApp> = emptyList(),
)

private fun appShortcutsNotIn(
    held: Set<SummonSlot>,
    apps: List<InstalledApp>,
    shortcuts: AppShortcutsByApp,
): List<SummonSlot> =
    apps.flatMap { app ->
        shortcuts[app.identity]
            .orEmpty()
            .filter { it.enabled }
            .sortedBy { it.rank }
            .map { SummonSlot.Shortcut(SummonShortcut.AppAction(app.identity, it.id.value, it.shortLabel)) }
            .filterNot { slot -> held.any { it.isSameAppAction(slot) } }
    }

/** The same shortcut of the same app, whatever it was called when it was added. */
private fun SummonSlot.isSameAppAction(other: SummonSlot.Shortcut): Boolean {
    val mine = (this as? SummonSlot.Shortcut)?.shortcut as? SummonShortcut.AppAction
    val theirs = other.shortcut as? SummonShortcut.AppAction
    return mine != null && theirs != null && mine.app == theirs.app && mine.shortcutId == theirs.shortcutId
}

private fun pairableApps(installed: List<InstalledApp>): List<InstalledApp> =
    installed.filter { it.enabled }.sortedBy { it.label.lowercase() }

/** The launcher actions not already held; the Dock toggle only while the Dock is docked. */
private fun launcherActionsNotIn(
    held: Set<SummonSlot>,
    settings: SummonSettings,
): List<SummonSlot> =
    SummonLauncherAction.entries
        .filter { it != SummonLauncherAction.TOGGLE_DOCK || settings.dockMode == SummonDockMode.DOCKED }
        .map { SummonSlot.Shortcut(SummonShortcut.Launcher(it)) }
        .filterNot { it in held }

internal fun summonAddChoices(
    settings: SummonSettings,
    layout: HomeLayout,
    installed: List<InstalledApp>,
    appShortcuts: AppShortcutsByApp = emptyMap(),
): SummonAddChoices {
    val taken = settings.slots.toSet()
    val folders =
        layout.pages
            .flatMap { it.items }
            .filterIsInstance<FolderItem>()
            .filterNot { SummonSlot.Collection(homeFolderCollectionId(it.id)) in taken }
            .map { SummonSlot.Folder(it.id) }
    val collections = settings.collections.map { SummonSlot.Collection(it.id) }
    return SummonAddChoices(
        places =
            (listOf(SummonSlot.Favourites, SummonSlot.MostUsed) + collections + folders).filterNot { it in taken },
        glances = GlanceWidgetKind.entries.map(SummonSlot::Glance).filterNot { it in taken },
        apps =
            installed
                .filter { it.enabled && SummonSlot.App(it.identity) !in taken }
                .sortedBy { it.label.lowercase() },
        shortcuts = launcherActionsNotIn(taken, settings),
        appShortcuts = appShortcutsNotIn(taken, pairableApps(installed), appShortcuts),
        pairable = pairableApps(installed),
    )
}

/**
 * What can go into collection [id]: apps, glances and other collections it does not already hold, leaving out any
 * collection it sits inside (adding one of those would put it inside itself).
 */
internal fun summonCollectionAddChoices(
    settings: SummonSettings,
    id: SummonCollectionId,
    installed: List<InstalledApp>,
    appShortcuts: AppShortcutsByApp = emptyMap(),
): SummonAddChoices {
    val held = settings.collection(id)?.items.orEmpty().toSet()
    val collections =
        settings.collections
            .map { SummonSlot.Collection(it.id) }
            .filter { it !in held && settings.withCollectionItem(id, it) != settings }
    return SummonAddChoices(
        places = collections,
        glances = GlanceWidgetKind.entries.map(SummonSlot::Glance).filterNot { it in held },
        apps =
            installed
                .filter { it.enabled && SummonSlot.App(it.identity) !in held }
                .sortedBy { it.label.lowercase() },
        shortcuts = launcherActionsNotIn(held, settings),
        appShortcuts = appShortcutsNotIn(held, pairableApps(installed), appShortcuts),
        pairable = pairableApps(installed),
    )
}

/** One choice for the top of the screen; [widgetLabel] names a Home widget, which has no fixed string of its own. */
internal data class SummonHeaderChoice(
    val header: SummonHeader,
    val widgetLabel: String? = null,
)

internal fun summonHeaderChoices(layout: HomeLayout): List<SummonHeaderChoice> =
    listOf(SummonHeaderChoice(SummonHeader.ClockAndDate), SummonHeaderChoice(SummonHeader.Clock)) +
        GlanceWidgetKind.entries.map { SummonHeaderChoice(SummonHeader.Glance(it)) } +
        layout.pages
            .flatMap { it.items }
            .filterIsInstance<WidgetItem>()
            .filter { it.glance == null }
            .map { SummonHeaderChoice(SummonHeader.HomeWidget(it.id), widgetLabel = it.label) } +
        SummonHeaderChoice(SummonHeader.None)

/** One of the named feels Settings offers: the preset and the words that name and describe it. */
internal data class SummonFeelChoice(
    val preset: SummonFeelPreset,
    @StringRes val label: Int,
    @StringRes val description: Int,
)

/** The named feels, quickest first. */
internal fun summonFeelChoices(): List<SummonFeelChoice> =
    listOf(
        SummonFeelChoice(
            SummonFeelPreset.QUICK,
            R.string.summon_settings_feel_quick,
            R.string.summon_settings_feel_quick_description,
        ),
        SummonFeelChoice(
            SummonFeelPreset.STANDARD,
            R.string.summon_settings_feel_standard,
            R.string.summon_settings_feel_standard_description,
        ),
        SummonFeelChoice(
            SummonFeelPreset.CAREFUL,
            R.string.summon_settings_feel_careful,
            R.string.summon_settings_feel_careful_description,
        ),
    )

/** The choice [feel] matches exactly, or null when it is custom (then Settings says "Custom"). */
internal fun summonFeelChoiceOf(feel: SummonFeel): SummonFeelChoice? =
    summonFeelChoices().firstOrNull { it.preset == feel.preset }

/** The settings with the feel of [preset]. */
internal fun SummonSettings.withFeelPreset(preset: SummonFeelPreset): SummonSettings =
    withFeel(SummonFeel.of(preset))
