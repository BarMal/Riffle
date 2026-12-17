package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.AppProfileId
import com.riffle.core.domain.launcher.apps.AppShortcut
import com.riffle.core.domain.launcher.apps.AppShortcutsByApp
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.home.AppShortcutItem
import com.riffle.core.domain.launcher.home.FolderItem
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.icons.IconPackDrawableRef
import com.riffle.core.domain.launcher.notifications.AppNotificationGroup
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.SummonSlotRole

/** One slot of the ring as it draws: the stored reference resolved against what is installed and on Home now. */
internal sealed interface SummonEntry {
    val key: String
    val label: String
    val role: SummonSlotRole

    /**
     * [notifications] is the app's group in the Stream when it has any: then resting on it shows its card. [actions] is
     * its level: pushing through the app opens them.
     */
    data class App(
        val identity: AppIdentity,
        override val label: String,
        val notifications: AppNotificationGroup? = null,
        val actions: List<Action> = emptyList(),
    ) : SummonEntry {
        override val key: String
            get() = "app:${identity.packageName.value}/${identity.activityName.value}:${identity.profile.id.value}"
        override val role: SummonSlotRole
            get() = if (notifications?.notifications.isNullOrEmpty()) SummonSlotRole.APP else SummonSlotRole.PREVIEW
    }

    /** A collection (or a Home folder not yet copied into one): its own level of apps, glances and collections. */
    data class Folder(
        val id: String,
        override val label: String,
        val items: List<SummonEntry>,
        val icon: IconPackDrawableRef? = null,
        /** The collection it shows, if it is one; null for a Home folder or Most used (not editable here). */
        val collection: SummonCollectionId? = null,
    ) : SummonEntry {
        override val key: String get() = "folder:$id"
        override val role: SummonSlotRole get() = SummonSlotRole.FOLDER

        /** The apps directly inside, for its preview. */
        val apps: List<App> get() = items.filterIsInstance<App>()
    }

    /**
     * Something letting go runs: one of [app]'s quick actions (a shortcut, or App info), or, with no app, a request
     * such as Most used's for usage access.
     */
    data class Action(
        val app: AppIdentity?,
        override val label: String,
        val action: LauncherShellAction,
        /** A pair's second app, drawn beside [app]. */
        val secondApp: AppIdentity? = null,
    ) : SummonEntry {
        override val key: String get() = "action:${app?.packageName?.value}:$label"
        override val role: SummonSlotRole get() = SummonSlotRole.APP
    }

    /** Resting on it shows the glance itself as a card; released, it opens its section of the Stream. */
    data class Glance(
        val kind: GlanceWidgetKind,
        override val label: String,
    ) : SummonEntry {
        override val key: String get() = "glance:${kind.storedId}"
        override val role: SummonSlotRole get() = SummonSlotRole.PREVIEW
    }

    data class Favourites(
        override val label: String,
        val apps: List<App>,
    ) : SummonEntry {
        override val key: String get() = "favourites"
        override val role: SummonSlotRole get() = SummonSlotRole.FAVOURITES
    }
}

/**
 * The ring for one frame: the top level as the settings order it (only the first `slotCount`, and only what still
 * resolves) and each folder's apps. A folder shows at most `slotCount - 1` apps, since it keeps the top level's grid of
 * positions and leaves the one it was opened from empty.
 */
internal class SummonRingModel private constructor(
    private val root: List<SummonEntry>,
    private val folderCapacity: Int,
) {
    fun level(path: List<Int>): List<SummonEntry> =
        path.fold(root) { level, index ->
            val inner =
                when (val entry = level.getOrNull(index)) {
                    is SummonEntry.Folder -> entry.items
                    is SummonEntry.App -> entry.actions
                    else -> return emptyList()
                }
            inner.take(folderCapacity)
        }

    fun roles(path: List<Int>): List<SummonSlotRole> = level(path).map { it.role }

    fun entry(
        path: List<Int>,
        index: Int,
    ): SummonEntry? = level(path).getOrNull(index)

    /** The Dock's apps when Favourites is on the ring, else none. */
    val favourites: List<SummonEntry.App>
        get() = root.filterIsInstance<SummonEntry.Favourites>().firstOrNull()?.apps.orEmpty()

    companion object {
        fun from(
            settings: SummonSettings,
            layout: HomeLayout,
            installed: List<InstalledApp>,
            glanceLabel: (GlanceWidgetKind) -> String,
            favouritesLabel: String,
            notifications: List<AppNotificationGroup> = emptyList(),
            extras: SummonRingExtras = SummonRingExtras(),
        ): SummonRingModel {
            val labels = installed.filter { it.enabled }.associate { it.identity to it.label }
            val groups = notifications.associateBy { it.packageName to it.profileId }

            fun appEntry(identity: AppIdentity): SummonEntry.App? = appEntryOf(identity, labels, groups, extras.actions)

            fun appsOf(items: List<AppShortcutItem>): List<SummonEntry.App> =
                items.filter { it.appShortcutId == null }.mapNotNull { appEntry(it.appIdentity) }

            val folders =
                layout.pages
                    .flatMap { it.items }
                    .filterIsInstance<FolderItem>()
                    .associateBy { it.id }
            val collections = settings.collections.associateBy { it.id }

            // [inside]: the collections already open on the way here, so one that reaches itself stops.
            fun entryOf(
                slot: SummonSlot,
                inside: Set<SummonCollectionId>,
            ): SummonEntry? =
                when (slot) {
                    is SummonSlot.App -> appEntry(slot.identity)
                    is SummonSlot.Folder -> folders[slot.folderId]?.let { homeFolderEntry(it, ::appsOf) }
                    is SummonSlot.Collection ->
                        collections[slot.id]?.takeIf { slot.id !in inside }?.let { collection ->
                            SummonEntry.Folder(
                                id = collection.id.value,
                                label = collection.name,
                                items = collection.items.mapNotNull { entryOf(it, inside + collection.id) },
                                icon = collection.icon,
                                collection = collection.id,
                            )
                        }
                    is SummonSlot.Glance -> SummonEntry.Glance(slot.kind, glanceLabel(slot.kind))
                    SummonSlot.MostUsed -> mostUsedEntry(extras.mostUsed, ::appEntry)
                    is SummonSlot.Shortcut -> summonShortcutEntry(slot.shortcut, extras.shortcuts, installed)
                    // All apps is drawn by the reach-through ring; this older ring skips it.
                    SummonSlot.AllApps -> null
                    SummonSlot.Favourites ->
                        favouritesEntry(settings, favouritesLabel) {
                            appsOf(layout.dock.items.filterIsInstance<AppShortcutItem>())
                        }
                }
            val root = settings.ringSlots.mapNotNull { entryOf(it, emptySet()) }
            return SummonRingModel(root, folderCapacity = (settings.slotCount - 1).coerceAtLeast(1))
        }
    }
}

/** What the ring needs beyond the settings and Home: each app's quick actions, Most used, and shortcuts' names. */
internal data class SummonRingExtras(
    val actions: SummonAppActionSource = SummonAppActionSource(),
    val mostUsed: SummonMostUsed? = null,
    val shortcuts: SummonShortcutSource = SummonShortcutSource(),
)

private const val MOST_USED_ID = "most-used"

/** The Dock's pinned apps as a level; none while a docked Dock is showing, which already holds them. */
private fun favouritesEntry(
    settings: SummonSettings,
    label: String,
    apps: () -> List<SummonEntry.App>,
): SummonEntry.Favourites? = if (settings.showsDock) null else SummonEntry.Favourites(label, apps())

/** An installed app on the ring, with its notifications and quick actions; null when it is not installed. */
private fun appEntryOf(
    identity: AppIdentity,
    labels: Map<AppIdentity, String>,
    groups: Map<Pair<AppPackageName, AppProfileId>, AppNotificationGroup>,
    actions: SummonAppActionSource,
): SummonEntry.App? =
    labels[identity]?.let { label ->
        SummonEntry.App(
            identity = identity,
            label = label,
            notifications = groups[identity.packageName to identity.profile.id],
            actions = actions.actionsOf(identity),
        )
    }

/** A Home folder not yet copied into a collection, as a level of its apps. */
private fun homeFolderEntry(
    folder: FolderItem,
    appsOf: (List<AppShortcutItem>) -> List<SummonEntry.App>,
): SummonEntry.Folder = SummonEntry.Folder("home:${folder.id.value}", folder.label, appsOf(folder.items))

/** Most used as a level of its apps; without usage access, an entry that asks for it; nothing when not offered. */
private fun mostUsedEntry(
    mostUsed: SummonMostUsed?,
    appEntry: (AppIdentity) -> SummonEntry.App?,
): SummonEntry? =
    when {
        mostUsed == null -> null
        mostUsed.hasAccess -> SummonEntry.Folder(MOST_USED_ID, mostUsed.label, mostUsed.apps.mapNotNull(appEntry))
        else -> SummonEntry.Action(null, mostUsed.label, LauncherShellAction.RequestUsageAccess)
    }

/** Where an app's quick actions come from: its shortcuts, and App info when there is a label for it. */
internal data class SummonAppActionSource(
    val shortcuts: AppShortcutsByApp = emptyMap(),
    val appInfoLabel: String? = null,
) {
    /** An app's level: its enabled shortcuts in the platform's order, then App info. */
    fun actionsOf(identity: AppIdentity): List<SummonEntry.Action> =
        shortcuts[identity]
            .orEmpty()
            .filter(AppShortcut::enabled)
            .sortedBy(AppShortcut::rank)
            .map { SummonEntry.Action(identity, it.shortLabel, LauncherShellAction.LaunchAppShortcut(it)) } +
            listOfNotNull(
                appInfoLabel?.let { SummonEntry.Action(identity, it, LauncherShellAction.OpenAppInfo(identity)) },
            )
}
