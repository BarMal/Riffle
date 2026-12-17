package com.riffle.app.launcher.summon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.GlassSurface
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.summon.SummonCoach
import com.riffle.core.domain.launcher.summon.SummonCoachStep
import com.riffle.core.domain.launcher.summon.SummonSettings

private val COACH_MAX_WIDTH = 420.dp
private val MIN_TOUCH = 48.dp

/** The line each coach step shows, and the one beneath it that says how. */
private val COACH_TITLES: Map<SummonCoachStep, Int> =
    mapOf(
        SummonCoachStep.HOLD to R.string.summon_coach_hold,
        SummonCoachStep.AIM to R.string.summon_coach_aim,
        SummonCoachStep.PUSH to R.string.summon_coach_push,
    )

private val COACH_DETAILS: Map<SummonCoachStep, Int> =
    mapOf(
        SummonCoachStep.HOLD to R.string.summon_coach_hold_detail,
        SummonCoachStep.AIM to R.string.summon_coach_aim_detail,
        SummonCoachStep.PUSH to R.string.summon_coach_push_detail,
    )

/**
 * The first-run coach over Summon Home: [step] of the three lines that teach the ring, at the bottom out of the way
 * of a hold. It is a glass card with a Next (Got it on the last) and a Skip, each a 48 dp target, so it can always
 * be dismissed without the gesture. It appears without motion when [reducedMotion] is on.
 */
@Composable
internal fun SummonCoachCard(
    step: SummonCoachStep?,
    reducedMotion: Boolean,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(RiffleSpacing.l),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = step != null,
            enter = if (reducedMotion) EnterTransition.None else fadeIn(),
            exit = if (reducedMotion) ExitTransition.None else fadeOut(),
        ) {
            if (step != null) CoachBody(step, onNext, onDismiss)
        }
    }
}

@Composable
private fun CoachBody(
    step: SummonCoachStep,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val last = SummonCoach.isLast(step)
    GlassSurface(
        modifier = Modifier.widthIn(max = COACH_MAX_WIDTH).fillMaxWidth(),
        weight = GlassWeight.Thick,
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(Modifier.padding(RiffleSpacing.l), verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
            Text(
                stringResource(R.string.summon_coach_step, step.ordinal + 1, SummonCoachStep.entries.size),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                stringResource(COACH_TITLES.getValue(step)),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(COACH_DETAILS.getValue(step)), style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.sizeIn(minHeight = MIN_TOUCH)) {
                    Text(stringResource(R.string.summon_coach_skip))
                }
                FilledTonalButton(
                    onClick = if (last) onDismiss else onNext,
                    modifier = Modifier.sizeIn(minHeight = MIN_TOUCH),
                ) {
                    Text(stringResource(if (last) R.string.summon_coach_done else R.string.summon_coach_next))
                }
            }
        }
    }
}

/**
 * The coach for one Home with the reach-through ring: it shows while the ring is closed and the coach has not been
 * shown, follows what the user has done, and goes (storing that it was shown) when dismissed or after the first launch
 * from the ring.
 */
@Composable
internal fun SummonReachCoach(
    session: SummonReachSession,
    settings: SummonSettings,
    reducedMotion: Boolean,
    onAction: (LauncherShellAction) -> Unit,
) {
    val controller = session.controller
    val progress = controller.coach
    val step = SummonCoach.step(progress, settings.coachShown).takeIf { !session.open }
    val dismiss = { onAction(LauncherShellAction.SetSummonSettings(settings.withCoachShown())) }
    LaunchedEffect(progress.launched, settings.coachShown) {
        if (progress.launched && !settings.coachShown) dismiss()
    }
    SummonCoachCard(
        step = step,
        reducedMotion = reducedMotion,
        onNext = { controller.coach = progress.advancedByHand() },
        onDismiss = dismiss,
    )
}
