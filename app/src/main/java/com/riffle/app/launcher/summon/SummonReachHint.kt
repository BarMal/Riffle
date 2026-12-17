package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.LABEL_TEXT_SHADOW
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonReachCard
import kotlin.math.roundToInt

private val HINT_HEIGHT: Dp = 64.dp

/** The line floating by the ring when there is no card to say what to do. */
internal enum class ReachFloatingHint(val label: Int) {
    AIM(R.string.summon_reach_hint_aim),
    DROP(R.string.summon_reach_hint_drop),
}

/**
 * The floating hint: while carrying an app, how to place it; otherwise how to aim, only while the card is hidden (a
 * card has its own hint line). Null when hints are off.
 */
internal fun summonReachHint(
    card: SummonReachCard,
    dropping: Boolean,
    showHints: Boolean,
): ReachFloatingHint? =
    when {
        !showHints -> null
        dropping -> ReachFloatingHint.DROP
        card == SummonReachCard.Hidden -> ReachFloatingHint.AIM
        else -> null
    }

/** Where the hint's top edge sits: above the ring when there is room for it, else below. */
internal fun summonReachHintTop(
    centre: RingPoint,
    radius: Float,
    slotPx: Float,
    heightPx: Float,
): Float {
    val above = centre.y - radius - slotPx - heightPx
    return if (above > heightPx) above else centre.y + radius + slotPx
}

/** The hint in white with a shadow, centred above (or below) the ring, as the earlier ring's hint is. */
@Composable
internal fun SummonReachHintLabel(
    hint: ReachFloatingHint,
    centre: RingPoint,
    radius: Float,
) {
    val density = LocalDensity.current
    val slotPx = with(density) { SUMMON_SLOT_SIZE.toPx() }
    val top = summonReachHintTop(centre, radius, slotPx, with(density) { HINT_HEIGHT.toPx() })
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, top.roundToInt()) }
                .padding(horizontal = RiffleSpacing.l),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(hint.label),
            style = MaterialTheme.typography.labelMedium.copy(shadow = LABEL_TEXT_SHADOW),
            color = Color.White,
            textAlign = TextAlign.Center,
        )
    }
}
