package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.summon.SummonReachLevels
import com.riffle.core.domain.launcher.summon.SummonReachPlan
import com.riffle.core.domain.launcher.summon.SummonRingNode

/** One thing on the reach-through ring: what it draws as, the node the reducer sees, and the items of its own level. */
internal class ReachEntry(
    val entry: SummonEntry,
    val node: SummonRingNode,
    val children: List<ReachEntry> = emptyList(),
)

/**
 * The reach-through ring for one frame: the eight top positions ([tops], null where empty), each with its own level
 * below it. The [plan] is what the gesture reducer walks; this maps the paths it reports back to what to draw and run.
 */
internal class SummonReachModel(
    private val tops: List<ReachEntry?>,
) {
    val plan: SummonReachPlan = SummonReachPlan(tops.map { it?.node })

    /** What to draw for the item at [path] (child indices; a More step is skipped); null at a More item. */
    fun entryAt(path: List<Int>): SummonEntry? = reachAt(path)?.entry

    /** What running the item at [path] does; null for a category, which only opens. */
    fun actionAt(path: List<Int>): LauncherShellAction? = entryAt(path)?.let(::summonLaunchAction)

    /** What the top position [position] draws as; null when it is empty. */
    fun topAt(position: Int): SummonEntry? = tops.getOrNull(position)?.entry

    /** The apps on the top level, once each, for the non-gesture route to them. */
    val topApps: List<SummonEntry.App>
        get() = tops.mapNotNull { it?.entry as? SummonEntry.App }

    private fun reachAt(path: List<Int>): ReachEntry? {
        val steps = path.filter { it != SummonReachLevels.MORE_STEP }
        val start: List<ReachEntry?>? = tops
        val parent = steps.dropLast(1).fold(start) { level, step -> level?.getOrNull(step)?.children }
        val onMore = path.lastOrNull() == SummonReachLevels.MORE_STEP
        return if (onMore) null else steps.lastOrNull()?.let { parent?.getOrNull(it) }
    }
}

/** What letting go on [entry] runs: an app launches, a glance opens the Stream, an action does its own thing. */
internal fun summonLaunchAction(entry: SummonEntry): LauncherShellAction? =
    when (entry) {
        is SummonEntry.App -> LauncherShellAction.LaunchApp(entry.identity)
        is SummonEntry.Glance -> LauncherShellAction.OpenStream
        is SummonEntry.Action -> entry.action
        is SummonEntry.Folder, is SummonEntry.Favourites -> null
    }
