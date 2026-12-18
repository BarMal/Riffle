package com.riffle.app.launcher.summon

import android.os.SystemClock
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.LauncherHaptics
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.glance.labelRes
import com.riffle.core.domain.launcher.LauncherShellState
import com.riffle.core.domain.launcher.settings.EffectiveFeatures
import com.riffle.core.domain.launcher.summon.RingBounds
import com.riffle.core.domain.launcher.summon.SummonDockMode
import com.riffle.core.domain.launcher.summon.SummonFeel
import com.riffle.core.domain.launcher.summon.SummonReachConfig
import com.riffle.core.domain.launcher.summon.SummonReachEvent
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonSettings
import kotlinx.coroutines.delay

private val REACH_RADIUS = 108.dp
private val REACH_CLEARANCE = 34.dp
private val REACH_DEAD_ZONE = 28.dp
private val REACH_OUTER_GAP = 64.dp

/** The reach-through ring on one Home: its gesture, what it holds, and the sizes it was set up with. */
internal class SummonReachSession(
    val controller: SummonReachController,
    val model: SummonReachModel,
    val config: SummonReachConfig,
) {
    val open: Boolean get() = controller.phase is SummonReachPhase.Open
}

/** The size of Home and the system bars on it, which keep the ring's positions on screen. */
internal class SummonReachWindow(
    val width: Dp,
    val height: Dp,
    val insets: PaddingValues,
)

/** What the controller reads at each event, kept current across recompositions. */
private class ReachInputs(
    val haptics: LauncherHaptics,
    val onAction: (LauncherShellAction) -> Unit,
    val model: SummonReachModel,
    val config: SummonReachConfig,
    val settings: SummonSettings,
)

/**
 * The reach-through ring for this Home (settings choose it with `reach`), or null while the earlier ring is in use.
 * Time only matters to arming, so a deadline is all it waits for.
 */
@Composable
@Suppress("LongParameterList") // The shell's dependencies, the window, and the two things the ring opens.
internal fun rememberSummonReach(
    state: LauncherShellState,
    extras: SummonRingExtras,
    haptics: LauncherHaptics,
    onAction: (LauncherShellAction) -> Unit,
    window: SummonReachWindow,
    openMenu: () -> Unit,
    openEditor: () -> Unit,
): SummonReachSession? {
    val settings = state.launcherSettings.summon
    if (!settings.reach) return null
    val context = LocalContext.current
    val favourites = stringResource(R.string.summon_favourites)
    val allApps = stringResource(R.string.summon_reach_all_apps)
    val open = stringResource(R.string.summon_reach_open)
    val model =
        remember(
            settings,
            state.homeLayout,
            state.installedApps,
            state.notificationGroupsByApp,
            extras,
            allApps,
            open,
        ) {
            val labels = SummonReachLabels({ kind -> context.getString(kind.labelRes()) }, favourites, allApps, open)
            summonReachModel(
                SummonReachSource(
                    settings,
                    state.homeLayout,
                    state.installedApps,
                    state.notificationGroupsByApp,
                    extras,
                    labels,
                ),
            )
        }
    val config = rememberSummonReachConfig(window, settings.feel, settings.timings.acceptMillis)
    val latest = rememberUpdatedState(ReachInputs(haptics, onAction, model, config, settings))
    val controller =
        remember {
            SummonReachController(
                haptics = { latest.value.haptics },
                onAction = { latest.value.onAction },
                model = { latest.value.model },
                config = { latest.value.config },
                openMenu = openMenu,
                openEditor = openEditor,
                settings = { latest.value.settings },
            )
        }
    LaunchedEffect(controller.phase) {
        val deadline = controller.nextDeadline() ?: return@LaunchedEffect
        delay((deadline - SystemClock.uptimeMillis()).coerceAtLeast(0))
        controller.dispatch(SummonReachEvent.Tick(SystemClock.uptimeMillis()))
    }
    return remember(controller, model, config) { SummonReachSession(controller, model, config) }
}

/** Sizes in pixels for this window: positions stay inside the system bars by half a slot, the outer ring beyond. */
@Composable
private fun rememberSummonReachConfig(
    window: SummonReachWindow,
    feel: SummonFeel,
    backMillis: Int,
): SummonReachConfig {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    return remember(window.width, window.height, window.insets, feel, backMillis, density, layoutDirection, touchSlop) {
        with(density) {
            val half = SUMMON_SLOT_SIZE.toPx() / 2f
            val insets = window.insets
            val radius = REACH_RADIUS.toPx()
            SummonReachConfig(
                armMillis = feel.armMillis,
                bounds =
                    RingBounds(
                        left = insets.calculateLeftPadding(layoutDirection).toPx() + half,
                        top = insets.calculateTopPadding().toPx() + half,
                        right = window.width.toPx() - insets.calculateRightPadding(layoutDirection).toPx() - half,
                        bottom = window.height.toPx() - insets.calculateBottomPadding().toPx() - half,
                    ),
                radius = radius,
                clearance = REACH_CLEARANCE.toPx(),
                deadZone = REACH_DEAD_ZONE.toPx(),
                pushThrough = feel.pushThroughDp.dp.toPx(),
                touchSlop = touchSlop,
                outerRadius = radius + REACH_OUTER_GAP.toPx(),
                backMillis = backMillis,
            )
        }
    }
}

/** The pointer input for Home: the reach-through ring's when there is one, else the earlier ring's. */
internal fun summonInputModifier(
    earlier: SummonController,
    reach: SummonReachSession?,
): Modifier = if (reach != null) Modifier.summonReachInput(reach.controller) else Modifier.summonInput(earlier)

/**
 * What both rings need beyond the settings and Home: each app's quick actions, Most used, and the shortcuts' names.
 * Kept as one object so it is built once for whichever ring is showing.
 */
@Composable
internal fun rememberSummonRingExtras(
    state: LauncherShellState,
    mostUsed: SummonMostUsed?,
    features: EffectiveFeatures,
): SummonRingExtras {
    val context = LocalContext.current
    val appInfoLabel = stringResource(R.string.menu_app_info)
    val settings = state.launcherSettings.summon
    val appLabels = remember(state.installedApps) { state.installedApps.associate { it.identity to it.label } }
    return remember(settings, state.appShortcutsByApp, appLabels, appInfoLabel, mostUsed, features) {
        SummonRingExtras(
            actions = SummonAppActionSource(state.appShortcutsByApp, appInfoLabel),
            mostUsed = mostUsed,
            shortcuts =
                SummonShortcutSource(
                    actions = features.summonLauncherActions(),
                    appShortcuts = state.appShortcutsByApp,
                    dockToggle =
                        LauncherShellAction.SetSummonSettings(settings.withDockToggled()).takeIf {
                            settings.dockMode == SummonDockMode.DOCKED
                        },
                ) { summonShortcutLabel(context, it, appLabels::get) },
        )
    }
}
