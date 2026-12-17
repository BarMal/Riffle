package com.riffle.app.launcher

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.summon.toTopLeft
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.summon.RingBounds
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonFeel
import com.riffle.core.domain.launcher.summon.SummonPractice
import com.riffle.core.domain.launcher.summon.SummonPracticeResult
import com.riffle.core.domain.launcher.summon.SummonReach
import com.riffle.core.domain.launcher.summon.SummonReachConfig
import com.riffle.core.domain.launcher.summon.SummonReachEvent
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonReachRole
import com.riffle.core.domain.launcher.summon.SummonReachSlot
import kotlinx.coroutines.delay

private val PRACTICE_HEIGHT = 240.dp
private val PRACTICE_RADIUS = 76.dp
private val PRACTICE_CLEARANCE = 24.dp
private val PRACTICE_DEAD_ZONE = 24.dp
private val PRACTICE_OUTER_GAP = 44.dp
private val PRACTICE_SLOT = 40.dp
private val PRACTICE_DOT = 12.dp

/** The practice ring's gesture state: the real reducer's phase, and what the last step did. Nothing is launched. */
@Stable
private class SummonPracticeState {
    var phase: SummonReachPhase by mutableStateOf(SummonReachPhase.Idle)
        private set
    var result: SummonPracticeResult? by mutableStateOf(null)
        private set

    fun dispatch(
        event: SummonReachEvent,
        config: SummonReachConfig,
    ) {
        val step = SummonReach.reduce(phase, event, config, SummonPractice.plan.tree)
        phase = step.phase
        SummonPractice.resultOf(step.effects)?.let { result = it }
    }

    fun nextDeadline(config: SummonReachConfig): Long? = SummonReach.nextDeadline(phase, config)
}

/**
 * A place to try [feel] without leaving Settings: hold, aim and push through a dummy ring of eight, driven by the same
 * reducer as Home's. A line below says what just happened; no app is launched.
 */
@Composable
internal fun SummonPracticeCard(feel: SummonFeel) {
    val state = remember { SummonPracticeState() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val config by rememberUpdatedState(practiceConfig(size, feel))
    LaunchedEffect(state.phase) {
        val deadline = state.nextDeadline(config) ?: return@LaunchedEffect
        delay((deadline - SystemClock.uptimeMillis()).coerceAtLeast(0))
        state.dispatch(SummonReachEvent.Tick(SystemClock.uptimeMillis()), config)
    }
    val description = stringResource(R.string.settings_summon_practice_area)
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_summon_practice_title),
            style = MaterialTheme.typography.titleSmall,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(PRACTICE_HEIGHT)
                .onSizeChanged { size = it }
                .semantics { contentDescription = description }
                .practiceInput(state) { config },
        ) {
            GlassSurface(
                modifier = Modifier.fillMaxSize(),
                weight = GlassWeight.Thin,
                shape = RoundedCornerShape(16.dp),
            )
            when (val phase = state.phase) {
                is SummonReachPhase.Open -> PracticeRing(phase)
                else -> PracticeIdle()
            }
        }
        Text(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            text = practiceLine(state.result),
            style = MaterialTheme.typography.bodyMedium,
        )
        SettingsSecondaryText(text = stringResource(R.string.settings_summon_practice_hint))
    }
}

/** Sizes in pixels for the practice area: the ring stays inside it by half a slot. */
@Composable
private fun practiceConfig(
    size: IntSize,
    feel: SummonFeel,
): SummonReachConfig {
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    return remember(size, feel, density, touchSlop) {
        with(density) {
            val half = PRACTICE_SLOT.toPx() / 2f
            val radius = PRACTICE_RADIUS.toPx()
            SummonReachConfig(
                armMillis = feel.armMillis,
                bounds = RingBounds(half, half, size.width - half, size.height - half),
                radius = radius,
                clearance = PRACTICE_CLEARANCE.toPx(),
                deadZone = PRACTICE_DEAD_ZONE.toPx(),
                pushThrough = feel.pushThroughDp.dp.toPx(),
                touchSlop = touchSlop,
                outerRadius = radius + PRACTICE_OUTER_GAP.toPx(),
            )
        }
    }
}

/** Feeds one pointer's press, moves and release to [state]; a gesture cut short cancels it. */
private fun Modifier.practiceInput(
    state: SummonPracticeState,
    config: () -> SummonReachConfig,
): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val origin = RingPoint(down.position.x, down.position.y)
            state.dispatch(SummonReachEvent.Down(origin, down.uptimeMillis), config())
            var finished = false
            try {
                while (!finished) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        val at = change?.uptimeMillis ?: SystemClock.uptimeMillis()
                        state.dispatch(SummonReachEvent.Up(at), config())
                        finished = true
                    } else {
                        val point = RingPoint(change.position.x, change.position.y)
                        state.dispatch(SummonReachEvent.Move(point, change.uptimeMillis), config())
                        if (state.phase is SummonReachPhase.Open) change.consume()
                    }
                }
            } finally {
                if (!finished && state.phase != SummonReachPhase.Idle) state.dispatch(SummonReachEvent.Cancel, config())
            }
        }
    }

@Composable
private fun PracticeIdle() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.settings_summon_practice_idle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The open practice ring: the level's positions around its centre, and the dot where the finger is. */
@Composable
private fun PracticeRing(phase: SummonReachPhase.Open) {
    val slots = SummonPractice.plan.levels.slots(phase.path, phase.entryPositions)
    val density = LocalDensity.current
    val slotHalf = with(density) { PRACTICE_SLOT.toPx() / 2f }
    slots.forEachIndexed { position, slot ->
        val at = phase.layout.position(position).toTopLeft(slotHalf)
        PracticeSlot(slot, phase, phase.aim == position, Modifier.offset { at })
    }
    val dotHalf = with(density) { PRACTICE_DOT.toPx() / 2f }
    Box(
        Modifier
            .offset { phase.finger.toTopLeft(dotHalf) }
            .size(PRACTICE_DOT)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
    )
}

@Composable
private fun PracticeSlot(
    slot: SummonReachSlot,
    phase: SummonReachPhase.Open,
    aimed: Boolean,
    place: Modifier,
) {
    when {
        slot is SummonReachSlot.Back ->
            PracticeDisc(aimed, place) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.settings_summon_practice_back))
            }
        slot is SummonReachSlot.Item && slot.item.role == SummonReachRole.MORE ->
            PracticeDisc(aimed, place) {
                Icon(Icons.Filled.MoreVert, stringResource(R.string.settings_summon_practice_more))
            }
        slot is SummonReachSlot.Item -> {
            val label = SummonPractice.plan.nodeAt(phase.path + slot.step)?.label.orEmpty()
            PracticeDisc(aimed, place.semantics { contentDescription = label }) {
                Text(label.take(1), style = MaterialTheme.typography.titleMedium)
            }
        }
        else -> Unit
    }
}

/** One position of the practice ring: a glass disc, brighter while aimed at. */
@Composable
private fun PracticeDisc(
    aimed: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    GlassSurface(
        modifier = modifier.size(PRACTICE_SLOT),
        weight = if (aimed) GlassWeight.Regular else GlassWeight.Thin,
        shape = CircleShape,
        tint = if (aimed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    ) {
        Box(Modifier.size(PRACTICE_SLOT), contentAlignment = Alignment.Center) { content() }
    }
}

/** The line under the area: what the last gesture did. */
@Composable
private fun practiceLine(result: SummonPracticeResult?): String =
    when (result) {
        null -> stringResource(R.string.settings_summon_practice_idle)
        SummonPracticeResult.Ready -> stringResource(R.string.settings_summon_practice_ready)
        is SummonPracticeResult.Opened -> stringResource(R.string.settings_summon_practice_opened, result.label)
        is SummonPracticeResult.WentInto -> stringResource(R.string.settings_summon_practice_went_into, result.label)
        SummonPracticeResult.WentBack -> stringResource(R.string.settings_summon_practice_went_back)
        is SummonPracticeResult.Edit -> stringResource(R.string.settings_summon_practice_edit, result.label)
        SummonPracticeResult.Menu -> stringResource(R.string.settings_summon_practice_menu)
        SummonPracticeResult.Cancelled -> stringResource(R.string.settings_summon_practice_cancelled)
    }
