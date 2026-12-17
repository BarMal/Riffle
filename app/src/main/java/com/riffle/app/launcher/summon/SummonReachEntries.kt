package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppVisibility
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.notifications.AppNotificationGroup
import com.riffle.core.domain.launcher.summon.MAX_SUMMON_SLOT_COUNT
import com.riffle.core.domain.launcher.summon.SummonAppEntry
import com.riffle.core.domain.launcher.summon.SummonRingNode
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.allAppsTree
import com.riffle.core.domain.launcher.summon.toRingNodes

internal const val ALL_APPS_ID = "all-apps"

/** The words the ring needs that come from string resources. */
internal class SummonReachLabels(
    val glance: (GlanceWidgetKind) -> String,
    val favourites: String,
    val allApps: String,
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
            ?.let(::reachOf)
    }

/** [entry] with its own level: an app's quick actions, a collection's or Favourites' items. */
internal fun reachOf(entry: SummonEntry): ReachEntry =
    when (entry) {
        is SummonEntry.App -> parentReach(entry, entry.actions) { SummonRingNode.App(entry.identity, entry.label, it) }
        is SummonEntry.Folder ->
            parentReach(entry, entry.items) { SummonRingNode.Category(entry.label, it, entry.collection) }
        is SummonEntry.Favourites -> parentReach(entry, entry.apps) { SummonRingNode.Category(entry.label, it) }
        is SummonEntry.Action -> ReachEntry(entry, SummonRingNode.Action(entry.label))
        is SummonEntry.Glance -> ReachEntry(entry, SummonRingNode.Action(entry.label))
    }

private fun parentReach(
    entry: SummonEntry,
    items: List<SummonEntry>,
    node: (List<SummonRingNode>) -> SummonRingNode,
): ReachEntry {
    val kids = items.map(::reachOf)
    return ReachEntry(entry, node(kids.map { it.node }), kids)
}

/** All apps: the layout's tree of categories and apps, every app carrying its quick actions. */
private fun allAppsReach(source: SummonReachSource): ReachEntry {
    val settings = source.settings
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
    val actions = source.extras.actions
    val nodes = tree.toRingNodes { id -> actions.actionsOf(id).map { SummonRingNode.Action(it.label) } }
    val kids = nodes.map { allAppsChild(it, actions) }
    val label = source.labels.allApps
    return ReachEntry(
        entry = SummonEntry.Folder(ALL_APPS_ID, label, kids.map { it.entry }),
        node = SummonRingNode.Category(label, nodes),
        children = kids,
    )
}

private fun allAppsChild(
    node: SummonRingNode,
    actions: SummonAppActionSource,
): ReachEntry =
    when (node) {
        is SummonRingNode.App -> {
            val own = actions.actionsOf(node.identity)
            val entry = SummonEntry.App(node.identity, node.label, actions = own)
            ReachEntry(entry, node, own.mapIndexed { i, action -> ReachEntry(action, node.children[i]) })
        }
        is SummonRingNode.Category -> {
            val kids = node.children.map { allAppsChild(it, actions) }
            val id = "all:${node.collection?.value ?: node.label}"
            val folder = SummonEntry.Folder(id, node.label, kids.map { it.entry }, collection = node.collection)
            ReachEntry(folder, node, kids)
        }
        is SummonRingNode.Action ->
            ReachEntry(SummonEntry.Action(null, node.label, LauncherShellAction.OpenAppDrawer), node)
    }
