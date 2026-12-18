package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.core.domain.launcher.LauncherShellState
import com.riffle.core.domain.launcher.summon.SummonReachCard
import com.riffle.core.domain.launcher.summon.SummonReachCards
import com.riffle.core.domain.launcher.summon.SummonReachPhase

/** The gap kept between the outer ring's chips and the card: half a slot and a little air. */
private val CARD_CLEARANCE = 36.dp

/**
 * Whether Home's header stays: while the ring is closed, while it is open at the top with nothing aimed (the card
 * then has nothing to say, and the header moves clear of the ring) and while an app is carried (no card then).
 * Otherwise the card takes the header's place.
 */
internal val SummonReachSession.headerShown: Boolean
    get() {
        val phase = controller.phase as? SummonReachPhase.Open ?: return true
        return controller.dropping != null || SummonReachCards.of(phase, model.plan) == SummonReachCard.Hidden
    }

/** The placement the header moves to while the ring is open (clear of it), or null while it is closed. */
internal fun SummonReachSession.headerPlacement(screen: SummonScreen): SummonReadoutPlacement? =
    (controller.phase as? SummonReachPhase.Open)?.let {
        summonReadoutPlacement(it.layout.centre, screen.heightPx, screen.fold, screen.density)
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
    val dropping = session.controller.dropping != null
    val reduced = state.launcherSettings.motion.reducedMotion
    val motionMillis = summonReachMotionMillis(reduced, settings.timings.slideMillis)
    SummonReachRing(
        phase = open,
        model = session.model,
        appIconLoader = appIconLoader,
        look = SummonRingLook(settings.iconSizeDp.dp, reduced),
        outerRadius = session.config.outerRadius,
        timing =
            SummonReachTiming(
                motionMillis = motionMillis,
                backMillis = session.config.backMillis,
                settleMillis = session.config.settleMillis,
                clockwise = !settings.invertRingMotion,
            ),
        showChips = !dropping,
    )
    val words = SummonReachWords(stringResource(R.string.summon_reach_more))
    val card = SummonReachCards.of(open, session.model.plan)
    summonReachHint(card, dropping, settings.showHints)?.let { hint ->
        SummonReachHintLabel(hint, open.layout.centre, open.layout.radius)
    }
    val placement = summonReadoutPlacement(open.layout.centre, screen.heightPx, screen.fold, screen.density)
    // On one screen the card sits beside the ring, clear of its outer ring; split side by side it keeps its half.
    val reach = session.config.outerRadius + with(LocalDensity.current) { CARD_CLEARANCE.toPx() }
    val anchor =
        if (screen.fold == SummonFold.None) {
            summonReadoutAnchor(open.layout.centre, reach, screen.heightPx)
        } else {
            null
        }
    val readout = summonReachReadout(card, open.path, session.model, words).takeIf { !dropping }
    readout?.let {
        SummonReadoutCard(
            readout = it,
            area = SummonReadoutArea(placement, anchor),
            live = false,
            showHint = settings.showHints,
            appIconLoader = appIconLoader,
            insets = insets,
        )
    }
}
