package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.GlassSurface
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonOuterChip
import com.riffle.core.domain.launcher.summon.SummonOuterRing
import com.riffle.core.domain.launcher.summon.SummonReachLevels
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonReachSlot
import com.riffle.core.domain.launcher.summon.SummonRingGeometry
import kotlin.math.cos
import kotlin.math.sin

/** The touch target of a chip; the disc inside draws smaller. */
private val CHIP_TARGET: Dp = 48.dp
private val CHIP_DISC: Dp = 40.dp
private val CHIP_ICON: Dp = 24.dp

/**
 * The outer ring of the aimed item [slot]: its chips, 20 degrees apart either side of its direction, at [outerRadius]
 * from the ring's centre. They are dim until the finger is out on the ring, and the one under the finger stands out.
 */
@Composable
internal fun SummonReachChips(
    phase: SummonReachPhase.Open,
    slot: SummonReachSlot.Item,
    model: SummonReachModel,
    appIconLoader: AppIconLoader,
    outerRadius: Float,
) {
    val position = phase.aim ?: return
    val owner = (phase.path + slot.step).filter { it != SummonReachLevels.MORE_STEP }
    val angle = SummonRingGeometry.baseAngles(SummonReachLevels.POSITIONS)[position]
    val half = with(LocalDensity.current) { CHIP_TARGET.toPx() / 2f }
    model.plan.chipsOf(phase.path, slot).forEach { (offset, chip) ->
        val at = chipPoint(phase.layout.centre, outerRadius, angle + SummonOuterRing.STEP_DEGREES * offset)
        val label = chipLabel(chip, owner, model)
        ReachChip(
            chip = chip,
            entry = (chip as? SummonOuterChip.Child)?.let { model.entryAt(owner + it.index) },
            weight = chipWeight(phase, offset),
            description = label,
            appIconLoader = appIconLoader,
            modifier = Modifier.offset { at.toTopLeft(half) },
        )
    }
}

private fun chipPoint(
    centre: RingPoint,
    radius: Float,
    degrees: Float,
): RingPoint {
    val radians = Math.toRadians(degrees.toDouble())
    return RingPoint(centre.x + (radius * cos(radians)).toFloat(), centre.y + (radius * sin(radians)).toFloat())
}

/** Dim until the finger is out on the outer ring, then regular, and the chip under it the heaviest. */
private fun chipWeight(
    phase: SummonReachPhase.Open,
    offset: Int,
): GlassWeight =
    when {
        phase.outer && phase.chip == offset -> GlassWeight.Thick
        phase.outer -> GlassWeight.Regular
        else -> GlassWeight.Thin
    }

@Composable
private fun chipLabel(
    chip: SummonOuterChip,
    owner: List<Int>,
    model: SummonReachModel,
): String {
    val name = model.entryAt(owner)?.label.orEmpty()
    return when (chip) {
        SummonOuterChip.Edit -> stringResource(R.string.summon_reach_chip_edit, name)
        SummonOuterChip.GoIn -> stringResource(R.string.summon_reach_chip_open, name)
        SummonOuterChip.All -> stringResource(R.string.summon_reach_chip_all, name)
        is SummonOuterChip.Child -> model.entryAt(owner + chip.index)?.label.orEmpty()
    }
}

@Composable
@Suppress("LongParameterList") // One chip: what it is, how heavy it draws, how it is spoken, where it sits.
private fun ReachChip(
    chip: SummonOuterChip,
    entry: SummonEntry?,
    weight: GlassWeight,
    description: String,
    appIconLoader: AppIconLoader,
    modifier: Modifier,
) {
    val edge = if (weight == GlassWeight.Thick) MaterialTheme.colorScheme.primary else Color.Unspecified
    Box(
        modifier.size(CHIP_TARGET).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(modifier = Modifier.size(CHIP_DISC), weight = weight, shape = CircleShape, edgeTint = edge) {
            Box(Modifier.size(CHIP_DISC), contentAlignment = Alignment.Center) {
                when {
                    entry != null -> Box(Modifier.size(CHIP_ICON)) { SlotGlyph(entry, appIconLoader) }
                    chip == SummonOuterChip.Edit -> Icon(Icons.Filled.Edit, contentDescription = null)
                    chip == SummonOuterChip.All -> Icon(Icons.Filled.MoreVert, contentDescription = null)
                    else -> Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

/** The direction of ring [position] in words ("up", "right", ...), for the spoken name of what sits there. */
@Composable
internal fun reachDirectionLabel(position: Int): String =
    stringResource(
        when (position) {
            0 -> R.string.summon_reach_dir_up
            1 -> R.string.summon_reach_dir_up_right
            2 -> R.string.summon_reach_dir_right
            3 -> R.string.summon_reach_dir_down_right
            4 -> R.string.summon_reach_dir_down
            5 -> R.string.summon_reach_dir_down_left
            6 -> R.string.summon_reach_dir_left
            else -> R.string.summon_reach_dir_up_left
        },
    )
