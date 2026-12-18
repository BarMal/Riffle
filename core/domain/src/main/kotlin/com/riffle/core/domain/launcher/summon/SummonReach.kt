package com.riffle.core.domain.launcher.summon

/**
 * Pixel sizes and timings for the reach-through gesture. [deadZone]: the centre radius where nothing is aimed.
 * [pushThrough]: the Feel setting's push distance, which the ring no longer reads: a push counts again once the
 * finger is back inside [radius]. [touchSlop]: how
 * far a press may wander before the ring arms and still count as a hold. [outerRadius]: the outer ring's radius.
 * [backMillis]: how long the finger rests in the centre of a level before the ring goes back up one, counted once it
 * has stayed there for [settleMillis], so that crossing the centre on the way elsewhere starts nothing.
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
    val backMillis: Int = DEFAULT_BACK_MILLIS,
    val settleMillis: Int = DEFAULT_SETTLE_MILLIS,
) {
    /** How long a rest in the centre lasts in all before the ring goes back. */
    val restMillis: Int get() = settleMillis + backMillis
}

const val DEFAULT_BACK_MILLIS: Int = 450
const val DEFAULT_SETTLE_MILLIS: Int = 200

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
     * Every level is drawn around the same [centre]. [armed] is false after going in or back, while the finger is still
     * out where it pushed: nothing is pushed through until it has come back in. [mute] is the position the finger
     * already sat on when a level opened: it is not aimed at until the finger has left it. [restSince] is when the
     * finger came to rest in the centre of a level below the top; resting there long enough goes back up one, after
     * which [restSpent] holds until the finger has left the centre.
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
        val armed: Boolean = true,
        val mute: Int? = null,
        val restSince: Long? = null,
        val restSpent: Boolean = false,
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
 * (every level opens around the same centre), slide out onto an item's outer ring to go in or to Edit, rest in the
 * centre to go back up, release to commit. Arming and resting in the centre are the only things that wait on time.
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

    /** When the UI should send the next [SummonReachEvent.Tick]: while a press waits to arm, or rests in the centre. */
    fun nextDeadline(
        phase: SummonReachPhase,
        config: SummonReachConfig,
    ): Long? =
        when (phase) {
            SummonReachPhase.Idle -> null
            is SummonReachPhase.Pending -> phase.downAtMillis + config.armMillis
            is SummonReachPhase.Open -> phase.restSince?.let { it + config.restMillis }
        }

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
        when (phase) {
            SummonReachPhase.Idle -> SummonReachStep(phase)
            is SummonReachPhase.Pending ->
                if (now - phase.downAtMillis >= config.armMillis) arm(phase, config) else SummonReachStep(phase)
            is SummonReachPhase.Open -> {
                val rested = phase.restSince?.let { now - it >= config.restMillis } ?: false
                if (rested) SummonReachMove.back(phase, config) else SummonReachStep(phase)
            }
        }

    private fun arm(
        phase: SummonReachPhase.Pending,
        config: SummonReachConfig,
    ): SummonReachStep {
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
        return SummonReachStep(open, listOf(SummonReachEffect.Armed))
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
            is SummonReachPhase.Open -> SummonReachMove.move(phase, event, config, SummonReachLevels(tree))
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
