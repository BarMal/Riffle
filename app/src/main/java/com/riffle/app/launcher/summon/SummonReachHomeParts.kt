package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.riffle.app.launcher.HomeExternalDrag
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.LauncherWidgetRenderers
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.LauncherShellState

/** Where the Library's drag of an app finds Summon: the reach-through ring when there is one, else the earlier ring. */
@Composable
internal fun SummonDropRegistration(
    controller: SummonController,
    reach: SummonReachSession?,
    onDropTarget: (HomeExternalDrag?) -> Unit,
) {
    DisposableEffect(controller, reach?.controller) {
        val target =
            if (reach != null) {
                SummonReachDropTarget(reach.controller) { controller.root }
            } else {
                SummonDropTarget(controller)
            }
        onDropTarget(target)
        onDispose { onDropTarget(null) }
    }
}

/** TalkBack's route to what the ring in use holds: the reach-through ring's eight positions, or the earlier ring's. */
@Composable
internal fun rememberSummonHomeActions(
    reach: SummonReachSession?,
    model: SummonRingModel,
    onAction: (LauncherShellAction) -> Unit,
    openMenu: () -> Unit,
): List<CustomAccessibilityAction> =
    if (reach != null) {
        rememberSummonReachAccessibilityActions(reach.model, onAction, openMenu)
    } else {
        rememberSummonAccessibilityActions(model, onAction, openMenu)
    }

/**
 * Home's header: at the top as before, or with the reach-through ring open and nothing aimed, moved clear of the ring
 * to where the readout card would sit, sliding there unless motion is reduced.
 */
@Composable
@Suppress("LongParameterList") // The shell's state and renderers, the window, and what the header runs.
internal fun SummonHomeHeader(
    state: LauncherShellState,
    widgetRenderers: LauncherWidgetRenderers,
    onAction: (LauncherShellAction) -> Unit,
    reach: SummonReachSession?,
    insets: PaddingValues,
    screen: SummonScreen,
) {
    val settings = state.launcherSettings.summon
    val header: @Composable (Modifier) -> Unit = { modifier ->
        SummonHeaderArea(
            header = settings.header,
            homeLayout = state.homeLayout,
            widgetViewFactory = widgetRenderers.viewFactory,
            onAction = onAction,
            modifier = modifier,
        )
    }
    if (reach == null) {
        header(Modifier.padding(insets).padding(RiffleSpacing.l))
    } else {
        val reduced = state.launcherSettings.motion.reducedMotion
        SummonReachHeaderSlot(
            spot = summonHeaderSpot(reach.headerPlacement(screen)),
            millis = summonReachMotionMillis(reduced, settings.timings.slideMillis),
            insets = insets,
        ) { header(Modifier) }
    }
}
