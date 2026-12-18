package com.riffle.app.launcher.summon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import com.riffle.core.domain.launcher.summon.RingPoint

private const val MOTION_DIVISOR = 3

/**
 * How briefly the ring moves when it re-centres and when a level changes: a third of the slide duration, and none
 * (0) under reduced motion.
 */
internal fun summonReachMotionMillis(
    reducedMotion: Boolean,
    slideMillis: Int,
): Int = if (reducedMotion) 0 else slideMillis / MOTION_DIVISOR

/**
 * The ring's timings. [motionMillis]: how long it takes to fade a new level in (0 for no motion). [backMillis]: how
 * long a rest in the hub takes to go back up, for the hub's fill.
 */
internal class SummonReachTiming(
    val motionMillis: Int = 0,
    val backMillis: Int = 0,
)

private fun <T> motionSpec(millis: Int): AnimationSpec<T> = if (millis <= 0) snap<T>() else tween<T>(millis)

/** [target] followed over [millis] (immediately when 0): the ring's centre and slots slide when the ring re-centres. */
@Composable
internal fun rememberReachPoint(
    target: RingPoint,
    millis: Int,
): RingPoint {
    val point by animateOffsetAsState(Offset(target.x, target.y), motionSpec(millis), label = "summon-reach-point")
    return RingPoint(point.x, point.y)
}

/** 0..1 that rises over [millis] each time the level at [path] changes, so its slots fade in; 1 when [millis] is 0. */
@Composable
internal fun rememberReachAppear(
    path: List<Int>,
    millis: Int,
): State<Float> {
    val appear = remember(path, millis) { Animatable(if (millis <= 0) 1f else 0f) }
    LaunchedEffect(path, millis) { if (millis > 0) appear.animateTo(1f, tween(millis)) }
    return appear.asState()
}
