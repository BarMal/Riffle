package com.riffle.app.launcher.summon

import com.riffle.core.domain.launcher.apps.AppVisibility
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.notifications.AppNotificationGroup
import com.riffle.core.domain.launcher.summon.MAX_SUMMON_SLOT_COUNT
import com.riffle.core.domain.launcher.summon.SummonAppEntry
import com.riffle.core.domain.launcher.summon.SummonAppNode
import com.riffle.core.domain.launcher.summon.SummonRingNode
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.allAppsTree
import com.riffle.core.domain.launcher.summon.withCategoriesForRing

internal const val ALL_APPS_ID = "all-apps"

/** The words the ring needs that come from string resources. */
internal class SummonReachLabels(
    val glance: (GlanceWidgetKind) -> String,
    val favourites: String,
    val allApps: String,
    /** What an app's own first item is called: the one that opens it. */
    val open: String,
)

/** Everything the ring is built from: the settings, Home, what is installed, and the extras the entries use. */
internal class SummonReachSource(
    val settings: SummonSettings,
    val layout: HomeLayout,
    val installed: List<InstalledApp>,
    val notifications: List<AppNotificationGroup>,
    val extras: SummonRingExtras,
    val labels: SummonReachLabels,
)

/** The ring as eight fixed positions: what [SummonSettings.ringPositions] holds at each, resolved against Home. */
internal fun summonReachModel(source: SummonReachSource): SummonReachModel {
    // A ring saved before fixed positions is read as its migration, so All apps is there before any edit stores it.
    val positions = source.settings.migratedToPositions().ringPositions.positions
    return SummonReachModel(positions.map { slot -> slot?.let { reachOfSlot(it, source) } })
}

private fun reachOfSlot(
    slot: SummonSlot,
    source: SummonReachSource,
): ReachEntry? =
    if (slot == SummonSlot.AllApps) {
        allAppsReach(source)
    } else {
        // The existing builder resolves one slot at a time: a ring of just this slot, read back at its first place.
        val single = source.settings.copy(slots = listOf(slot), slotCount = MAX_SUMMON_SLOT_COUNT)
        SummonRingModel
            .from(
                settings = single,
                layout = source.layout,
                installed = source.installed,
                glanceLabel = source.labels.glance,
                favouritesLabel = source.labels.favourites,
                notifications = source.notifications,
                extras = source.extras,
            ).entry(emptyList(), 0)
            ?.let { reachOf(it, source.labels.open) }
    }

/**
 * [entry] with its own level: a collection's or Favourites' items, or for an app the item that opens it ([open] is
 * its name) followed by its quick actions. Every app is a branch; opening it is the first thing inside.
 */
internal fun reachOf(
    entry: SummonEntry,
    open: String,
): ReachEntry =
    when (entry) {
        is SummonEntry.App -> appReach(entry, open)
        is SummonEntry.Folder ->
            parentReach(entry, entry.items, open) { SummonRingNode.Category(entry.label, it, entry.collection) }
        is SummonEntry.Favourites -> parentReach(entry, entry.apps, open) { SummonRingNode.Category(entry.label, it) }
        is SummonEntry.Action -> ReachEntry(entry, SummonRingNode.Action(entry.label))
        is SummonEntry.Glance -> ReachEntry(entry, SummonRingNode.Action(entry.label))
    }

private fun appReach(
    entry: SummonEntry.App,
    open: String,
): ReachEntry {
    val kids = listOf(openReach(entry, open)) + entry.actions.map { ReachEntry(it, SummonRingNode.Action(it.label)) }
    return ReachEntry(entry, SummonRingNode.App(entry.identity, entry.label, kids.map { it.node }), kids)
}

/** The item inside [app] that opens it: drawn as the app, named [open]. */
private fun openReach(
    app: SummonEntry.App,
    open: String,
): ReachEntry = ReachEntry(SummonEntry.App(app.identity, open), SummonRingNode.Action(open))

private fun parentReach(
    entry: SummonEntry,
    items: List<SummonEntry>,
    open: String,
    node: (List<SummonRingNode>) -> SummonRingNode,
): ReachEntry {
    val kids = items.map { reachOf(it, open) }
    return ReachEntry(entry, node(kids.map { it.node }), kids)
}

/**
 * All apps: the layout's tree of categories and apps. With Categories chosen and none made yet it shows the suggested
 * ones, so the choice shows on the ring at once.
 */
private fun allAppsReach(source: SummonReachSource): ReachEntry {
    val settings = source.settings.withCategoriesForRing(source.installed)
    val apps =
        source.installed
            .filter { it.enabled && it.visibility == AppVisibility.VISIBLE }
            .map { SummonAppEntry(it.identity, it.label) }
    val tree =
        allAppsTree(
            layout = settings.allAppsLayout,
            apps = apps,
            collections = settings.collections,
            roots = settings.categoryRoots,
            order = settings.categoryOrder,
            rank = settings.usageRank::rankOf,
        )
    val kids = tree.map { allAppsChild(it, source) }
    val label = source.labels.allApps
    return ReachEntry(
        entry = SummonEntry.Folder(ALL_APPS_ID, label, kids.map { it.entry }),
        node = SummonRingNode.Category(label, kids.map { it.node }),
        children = kids,
    )
}

private fun allAppsChild(
    node: SummonAppNode,
    source: SummonReachSource,
): ReachEntry =
    when (node) {
        is SummonAppNode.App -> {
            val own = source.extras.actions.actionsOf(node.identity)
            appReach(SummonEntry.App(node.identity, node.label, actions = own), source.labels.open)
        }
        is SummonAppNode.Group -> {
            val kids = node.children.map { allAppsChild(it, source) }
            val id = "all:${node.collection?.value ?: node.label}"
            val folder = SummonEntry.Folder(id, node.label, kids.map { it.entry }, collection = node.collection)
            ReachEntry(folder, SummonRingNode.Category(node.label, kids.map { it.node }, node.collection), kids)
        }
    }
