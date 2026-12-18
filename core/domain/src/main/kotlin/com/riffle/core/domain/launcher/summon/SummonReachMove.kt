package com.riffle.core.domain.launcher.summon

import kotlin.math.abs

/** The item under the aim: where it sits, how to reach it in a path, and the chips on its outer ring. */
internal class SummonReachTarget(
    val position: Int,
    val step: Int,
    val item: SummonReachItem,
    val chips: Map<Int, SummonOuterChip>,
)

/** How a move changes the open ring: the aim, the outer ring and its chips, and pushing through to another level. */
internal object SummonReachMove {
    fun move(
        phase: SummonReachPhase.Open,
        event: SummonReachEvent.Move,
        config: SummonReachConfig,
        levels: SummonReachLevels,
    ): SummonReachStep {
        val finger = event.point
        val distance = phase.centre.distanceTo(finger)
        val slots = levels.slots(phase.path, phase.entryPositions)
        val locked = phase.outer && distance >= SummonOuterRing.leaveDistance(config.radius)
        val picked = if (locked) phase.aim else pick(phase, finger, distance, slots, config)
        val mute = phase.mute?.takeIf { it == picked }
        val aim = picked.takeIf { mute == null }
        val target = targetAt(slots, aim)
        val outer =
            locked ||
                (target != null && target.chips.isNotEmpty() && distance > SummonOuterRing.enterDistance(config.radius))
        val chip = if (outer && target != null) chipUnder(phase.centre, finger, target) else null
        val next =
            phase.copy(
                finger = finger,
                aim = aim,
                mute = mute,
                outer = outer,
                chip = chip,
                leftCentre = phase.leftCentre || distance >= config.deadZone,
                armed = phase.armed || SummonReachCentre.inside(phase.centre, finger, config),
                restSince = restSince(phase, distance, event.atMillis, config),
                restSpent = restSpent(phase, distance, config),
            )
        val goesIn = next.armed && target != null && chip != null && target.chips[chip] == SummonOuterChip.GoIn
        val effects = effectsOf(phase, next)
        return if (goesIn) {
            enter(
                next,
                checkNotNull(target),
                effects,
                config,
                levels,
            )
        } else {
            SummonReachStep(next, effects)
        }
    }

    /**
     * Since when the finger has rested in the centre of a level below the top; null anywhere else, and null after a
     * rest has gone back until the finger has left the centre and come back.
     */
    private fun restSince(
        phase: SummonReachPhase.Open,
        distance: Float,
        atMillis: Long,
        config: SummonReachConfig,
    ): Long? {
        val resting = phase.path.isNotEmpty() && distance < config.deadZone && !phase.restSpent
        return if (resting) phase.restSince ?: atMillis else null
    }

    /** A rest that has gone back stays spent while the finger is still in the centre. */
    private fun restSpent(
        phase: SummonReachPhase.Open,
        distance: Float,
        config: SummonReachConfig,
    ): Boolean = phase.restSpent && distance < config.deadZone

    private fun pick(
        phase: SummonReachPhase.Open,
        finger: RingPoint,
        distance: Float,
        slots: List<SummonReachSlot>,
        config: SummonReachConfig,
    ): Int? {
        if (distance < config.deadZone) return null
        val angles = SummonRingGeometry.baseAngles(SummonReachLevels.POSITIONS)
        val direction = phase.centre.degreesTo(finger)
        val away = angles.map { abs(wrap(direction - it)) }
        var best = away.indices.minBy { away[it] }
        val held = phase.aim
        if (held != null && away[held] - away[best] < config.hysteresisDegrees) best = held
        return best.takeIf { slots[it] != SummonReachSlot.Empty }
    }

    private fun targetAt(
        slots: List<SummonReachSlot>,
        aim: Int?,
    ): SummonReachTarget? {
        val slot = aim?.let { slots[it] } as? SummonReachSlot.Item
        return slot?.let { SummonReachTarget(checkNotNull(aim), it.step, it.item, SummonOuterRing.chipsFor(it.item)) }
    }

    private fun chipUnder(
        centre: RingPoint,
        finger: RingPoint,
        target: SummonReachTarget,
    ): Int? {
        val angle = SummonRingGeometry.baseAngles(SummonReachLevels.POSITIONS)[target.position]
        val offset = SummonOuterRing.offsetOf(wrap(centre.degreesTo(finger) - angle))
        return SummonOuterRing.chipAt(target.chips, offset)
    }

    /**
     * The level inside [target], around the same centre. The thumb is out where it pushed: in a fan its first item
     * (an app's Open) sits right there and is aimed at once, so pushing through an app and letting go opens it; in
     * any other level the position under the thumb is not aimed at until the thumb has left it.
     */
    private fun enter(
        phase: SummonReachPhase.Open,
        target: SummonReachTarget,
        effects: List<SummonReachEffect>,
        config: SummonReachConfig,
        levels: SummonReachLevels,
    ): SummonReachStep {
        val path = phase.path + target.step
        val entries = phase.entryPositions + target.position
        val under = SummonReachCentre.positionUnder(phase.centre, phase.finger, config)
        val fan = levels.fans(path) && under == target.position
        val next = level(phase, path, entries, config).copy(aim = under.takeIf { fan }, mute = under.takeUnless { fan })
        val aimed = next.aim?.let { SummonReachEffect.Aimed(path, it) }
        return SummonReachStep(next, effects + SummonReachEffect.Entered(path) + listOfNotNull(aimed))
    }

    /**
     * Back to the level above, around the same centre: what resting in the centre does. One rest goes up one level;
     * going up again takes leaving the centre and resting there again.
     */
    fun back(
        phase: SummonReachPhase.Open,
        config: SummonReachConfig,
    ): SummonReachStep {
        val path = phase.path.dropLast(1)
        val entries = phase.entryPositions.dropLast(1)
        val next = level(phase, path, entries, config).copy(restSpent = true)
        return SummonReachStep(next, listOf(SummonReachEffect.WentBack(path)))
    }

    /** Another level of the same ring; nothing is pushed through until the thumb has come back in. */
    private fun level(
        phase: SummonReachPhase.Open,
        path: List<Int>,
        entries: List<Int>,
        config: SummonReachConfig,
    ): SummonReachPhase.Open =
        SummonReachPhase.Open(
            centre = phase.centre,
            path = path,
            entryPositions = entries,
            layout = phase.layout,
            finger = phase.finger,
            leftCentre = true,
            armed = SummonReachCentre.inside(phase.centre, phase.finger, config),
        )
}

/** What a move newly aims at: the position, and the chip on its outer ring. */
private fun effectsOf(
    before: SummonReachPhase.Open,
    after: SummonReachPhase.Open,
): List<SummonReachEffect> =
    listOfNotNull(
        after.aim?.takeIf { it != before.aim }?.let { SummonReachEffect.Aimed(after.path, it) },
        after.chip?.takeIf { it != before.chip }?.let {
            after.aim?.let { position -> SummonReachEffect.AimedChip(after.path, position, it) }
        },
    )
