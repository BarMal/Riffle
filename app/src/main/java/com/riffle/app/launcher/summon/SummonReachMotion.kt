package com.riffle.app.launcher.summon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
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

/** How far out a level's items start when the ring went into it: they open out from the hub. */
private const val ENTER_FROM = 0.45f

/** How far out a level's items start when the ring came back up to it: they close in from beyond the ring. */
private const val BACK_FROM = 1.4f

/** How far the ring has closed in on the hub when a rest there is complete. */
private const val REST_COLLAPSE = 0.6f

/**
 * Where a level's items start, as a fraction of the ring's radius, when the level at [path] appears: inside the ring
 * after going in (the level opens out of the hub), beyond it after going back (the ring closes in on the level
 * above), and in place when the ring first opens.
 */
@Composable
internal fun rememberReachSpreadStart(path: List<Int>): Float {
    val depth = remember { intArrayOf(path.size) }
    return remember(path) {
        val was = depth[0]
        depth[0] = path.size
        when {
            path.size > was -> ENTER_FROM
            path.size < was -> BACK_FROM
            else -> 1f
        }
    }
}

/**
 * How far out the items sit, as a fraction of the ring's radius: from [start] to their places as the level [appear]s,
 * and closing in on the hub as a rest there fills ([rest], 0..1), so going back is seen coming.
 */
internal fun reachSpread(
    start: Float,
    appear: Float,
    rest: Float,
): Float = (start + (1f - start) * appear) * (1f - REST_COLLAPSE * rest)

/** [point] moved towards or away from [centre] by [spread]. */
internal fun RingPoint.spreadFrom(
    centre: RingPoint,
    spread: Float,
): RingPoint = RingPoint(centre.x + (x - centre.x) * spread, centre.y + (y - centre.y) * spread)

/**
 * 0..1 over [millis] while the thumb rests in the hub (since [restSince]); 0 when it is not resting.
 */
@Composable
internal fun rememberReachRest(
    restSince: Long?,
    millis: Int,
): State<Float> {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(restSince) {
        fill.snapTo(0f)
        if (restSince != null) fill.animateTo(1f, tween(millis, easing = LinearEasing))
    }
    return fill.asState()
}
