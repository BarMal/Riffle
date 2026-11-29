package com.riffle.app.launcher.summon

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import com.riffle.app.launcher.LauncherHaptics
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonEffect
import com.riffle.core.domain.launcher.summon.SummonEvent
import com.riffle.core.domain.launcher.summon.SummonGesture
import com.riffle.core.domain.launcher.summon.SummonGestureConfig
import com.riffle.core.domain.launcher.summon.SummonPhase

/**
 * Summon's live state on one Home: the reducer's phase, whether the menu is open, and where the Dock's icons sit (for
 * telling which one is under the finger). It feeds events to [SummonGesture] and acts on the effects; the providers
 * are read at each event, so it always uses the current model, config, haptics and action handler.
 */
@Stable
internal class SummonController(
    private val haptics: () -> LauncherHaptics,
    private val onAction: () -> (LauncherShellAction) -> Unit,
    private val model: () -> SummonRingModel,
    private val config: () -> SummonGestureConfig,
) {
    var phase: SummonPhase by mutableStateOf(SummonPhase.Idle)
        private set
    var menuOpen: Boolean by mutableStateOf(false)

    /** The app being dragged onto the ring from the Library; null when no drag is under way. */
    var dropping: AppIdentity? by mutableStateOf(null)
        private set

    /** A card kept by pushing through its slot and letting go; null when none is open. */
    var keptCard: SummonEntry? by mutableStateOf(null)
    var root: LayoutCoordinates? = null
    private val dockIcons = mutableStateMapOf<Int, Rect>()
    private var readoutBounds: Rect? = null

    /** How far this gesture's press was moved for the ring to open (half-folded, above the fold); moves follow it. */
    private var shift: Offset = Offset.Zero

    /** A press at [position]: the ring will open there, or in the lower half for a press above a fold. */
    fun press(
        position: Offset,
        atMillis: Long,
    ) {
        shift = config().pressShift(position.toRingPoint()).let { Offset(it.x, it.y) }
        dispatch(SummonEvent.Down((position + shift).toRingPoint(), atMillis))
    }

    /** The finger at [position], moved as its press was; the readout is found where the finger really is. */
    fun move(
        position: Offset,
        atMillis: Long,
    ) {
        val point = position + shift
        dispatch(
            SummonEvent.Move(
                point = point.toRingPoint(),
                atMillis = atMillis,
                dockIndex = dockIndexAt(point),
                overReadout = isOverReadout(position),
            ),
        )
    }

    fun dispatch(event: SummonEvent) {
        val step = SummonGesture.reduce(phase, event, config(), model()::roles)
        phase = step.phase
        if (phase !is SummonPhase.Open) readoutBounds = null
        step.effects.forEach(::handle)
    }

    fun nextDeadline(): Long? = SummonGesture.nextDeadline(phase, config(), model()::roles)

    fun placeDockIcon(
        index: Int,
        coordinates: LayoutCoordinates,
    ) {
        val origin = root?.takeIf { it.isAttached && coordinates.isAttached } ?: return
        dockIcons[index] = origin.localBoundingBoxOf(coordinates)
    }

    fun placeReadout(coordinates: LayoutCoordinates) {
        val origin = root?.takeIf { it.isAttached && coordinates.isAttached } ?: return
        readoutBounds = origin.localBoundingBoxOf(coordinates)
    }

    fun isOverReadout(position: Offset): Boolean = readoutBounds?.contains(position) == true

    fun dockIndexAt(position: Offset): Int? = dockIcons.entries.firstOrNull { it.value.contains(position) }?.key

    /** An app carried from the Library, now at [position]: it aims the ring as a finger would, without the Dock. */
    fun carry(
        position: Offset,
        atMillis: Long,
    ) {
        dispatch(SummonEvent.Move((position + shift).toRingPoint(), atMillis))
    }

    /** The ring opens around [point], as a hold there would, for [app] carried from the Library. */
    fun startDrop(
        app: AppIdentity,
        point: Offset,
        now: Long,
    ) {
        dropping = app
        press(point, now - config().timings.armMillis)
        dispatch(SummonEvent.Tick(now))
    }

    /**
     * Ends carrying the app: with [add], it goes where the ring was aimed (see [summonDropAction]); without, nowhere.
     */
    fun finishDrop(add: Boolean) {
        val app = dropping
        val open = phase as? SummonPhase.Open
        if (add && app != null && open != null) summonDropAction(open, model(), app)?.let(onAction())
        dropping = null
        phase = SummonPhase.Idle
    }

    private fun handle(effect: SummonEffect) {
        summonHapticFor(effect)?.let(haptics()::perform)
        // While carrying an app the ring only shows where it would go: nothing launches, keeps or opens the menu.
        if (dropping != null) return
        when (effect) {
            SummonEffect.MenuRequested, is SummonEffect.Tapped -> menuOpen = true
            SummonEffect.FavouritesHidden -> dockIcons.clear()
            is SummonEffect.KeepCard -> keptCard = model().entry(effect.path, effect.index)
            else -> summonActionFor(effect, model())?.let(onAction())
        }
    }
}

/**
 * Turns one pointer's press, moves and release into [SummonEvent]s. Moves are consumed only while the ring is open, so
 * a swipe that starts before it arms is still a swipe; a gesture cut short (another surface took it) cancels.
 */
internal fun Modifier.summonInput(controller: SummonController): Modifier =
    pointerInput(controller) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            controller.press(down.position, down.uptimeMillis)
            var finished = false
            try {
                while (!finished) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        controller.dispatch(SummonEvent.Up(change?.uptimeMillis ?: SystemClock.uptimeMillis()))
                        finished = true
                    } else {
                        controller.move(change.position, change.uptimeMillis)
                        if (controller.phase is SummonPhase.Open) change.consume()
                    }
                }
            } finally {
                if (!finished && controller.phase != SummonPhase.Idle) controller.dispatch(SummonEvent.Cancel)
            }
        }
    }

private fun Offset.toRingPoint(): RingPoint = RingPoint(x, y)
