package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.riffle.app.launcher.designsystem.RiffleSpacing

/** The space the card is laid out in: beside the ring when the area has an anchor, else the placement's area. */
internal fun BoxScope.readoutAreaModifier(
    area: SummonReadoutArea,
    insets: PaddingValues,
    density: Float,
): Modifier {
    val anchor = area.anchor
    return if (anchor == null) {
        Modifier
            .align(area.placement.areaAlignment())
            .then(area.placement.areaSize())
            .padding(insets)
            .padding(RiffleSpacing.l)
    } else {
        val edge = (anchor.edge / density).dp
        val region =
            if (anchor.above) {
                Modifier.fillMaxWidth().height(
                    edge,
                )
            } else {
                Modifier.fillMaxSize().padding(top = edge)
            }
        Modifier.align(Alignment.TopStart).then(region).padding(horizontal = RiffleSpacing.l)
    }
}

/** Where the card sits in its area: against the ring when anchored, else as the placement says. */
internal fun SummonReadoutArea.cardAlignment(): Alignment =
    when (anchor?.above) {
        true -> Alignment.BottomCenter
        false -> Alignment.TopCenter
        null -> placement.cardAlignment()
    }

/** The part of the screen the readout may use: all of it, or one half. */
private fun SummonReadoutPlacement.areaAlignment(): Alignment =
    when (this) {
        SummonReadoutPlacement.RIGHT_HALF -> AbsoluteAlignment.TopRight
        SummonReadoutPlacement.LEFT_HALF -> AbsoluteAlignment.TopLeft
        SummonReadoutPlacement.TOP, SummonReadoutPlacement.BOTTOM -> Alignment.TopStart
    }

private fun SummonReadoutPlacement.areaSize(): Modifier =
    when (this) {
        SummonReadoutPlacement.LEFT_HALF, SummonReadoutPlacement.RIGHT_HALF ->
            Modifier.fillMaxHeight().fillMaxWidth(HALF)
        SummonReadoutPlacement.TOP, SummonReadoutPlacement.BOTTOM -> Modifier.fillMaxSize()
    }

/** Where the card sits in its area: away from the thumb on one screen, centred in a half. */
private fun SummonReadoutPlacement.cardAlignment(): Alignment =
    when (this) {
        SummonReadoutPlacement.TOP, SummonReadoutPlacement.LEFT_HALF, SummonReadoutPlacement.RIGHT_HALF ->
            Alignment.TopCenter
        SummonReadoutPlacement.BOTTOM -> Alignment.BottomCenter
    }

private const val HALF = 0.5f
