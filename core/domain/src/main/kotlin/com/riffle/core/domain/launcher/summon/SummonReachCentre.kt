package com.riffle.core.domain.launcher.summon

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where a level's ring sits. The ring is always whole and always drawn around the point the aim is measured from, so
 * what the thumb is over is what is aimed at: at a screen edge the ring opens just inside it instead of bunching up.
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

    /**
     * A level just entered follows a thumb still moving the way it came in, for up to [SummonReachPhase.Open.rideLeft]:
     * the ring stays under the thumb until the push has spent itself, instead of the push's momentum aiming at the
     * item ahead. It stops following once the thumb turns back or moves off to a side.
     */
    fun ride(
        phase: SummonReachPhase.Open,
        finger: RingPoint,
        config: SummonReachConfig,
    ): SummonReachPhase.Open {
        val entry = phase.entryPositions.lastOrNull()
        if (phase.rideLeft <= 0f || entry == null) return phase
        val angle = Math.toRadians(SummonRingGeometry.baseAngles(SummonReachLevels.POSITIONS)[entry].toDouble())
        val ux = cos(angle).toFloat()
        val uy = sin(angle).toFloat()
        val along = (finger.x - phase.centre.x) * ux + (finger.y - phase.centre.y) * uy
        val shift = along.coerceIn(0f, phase.rideLeft)
        val centre = within(RingPoint(phase.centre.x + ux * shift, phase.centre.y + uy * shift), config)
        val turned = along <= 0f || centre.distanceTo(finger) >= config.deadZone
        return phase.copy(
            centre = centre,
            layout = if (centre != phase.centre) SummonReach.layoutAround(centre, config) else phase.layout,
            rideLeft = if (turned) 0f else phase.rideLeft - shift,
        )
    }

    /** How far a level just entered may follow the thumb. */
    fun rideAllowance(config: SummonReachConfig): Float = config.deadZone * RIDE_FACTOR

    /**
     * How far through Back the thumb goes to go back: as far as it came in, so retracing the stroke ends where it
     * began; never less than an ordinary push.
     */
    fun backDistance(
        phase: SummonReachPhase.Open,
        config: SummonReachConfig,
    ): Float = maxOf(config.pushThrough, phase.centres.lastOrNull()?.distanceTo(phase.centre) ?: 0f)
}

/** How far inside the push-through distance the finger must come before a push counts again. */
private const val REARM_FRACTION = 0.75f

/** How far a level just entered follows the thumb's carry-on, in dead zones. */
private const val RIDE_FACTOR = 2f
