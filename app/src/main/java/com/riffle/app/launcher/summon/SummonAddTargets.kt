package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.holds
import com.riffle.core.domain.launcher.summon.isFull
import com.riffle.core.domain.launcher.summon.summonDestinations

internal enum class SummonAddStatus { AVAILABLE, ADDED, FULL }

/** One row of an app's "Add to the ring" menu: where ([path], empty for the ring), whether it can, and how. */
internal data class SummonAddTarget(
    val path: List<String>,
    val status: SummonAddStatus,
    val action: LauncherShellAction?,
)

/** Every place [app] could be added to: the ring and each collection, nested as the ring reaches them. */
internal fun summonAddTargets(
    settings: SummonSettings,
    app: AppIdentity,
): List<SummonAddTarget> {
    val slot = SummonSlot.App(app)
    return summonDestinations(settings).map { choice ->
        val status =
            when {
                settings.holds(choice.destination, slot) -> SummonAddStatus.ADDED
                settings.isFull(choice.destination) -> SummonAddStatus.FULL
                else -> SummonAddStatus.AVAILABLE
            }
        SummonAddTarget(
            path = choice.path,
            status = status,
            action =
                LauncherShellAction.AddAppToSummon(
                    app,
                    choice.destination,
                ).takeIf { status == SummonAddStatus.AVAILABLE },
        )
    }
}
