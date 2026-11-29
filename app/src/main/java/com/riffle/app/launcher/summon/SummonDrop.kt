package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonPhase

/**
 * What dropping [app] on the open ring adds: on an item, the app takes its place; on a collection not yet opened, it
 * goes into it; anywhere else, it goes at the end of the level showing. Null inside a level that is not a collection
 * (Most used, a Home folder, an app's actions), which cannot be edited from the ring.
 */
internal fun summonDropAction(
    phase: SummonPhase.Open,
    model: SummonRingModel,
    app: AppIdentity,
): LauncherShellAction.AddAppToSummon? {
    val level = levelDestination(phase.path, model) ?: return null
    val aimed = phase.aim?.let { model.entry(phase.path, it) }
    val into = (aimed as? SummonEntry.Folder)?.collection
    return when {
        into != null -> LauncherShellAction.AddAppToSummon(app, SummonDestination.InCollection(into))
        aimed != null -> LauncherShellAction.AddAppToSummon(app, level, phase.aim)
        else -> LauncherShellAction.AddAppToSummon(app, level)
    }
}

/** The destination [path] shows: the ring for the top level, else the collection opened last; null if not one. */
private fun levelDestination(
    path: List<Int>,
    model: SummonRingModel,
): SummonDestination? {
    val opened = path.lastOrNull()?.let { model.entry(path.dropLast(1), it) as? SummonEntry.Folder }
    return when {
        path.isEmpty() -> SummonDestination.Ring
        else -> opened?.collection?.let(SummonDestination::InCollection)
    }
}
