package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.core.domain.launcher.LauncherShellState
import com.riffle.core.domain.launcher.summon.SummonReachCard
import com.riffle.core.domain.launcher.summon.SummonReachCards
import com.riffle.core.domain.launcher.summon.SummonReachPhase

/**
 * Whether Home's header stays: while the ring is closed, and while it is open at the top with nothing aimed (the card
 * then has nothing to say). Otherwise the card takes the header's place.
 */
internal val SummonReachSession.headerShown: Boolean
    get() {
        val phase = controller.phase as? SummonReachPhase.Open ?: return true
        return SummonReachCards.of(phase, model.plan) == SummonReachCard.Hidden
    }

/** The reach-through ring under the thumb, and the card for what it is aimed at, shown at once. */
@Composable
internal fun SummonReachOverlay(
    session: SummonReachSession,
    state: LauncherShellState,
    appIconLoader: AppIconLoader,
    insets: PaddingValues,
    screen: SummonScreen,
) {
    val open = session.controller.phase as? SummonReachPhase.Open ?: return
    val settings = state.launcherSettings.summon
    SummonReachRing(
        phase = open,
        model = session.model,
        appIconLoader = appIconLoader,
        look = SummonRingLook(settings.iconSizeDp.dp, state.launcherSettings.motion.reducedMotion),
        outerRadius = session.config.outerRadius,
    )
    val words = SummonReachWords(stringResource(R.string.summon_reach_back), stringResource(R.string.summon_reach_more))
    val card = SummonReachCards.of(open, session.model.plan)
    val placement = summonReadoutPlacement(open.layout.centre, screen.heightPx, screen.fold, screen.density)
    summonReachReadout(card, open.path, session.model, words)?.let { readout ->
        SummonReadoutCard(
            readout = readout,
            area = SummonReadoutArea(placement),
            live = false,
            showHint = settings.showHints,
            appIconLoader = appIconLoader,
            insets = insets,
        )
    }
}
