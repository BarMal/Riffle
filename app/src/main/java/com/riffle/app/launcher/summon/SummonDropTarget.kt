package com.riffle.app.launcher.summon

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.findRootCoordinates
import com.riffle.app.launcher.ExternalHomeDragSource
import com.riffle.app.launcher.HomeExternalDrag
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonEvent

/**
 * Summon's side of the Library's drag: an app held in the Library and carried out opens the ring around the finger;
 * aiming, resting on a collection to open it and resting in the centre to go back work as they do for a hold, and
 * letting go adds the app where the ring was aimed. Only Library apps are taken.
 */
internal class SummonDropTarget(
    private val controller: SummonController,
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
        val point = local(pointerInRoot)
        if (controller.dropping != null) {
            controller.dispatch(SummonEvent.Move(RingPoint(point.x, point.y), SystemClock.uptimeMillis()))
        }
    }

    override fun end(): Boolean {
        controller.finishDrop(add = true)
        return false
    }

    override fun cancel() {
        controller.finishDrop(add = false)
    }

    private fun local(pointerInRoot: Offset): Offset {
        val root = controller.root?.takeIf { it.isAttached } ?: return pointerInRoot
        return root.localPositionOf(root.findRootCoordinates(), pointerInRoot)
    }
}
