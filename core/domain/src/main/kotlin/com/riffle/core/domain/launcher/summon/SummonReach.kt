package com.riffle.core.domain.launcher.summon

/**
 * Pixel sizes and timings for the reach-through gesture. [deadZone]: the centre radius where nothing is aimed.
 * [pushThrough]: how far from the centre the finger goes to push through an item (or Back). [touchSlop]: how far a
 * press may wander before the ring arms and still count as a hold. [outerRadius]: the outer ring's radius.
 */
data class SummonReachConfig(
    val armMillis: Int,
    val bounds: RingBounds,
    val radius: Float,
    val clearance: Float,
    val deadZone: Float,
    val pushThrough: Float,
    val touchSlop: Float,
    val outerRadius: Float,
    val hysteresisDegrees: Float = DEFAULT_HYSTERESIS_DEGREES,
)

sealed interface SummonReachEvent {
    data class Down(
        val point: RingPoint,
        val atMillis: Long,
    ) : SummonReachEvent

    data class Move(
        val point: RingPoint,
        val atMillis: Long,
    ) : SummonReachEvent

    data class Up(
        val atMillis: Long,
    ) : SummonReachEvent

    /** Time passing with the finger still; the UI sends it at [SummonReach.nextDeadline]. */
    data class Tick(
        val atMillis: Long,
    ) : SummonReachEvent

    data object Cancel : SummonReachEvent
}

sealed interface SummonReachPhase {
    data object Idle : SummonReachPhase

    data class Pending(
        val origin: RingPoint,
        val downAtMillis: Long,
    ) : SummonReachPhase

    /**
     * The ring is showing. Aim is measured from [centre] (which moves to the finger on every push through); [layout]
     * is where the eight positions are drawn (clamped into the screen). [path] is the child indices entered from the
     * top and [entryPositions] the ring position each was entered through. [aim] is the ring position pointed at; with
     * [outer] the finger is out on the outer ring, the aim is locked, and [chip] is the offset (-2..2) under it.
     * [centres] holds the centre of each level above this one, so going Back puts the ring back where that level was
     * and the thumb ends where it started. [armed] is false after a Back that left the finger far from that centre:
     * nothing is pushed through until the finger has come back in. [rideLeft] is how much further a level just entered
     * still follows a thumb that carries on the way it came in, so the push's own momentum aims at nothing. [mute] is
     * the position the finger already sat on when a ring had to open away from it (at a screen edge): it is not aimed
     * at until the finger has left it.
     */
    data class Open(
        val centre: RingPoint,
        val path: List<Int>,
        val entryPositions: List<Int>,
        val layout: RingLayout,
        val finger: RingPoint,
        val aim: Int? = null,
        val outer: Boolean = false,
        val chip: Int? = null,
        val leftCentre: Boolean = false,
        val centres: List<RingPoint> = emptyList(),
        val armed: Boolean = true,
        val rideLeft: Float = 0f,
        val mute: Int? = null,
    ) : SummonReachPhase
}

/** What the UI should do (haptics, drawing, launching) as a result of an event. */
sealed interface SummonReachEffect {
    data object Armed : SummonReachEffect

    /** The aim moved to ring [position] of the level at [path]; its card shows at once. */
    data class Aimed(
        val path: List<Int>,
        val position: Int,
    ) : SummonReachEffect

    /** The finger came onto the chip at [offset] of the item at [position]. */
    data class AimedChip(
        val path: List<Int>,
        val position: Int,
        val offset: Int,
    ) : SummonReachEffect

    /** Pushed through into the level at [path]. */
    data class Entered(
        val path: List<Int>,
    ) : SummonReachEffect

    /** Pushed through Back: [path] is the level now showing. */
    data class WentBack(
        val path: List<Int>,
    ) : SummonReachEffect

    /** The ring moved to the finger. */
    data class Recentred(
        val point: RingPoint,
    ) : SummonReachEffect

    /** Run the thing at the full child-index [path]. */
    data class Launch(
        val path: List<Int>,
    ) : SummonReachEffect

    /** Edit the item at [path], which sits at ring [position] of its level. */
    data class EditRequested(
        val path: List<Int>,
        val position: Int,
    ) : SummonReachEffect

    /** Released in the centre without ever aiming: the menu. */
    data object MenuRequested : SummonReachEffect

    data class Tapped(
        val point: RingPoint,
    ) : SummonReachEffect

    data class PassedThrough(
        val from: RingPoint,
        val to: RingPoint,
    ) : SummonReachEffect

    data object Cancelled : SummonReachEffect
}

data class SummonReachStep(
    val phase: SummonReachPhase,
    val effects: List<SummonReachEffect> = emptyList(),
)

/**
 * The reach-through Summon gesture as a pure reducer: press, hold to arm, aim by direction, push through to go deeper
 * (the ring re-centres on the finger), slide out onto an item's outer ring for its actions and Edit, release to commit.
 * Arming is the only thing that waits on time.
 */
object SummonReach {
    fun reduce(
        phase: SummonReachPhase,
        event: SummonReachEvent,
        config: SummonReachConfig,
        tree: SummonReachTree,
    ): SummonReachStep =
        when (event) {
            is SummonReachEvent.Down -> SummonReachStep(SummonReachPhase.Pending(event.point, event.atMillis))
            SummonReachEvent.Cancel -> cancel(phase)
            is SummonReachEvent.Tick -> tick(phase, event.atMillis, config)
            is SummonReachEvent.Move -> move(phase, event, config, tree)
            is SummonReachEvent.Up -> up(phase, tree)
        }

    /** When the UI should send the next [SummonReachEvent.Tick]: only while a press waits to arm. */
    fun nextDeadline(
        phase: SummonReachPhase,
        config: SummonReachConfig,
    ): Long? = (phase as? SummonReachPhase.Pending)?.let { it.downAtMillis + config.armMillis }

    /** The ring drawn around [centre]: eight positions clockwise from the top, kept inside the bounds. */
    internal fun layoutAround(
        centre: RingPoint,
        config: SummonReachConfig,
    ): RingLayout =
        SummonRingGeometry.layout(
            centre,
            SummonRingGeometry.baseAngles(SummonReachLevels.POSITIONS),
            config.bounds,
            config.radius,
            config.clearance,
        )

    private fun cancel(phase: SummonReachPhase): SummonReachStep =
        if (phase == SummonReachPhase.Idle) {
            SummonReachStep(phase)
        } else {
            SummonReachStep(SummonReachPhase.Idle, listOf(SummonReachEffect.Cancelled))
        }

    private fun tick(
        phase: SummonReachPhase,
        now: Long,
        config: SummonReachConfig,
    ): SummonReachStep =
        if (phase is SummonReachPhase.Pending && now - phase.downAtMillis >= config.armMillis) {
            val centre = SummonReachCentre.within(phase.origin, config)
            val open =
                SummonReachPhase.Open(
                    centre = centre,
                    path = emptyList(),
                    entryPositions = emptyList(),
                    layout = layoutAround(centre, config),
                    finger = phase.origin,
                    mute = SummonReachCentre.positionUnder(centre, phase.origin, config),
                )
            SummonReachStep(open, listOf(SummonReachEffect.Armed))
        } else {
            SummonReachStep(phase)
        }

    private fun move(
        phase: SummonReachPhase,
        event: SummonReachEvent.Move,
        config: SummonReachConfig,
        tree: SummonReachTree,
    ): SummonReachStep =
        when (phase) {
            SummonReachPhase.Idle -> SummonReachStep(phase)
            is SummonReachPhase.Pending ->
                if (phase.origin.distanceTo(event.point) > config.touchSlop) {
                    SummonReachStep(
                        SummonReachPhase.Idle,
                        listOf(SummonReachEffect.PassedThrough(phase.origin, event.point)),
                    )
                } else {
                    SummonReachStep(phase)
                }
            is SummonReachPhase.Open -> SummonReachMove.move(phase, event.point, config, SummonReachLevels(tree))
        }

    private fun up(
        phase: SummonReachPhase,
        tree: SummonReachTree,
    ): SummonReachStep =
        when (phase) {
            SummonReachPhase.Idle -> SummonReachStep(phase)
            is SummonReachPhase.Pending ->
                SummonReachStep(SummonReachPhase.Idle, listOf(SummonReachEffect.Tapped(phase.origin)))
            is SummonReachPhase.Open ->
                SummonReachStep(
                    SummonReachPhase.Idle,
                    listOf(SummonReachRelease.effectOf(phase, SummonReachLevels(tree))),
                )
        }
}
