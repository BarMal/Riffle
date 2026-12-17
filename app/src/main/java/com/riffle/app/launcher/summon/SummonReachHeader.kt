@file:Suppress("MatchingDeclarationName") // The spot and the header slot that uses it read as one file.

package com.riffle.app.launcher.summon

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import com.riffle.app.launcher.designsystem.RiffleSpacing

/**
 * Where Home's header sits: [horizontal] and [vertical] are alignment biases (-1 start/top, 1 end/bottom) and
 * [width] the fraction of the screen's width it may use.
 */
internal data class SummonHeaderSpot(
    val horizontal: Float,
    val vertical: Float,
    val width: Float,
) {
    companion object {
        /** Where the header rests while the ring is closed: the top, as before. */
        val REST = SummonHeaderSpot(horizontal = -1f, vertical = -1f, width = 1f)
    }
}

private const val HALF = 0.5f

/**
 * The header moved clear of the ring, where the readout card would sit (the half or the end of the screen the ring is
 * not in), or at rest when [placement] is null (the ring is closed).
 */
internal fun summonHeaderSpot(placement: SummonReadoutPlacement?): SummonHeaderSpot =
    when (placement) {
        null, SummonReadoutPlacement.TOP -> SummonHeaderSpot.REST
        SummonReadoutPlacement.BOTTOM -> SummonHeaderSpot(horizontal = -1f, vertical = 1f, width = 1f)
        SummonReadoutPlacement.LEFT_HALF -> SummonHeaderSpot(horizontal = -1f, vertical = -1f, width = HALF)
        SummonReadoutPlacement.RIGHT_HALF -> SummonHeaderSpot(horizontal = 1f, vertical = -1f, width = HALF)
    }

/** Home's header at [spot], sliding there over [millis] (at once when 0, as reduced motion asks). */
@Composable
internal fun SummonReachHeaderSlot(
    spot: SummonHeaderSpot,
    millis: Int,
    insets: PaddingValues,
    content: @Composable () -> Unit,
) {
    val horizontal by animateFloatAsState(spot.horizontal, headerSpec(millis), label = "summon-header-x")
    val vertical by animateFloatAsState(spot.vertical, headerSpec(millis), label = "summon-header-y")
    val width by animateFloatAsState(spot.width, headerSpec(millis), label = "summon-header-width")
    Box(Modifier.fillMaxSize().padding(insets).padding(RiffleSpacing.l)) {
        Box(Modifier.align(BiasAlignment(horizontal, vertical)).fillMaxWidth(width)) { content() }
    }
}

private fun headerSpec(millis: Int) = if (millis <= 0) snap<Float>() else tween<Float>(millis)
