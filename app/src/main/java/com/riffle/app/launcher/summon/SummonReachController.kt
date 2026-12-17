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
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonEffect
import com.riffle.core.domain.launcher.summon.SummonReach
import com.riffle.core.domain.launcher.summon.SummonReachConfig
import com.riffle.core.domain.launcher.summon.SummonReachEffect
import com.riffle.core.domain.launcher.summon.SummonReachEvent
import com.riffle.core.domain.launcher.summon.SummonReachPhase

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
) {
    var phase: SummonReachPhase by mutableStateOf(SummonReachPhase.Idle)
        private set

    fun press(
        position: Offset,
        atMillis: Long,
    ) = dispatch(SummonReachEvent.Down(position.toRingPoint(), atMillis))

    fun move(
        position: Offset,
        atMillis: Long,
    ) = dispatch(SummonReachEvent.Move(position.toRingPoint(), atMillis))

    fun dispatch(event: SummonReachEvent) {
        val step = SummonReach.reduce(phase, event, config(), model().plan.tree)
        phase = step.phase
        step.effects.forEach(::handle)
    }

    fun nextDeadline(): Long? = SummonReach.nextDeadline(phase, config())

    private fun handle(effect: SummonReachEffect) {
        summonReachHapticFor(effect)?.let(haptics()::perform)
        when (effect) {
            SummonReachEffect.MenuRequested, is SummonReachEffect.Tapped -> openMenu()
            is SummonReachEffect.EditRequested -> openEditor()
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
