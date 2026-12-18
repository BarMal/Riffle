package com.riffle.core.domain.launcher.summon

import kotlin.math.abs

/**
 * Where the ring sits. It opens under the thumb and stays there for the whole gesture: every level is drawn around the
 * same centre, whole, and aim is measured from that centre. At a screen edge it opens just inside the edge.
 */
internal object SummonReachCentre {
    /** [point], moved in from the edges of the bounds far enough for the whole ring to show. */
    fun within(
        point: RingPoint,
        config: SummonReachConfig,
    ): RingPoint {
        val bounds = config.bounds
        return RingPoint(
            along(point.x, bounds.left + config.radius, bounds.right - config.radius),
            along(point.y, bounds.top + config.radius, bounds.bottom - config.radius),
        )
    }

    private fun along(
        value: Float,
        low: Float,
        high: Float,
    ): Float = if (low > high) (low + high) / 2f else value.coerceIn(low, high)

    /** The position [finger] already sits on when a ring opens around [centre]; null when it is in the middle. */
    fun positionUnder(
        centre: RingPoint,
        finger: RingPoint,
        config: SummonReachConfig,
    ): Int? {
        if (centre.distanceTo(finger) < config.deadZone) return null
        val direction = centre.degreesTo(finger)
        val angles = SummonRingGeometry.baseAngles(SummonReachLevels.POSITIONS)
        return angles.indices.minBy { abs(wrap(direction - angles[it])) }
    }

    /** Whether [finger] is far enough inside the push-through distance of [centre] for a push to count. */
    fun near(
        centre: RingPoint,
        finger: RingPoint,
        config: SummonReachConfig,
    ): Boolean = centre.distanceTo(finger) < config.pushThrough * REARM_FRACTION
}

/** How far inside the push-through distance the finger must come before a push counts again. */
private const val REARM_FRACTION = 0.75f
