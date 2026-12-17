package com.riffle.app.launcher.summon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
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
import com.riffle.core.domain.launcher.summon.SummonReachLevels
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonReachRole
import com.riffle.core.domain.launcher.summon.SummonReachSlot
import kotlin.math.roundToInt

private val GHOST_SIZE: Dp = 20.dp
private val HUB_SIZE: Dp = 44.dp
private val DOT_SIZE: Dp = 14.dp

/**
 * The open reach-through ring: the eight positions of the level showing around the ring's centre (items, Back, More,
 * and at the top faint markers where a position is empty), the hub with the level's own glyph below the top, the aimed
 * item's outer ring, and the dot where the thumb really is (the ring stops at a screen edge; the dot does not).
 */
@Composable
internal fun SummonReachRing(
    phase: SummonReachPhase.Open,
    model: SummonReachModel,
    appIconLoader: AppIconLoader,
    look: SummonRingLook,
    outerRadius: Float,
    /** How long the ring takes to slide to a new centre and to fade a new level in; 0 for no motion. */
    motionMillis: Int = 0,
    /** Whether the aimed item's outer ring is drawn; off while carrying an app, which only picks a position. */
    showChips: Boolean = true,
) {
    val slots = model.plan.levels.slots(phase.path, phase.entryPositions)
    val half = with(LocalDensity.current) { SUMMON_SLOT_SIZE.toPx() / 2f }
    val appear = rememberReachAppear(phase.path, motionMillis)
    if (phase.path.isNotEmpty()) ReachHub(phase, model, appIconLoader, motionMillis)
    slots.forEachIndexed { position, slot ->
        val at = rememberReachPoint(phase.layout.position(position), motionMillis)
        val place = Modifier.offset { at.toTopLeft(half) }.graphicsLayer { alpha = appear.value }
        ReachSlot(slot, position, phase, model, appIconLoader, look, place)
    }
    val aimed = phase.aim?.let { slots[it] as? SummonReachSlot.Item }
    if (aimed != null && showChips) SummonReachChips(phase, aimed, model, appIconLoader, outerRadius)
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
        SummonReachSlot.Back ->
            ReachGlyph(
                aimed = aimed,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                size = look.iconSize,
                description = stringResource(R.string.summon_reach_back_description, direction),
                modifier = place,
            )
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
            shape = CircleShape,
        ) {
            Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null)
            }
        }
    }
}

/** The level you are in, at the ring's centre: the item that was pushed through. */
@Composable
private fun ReachHub(
    phase: SummonReachPhase.Open,
    model: SummonReachModel,
    appIconLoader: AppIconLoader,
    motionMillis: Int,
) {
    val parent = model.entryAt(phase.path.dropLastWhile { it == SummonReachLevels.MORE_STEP }) ?: return
    val half = with(LocalDensity.current) { HUB_SIZE.toPx() / 2f }
    val centre = rememberReachPoint(phase.layout.centre, motionMillis)
    GlassSurface(
        modifier = Modifier.offset { centre.toTopLeft(half) }.size(HUB_SIZE),
        weight = GlassWeight.Thin,
        shape = CircleShape,
    ) {
        Box(Modifier.size(HUB_SIZE), contentAlignment = Alignment.Center) { SlotGlyph(parent, appIconLoader) }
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
