package com.riffle.app.launcher.summon

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import com.riffle.app.launcher.LauncherHaptics
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonCoachProgress
import com.riffle.core.domain.launcher.summon.SummonEffect
import com.riffle.core.domain.launcher.summon.SummonReach
import com.riffle.core.domain.launcher.summon.SummonReachConfig
import com.riffle.core.domain.launcher.summon.SummonReachEffect
import com.riffle.core.domain.launcher.summon.SummonReachEvent
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.topOnly

/**
 * Summon's live state on one Home with the reach-through ring: the reducer's phase. It feeds events to [SummonReach]
 * and acts on the effects; the providers are read at each event, so it always uses the current model, config, haptics
 * and action handler. The menu and the ring editor are Home's, reached through [openMenu] and [openEditor].
 */
@Stable
internal class SummonReachController(
    private val haptics: () -> LauncherHaptics,
    private val onAction: () -> (LauncherShellAction) -> Unit,
    private val model: () -> SummonReachModel,
    private val config: () -> SummonReachConfig,
    private val openMenu: () -> Unit,
    private val openEditor: () -> Unit,
    private val settings: () -> SummonSettings,
) {
    var phase: SummonReachPhase by mutableStateOf(SummonReachPhase.Idle)
        private set

    /** The app being carried onto the ring from the Library; null when no drag is under way. */
    var dropping: AppIdentity? by mutableStateOf(null)
        private set

    /** The top position the editor was asked to open on (an item's Edit chip); the host clears it when it closes. */
    var editFocus: Int? by mutableStateOf(null)

    /** What the user has done with the ring so far, for the first-run coach. */
    var coach: SummonCoachProgress by mutableStateOf(SummonCoachProgress())

    fun press(
        position: Offset,
        atMillis: Long,
    ) = dispatch(SummonReachEvent.Down(position.toRingPoint(), atMillis))

    fun move(
        position: Offset,
        atMillis: Long,
    ) = dispatch(SummonReachEvent.Move(position.toRingPoint(), atMillis))

    fun dispatch(event: SummonReachEvent) {
        // Carrying an app only aims the top level: nothing opens a level, so the tree has no levels below it.
        val tree = if (dropping == null) model().plan.tree else model().plan.topOnly().tree
        val step = SummonReach.reduce(phase, event, config(), tree)
        phase = step.phase
        step.effects.forEach(::handle)
    }

    fun nextDeadline(): Long? = SummonReach.nextDeadline(phase, config())

    /** The ring opens around [point], as a hold there would, for [app] carried from the Library. */
    fun startDrop(
        app: AppIdentity,
        point: Offset,
        now: Long,
    ) {
        dropping = app
        press(point, now - config().armMillis)
        dispatch(SummonReachEvent.Tick(now))
    }

    /** Ends carrying the app: with [add], it goes where the ring was aimed (see [summonReachDropAction]). */
    fun finishDrop(add: Boolean) {
        val app = dropping
        val open = phase as? SummonReachPhase.Open
        if (add && app != null && open != null) summonReachDropAction(settings(), open.aim, app)?.let(onAction())
        dropping = null
        phase = SummonReachPhase.Idle
    }

    private fun handle(effect: SummonReachEffect) {
        summonReachHapticFor(effect)?.let(haptics()::perform)
        // While carrying an app the ring only shows where it would go: nothing launches, edits or opens the menu.
        if (dropping != null) return
        coach = coach.after(effect)
        when (effect) {
            SummonReachEffect.MenuRequested, is SummonReachEffect.Tapped -> openMenu()
            is SummonReachEffect.EditRequested -> {
                editFocus = effect.path.firstOrNull() ?: effect.position
                openEditor()
            }
            is SummonReachEffect.Launch -> model().actionAt(effect.path)?.let(onAction())
            is SummonReachEffect.PassedThrough ->
                swipeAction(SummonEffect.PassedThrough(effect.from, effect.to))?.let(onAction())
            else -> Unit
        }
    }
}

/**
 * Turns one pointer's press, moves and release into [SummonReachEvent]s. Moves are consumed only while the ring is
 * open, so a swipe that starts before it arms is still a swipe; a gesture cut short (another surface took it) cancels.
 */
internal fun Modifier.summonReachInput(controller: SummonReachController): Modifier =
    pointerInput(controller) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            controller.press(down.position, down.uptimeMillis)
            var finished = false
            try {
                while (!finished) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        controller.dispatch(SummonReachEvent.Up(change?.uptimeMillis ?: SystemClock.uptimeMillis()))
                        finished = true
                    } else {
                        controller.move(change.position, change.uptimeMillis)
                        if (controller.phase is SummonReachPhase.Open) change.consume()
                    }
                }
            } finally {
                if (!finished && controller.phase != SummonReachPhase.Idle) controller.dispatch(SummonReachEvent.Cancel)
            }
        }
    }

private fun Offset.toRingPoint(): RingPoint = RingPoint(x, y)
