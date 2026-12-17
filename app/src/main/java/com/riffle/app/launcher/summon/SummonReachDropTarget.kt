package com.riffle.app.launcher.summon

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import com.riffle.app.launcher.ExternalHomeDragSource
import com.riffle.app.launcher.HomeExternalDrag
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonDropOutcome
import com.riffle.core.domain.launcher.summon.SummonReachDrop
import com.riffle.core.domain.launcher.summon.SummonSettings

/**
 * What letting go of [app] with the reach-through ring aimed at [aimed] changes: the ring's positions (an empty one is
 * filled, an occupied one takes the app and its occupant goes to the shelf) or a collection's items; null for nothing.
 */
internal fun summonReachDropAction(
    settings: SummonSettings,
    aimed: Int?,
    app: AppIdentity,
): LauncherShellAction? =
    when (val outcome = SummonReachDrop.decide(settings, aimed, app)) {
        SummonDropOutcome.Nothing -> null
        is SummonDropOutcome.Place -> LauncherShellAction.SetSummonSettings(outcome.settings)
        is SummonDropOutcome.IntoCollection ->
            LauncherShellAction.AddAppToSummon(app, SummonDestination.InCollection(outcome.id))
    }

/**
 * The Library's drag of an app, for the reach-through ring: carried out, it opens the ring around the finger showing
 * the eight positions; letting go puts the app where the ring is aimed. Only Library apps are taken.
 */
internal class SummonReachDropTarget(
    private val controller: SummonReachController,
    private val root: () -> LayoutCoordinates?,
) : HomeExternalDrag {
    override fun start(
        source: ExternalHomeDragSource,
        pointerInRoot: Offset,
    ): Boolean {
        val app = (source as? ExternalHomeDragSource.Library)?.app ?: return false
        controller.startDrop(app.identity, local(pointerInRoot), SystemClock.uptimeMillis())
        return true
    }

    override fun move(pointerInRoot: Offset) {
        if (controller.dropping != null) controller.move(local(pointerInRoot), SystemClock.uptimeMillis())
    }

    override fun end(): Boolean {
        controller.finishDrop(add = true)
        return false
    }

    override fun cancel() {
        controller.finishDrop(add = false)
    }

    private fun local(pointerInRoot: Offset): Offset {
        val origin = root()?.takeIf { it.isAttached } ?: return pointerInRoot
        return origin.localPositionOf(origin.findRootCoordinates(), pointerInRoot)
    }
}
