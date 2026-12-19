package com.riffle.app.launcher.summon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.GlassSurface
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonReachRole
import com.riffle.core.domain.launcher.summon.SummonReachSlot
import kotlin.math.roundToInt

private val GHOST_SIZE: Dp = 20.dp
private val HUB_SIZE: Dp = 44.dp
private val DOT_SIZE: Dp = 14.dp

/**
 * The open reach-through ring: the eight positions of the level showing around the ring's centre (items, More, and at
 * the top faint markers where a position is empty), the hub with the way back below the top (it fills and the items
 * go out one by one while the thumb rests there, then the level above opens), the aimed item's outer ring, and the
 * dot where the thumb is. A level's items pop in one after another round the ring from where the thumb came in.
 */
@Composable
internal fun SummonReachRing(
    phase: SummonReachPhase.Open,
    model: SummonReachModel,
    appIconLoader: AppIconLoader,
    look: SummonRingLook,
    outerRadius: Float,
    timing: SummonReachTiming = SummonReachTiming(),
    /** Whether the aimed item's outer ring is drawn; off while carrying an app, which only picks a position. */
    showChips: Boolean = true,
) {
    val slots = model.plan.levels.slots(phase.path, phase.entryPositions)
    val half = with(LocalDensity.current) { SUMMON_SLOT_SIZE.toPx() / 2f }
    val motionMillis = timing.motionMillis
    val appear = rememberReachAppear(phase.path, motionMillis * SWEEP_MOTION_FACTOR)
    val rest = rememberReachRest(phase.restSince, timing.settleMillis, timing.backMillis)
    val from = rememberReachSweepFrom(phase.path, phase.entryPositions)
    // Where the thumb last aimed in this level is where it came to the hub from: the countdown starts there.
    val lastAim = remember(phase.path) { intArrayOf(from) }
    phase.aim?.let { lastAim[0] = it }
    val sweep = ReachSweep(from, lastAim[0], timing.clockwise)
    if (phase.path.isNotEmpty()) ReachHub(phase, rest, motionMillis, mirrored = timing.clockwise)
    slots.forEachIndexed { position, slot ->
        val at = rememberReachPoint(phase.layout.position(position), motionMillis)
        // Under reduced motion the items stay as they are: the hub's fill alone shows the rest.
        val place =
            Modifier
                .offset { at.toTopLeft(half) }
                .graphicsLayer {
                    val shown = if (motionMillis > 0) reachShown(position, sweep, appear.value, rest.value) else 1f
                    alpha = shown
                    scaleX = reachPop(shown)
                    scaleY = reachPop(shown)
                }
        ReachSlot(slot, position, phase, model, appIconLoader, look, place)
    }
    val aimed = phase.aim?.let { slots[it] as? SummonReachSlot.Item }
    if (aimed != null && showChips) SummonReachChips(phase, aimed, model, outerRadius)
    ReachDot(phase.finger)
}

@Composable
@Suppress("LongParameterList") // One position's slot, the phase it is drawn in, and how.
private fun ReachSlot(
    slot: SummonReachSlot,
    position: Int,
    phase: SummonReachPhase.Open,
    model: SummonReachModel,
    appIconLoader: AppIconLoader,
    look: SummonRingLook,
    place: Modifier,
) {
    val aimed = phase.aim == position
    val direction = reachDirectionLabel(position)
    when (slot) {
        SummonReachSlot.Empty -> if (phase.path.isEmpty()) ReachGhost(place) else Unit
        is SummonReachSlot.Item ->
            if (slot.item.role == SummonReachRole.MORE) {
                val more = stringResource(R.string.summon_reach_more)
                ReachGlyph(
                    aimed = aimed,
                    icon = Icons.Filled.MoreVert,
                    size = look.iconSize,
                    description = stringResource(R.string.summon_reach_item_description, more, direction),
                    modifier = place,
                )
            } else {
                model.entryAt(phase.path + slot.step)?.let { entry ->
                    val description = stringResource(R.string.summon_reach_item_description, entry.label, direction)
                    SummonSlot(entry, aimed, appIconLoader, look, place.semantics { contentDescription = description })
                }
            }
    }
}

/** A position with nothing in it, at the top level only: a small thin marker, so the eight places read as a ring. */
@Composable
private fun ReachGhost(place: Modifier) {
    Box(place.size(SUMMON_SLOT_SIZE), contentAlignment = Alignment.Center) {
        GlassSurface(modifier = Modifier.size(GHOST_SIZE), weight = GlassWeight.Thin, shape = CircleShape)
    }
}

/** A glass disc with an icon, the size of the icons beside it: Back and More, which have no entry to draw. */
@Composable
private fun ReachGlyph(
    aimed: Boolean,
    icon: ImageVector,
    size: Dp,
    description: String,
    modifier: Modifier,
) {
    Box(
        modifier.size(SUMMON_SLOT_SIZE).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier.size(size),
            weight = if (aimed) GlassWeight.Regular else GlassWeight.Thin,
            shape = rememberSummonDiscShape(),
        ) {
            Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null)
            }
        }
    }
}

/**
 * The way back up, at the ring's centre of any level below the top. While the thumb rests on it a ring fills round it
 * ([rest], 0..1) the way the items go out ([mirrored]: anticlockwise); when it is full the level above opens.
 */
@Composable
private fun ReachHub(
    phase: SummonReachPhase.Open,
    rest: State<Float>,
    motionMillis: Int,
    mirrored: Boolean,
) {
    val half = with(LocalDensity.current) { HUB_SIZE.toPx() / 2f }
    val centre = rememberReachPoint(phase.layout.centre, motionMillis)
    val resting = phase.restSince != null
    val back = stringResource(R.string.summon_reach_back)
    Box(Modifier.offset { centre.toTopLeft(half) }.size(HUB_SIZE), contentAlignment = Alignment.Center) {
        GlassSurface(
            modifier = Modifier.size(HUB_SIZE),
            weight = if (resting) GlassWeight.Regular else GlassWeight.Thin,
            shape = CircleShape,
        ) {
            Box(Modifier.size(HUB_SIZE), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = back)
            }
        }
        if (resting) {
            CircularProgressIndicator(
                progress = { rest.value },
                modifier = Modifier.size(HUB_SIZE).graphicsLayer { scaleX = if (mirrored) -1f else 1f },
            )
        }
    }
}

/** Where the thumb is, drawn above everything else on the ring. */
@Composable
private fun ReachDot(finger: RingPoint) {
    val half = with(LocalDensity.current) { DOT_SIZE.toPx() / 2f }
    Box(
        Modifier
            .offset { finger.toTopLeft(half) }
            .size(DOT_SIZE)
            .background(Color.White, CircleShape),
    )
}

internal fun RingPoint.toTopLeft(half: Float): IntOffset = IntOffset((x - half).roundToInt(), (y - half).roundToInt())
