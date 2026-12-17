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
        open: SummonReachPhase.Open,
        finger: RingPoint,
        config: SummonReachConfig,
        levels: SummonReachLevels,
    ): SummonReachStep {
        val phase = SummonReachCentre.ride(open, finger, config)
        val distance = phase.centre.distanceTo(finger)
        val slots = levels.slots(phase.path, phase.entryPositions)
        val locked = phase.outer && distance >= SummonOuterRing.leaveDistance(config.radius)
        val picked = if (locked) phase.aim else pick(phase, finger, distance, slots, config)
        val mute = phase.mute?.takeIf { it == picked }
        val aim = picked.takeIf { mute == null }
        val target = targetAt(phase.path, slots, aim, levels)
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
                armed = phase.armed || SummonReachCentre.near(phase.centre, finger, config),
            )
        val effects = effectsOf(phase, next)
        val slot = aim?.let { slots[it] }
        return transition(Reached(next, slot, target, distance, effects), config, levels)
    }

    /** The chips of the item with [step] in the level at [path]. */
    fun chipsOf(
        path: List<Int>,
        step: Int,
        item: SummonReachItem,
        levels: SummonReachLevels,
    ): Map<Int, SummonOuterChip> {
        val fans = item.role == SummonReachRole.APP || item.role == SummonReachRole.ACTION
        val children = if (fans) levels.childrenOf(path + step) else emptyList()
        return SummonOuterRing.chipsFor(item, children)
    }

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
        path: List<Int>,
        slots: List<SummonReachSlot>,
        aim: Int?,
        levels: SummonReachLevels,
    ): SummonReachTarget? {
        val slot = aim?.let { slots[it] } as? SummonReachSlot.Item
        return slot?.let {
            SummonReachTarget(checkNotNull(aim), it.step, it.item, chipsOf(path, it.step, it.item, levels))
        }
    }

    private fun chipUnder(
        centre: RingPoint,
        finger: RingPoint,
        target: SummonReachTarget,
    ): Int? {
        val angle = SummonRingGeometry.baseAngles(SummonReachLevels.POSITIONS)[target.position]
        val offset = SummonOuterRing.offsetOf(wrap(centre.degreesTo(finger) - angle))
        return SummonOuterRing.chipAt(target.item, target.chips, offset)
    }

    /** Everything a move worked out, before deciding whether it also pushes through. */
    private class Reached(
        val phase: SummonReachPhase.Open,
        val slot: SummonReachSlot?,
        val target: SummonReachTarget?,
        val distance: Float,
        val effects: List<SummonReachEffect>,
    ) {
        val plain: SummonReachStep get() = SummonReachStep(phase, effects)
    }

    private fun transition(
        reached: Reached,
        config: SummonReachConfig,
        levels: SummonReachLevels,
    ): SummonReachStep {
        val target = reached.target
        val chip = reached.phase.chip?.let { target?.chips?.get(it) }
        val back = SummonReachCentre.backDistance(reached.phase, config)
        return when {
            !reached.phase.armed -> reached.plain
            reached.slot == SummonReachSlot.Back && reached.distance > back -> goBack(reached, config)
            target == null -> reached.plain
            chip == SummonOuterChip.GoIn || chip == SummonOuterChip.All -> enter(reached, listOf(target.step), config)
            chip is SummonOuterChip.Child -> enterChild(reached, target, chip, config, levels)
            target.chips.isEmpty() && target.item.childCount > 0 && reached.distance > config.pushThrough ->
                enter(reached, listOf(target.step), config)
            else -> reached.plain
        }
    }

    private fun enterChild(
        reached: Reached,
        target: SummonReachTarget,
        chip: SummonOuterChip.Child,
        config: SummonReachConfig,
        levels: SummonReachLevels,
    ): SummonReachStep {
        val child = levels.childrenOf(reached.phase.path + target.step).getOrNull(chip.index)
        val far = reached.distance > SummonOuterRing.childDistance(config.outerRadius, config.radius)
        return if (child != null && child.childCount > 0 && far) {
            enter(reached, listOf(target.step, chip.index), config)
        } else {
            reached.plain
        }
    }

    private fun enter(
        reached: Reached,
        steps: List<Int>,
        config: SummonReachConfig,
    ): SummonReachStep {
        val phase = reached.phase
        val position = checkNotNull(phase.aim)
        val path = phase.path + steps
        val centre = SummonReachCentre.within(phase.finger, config)
        val next =
            SummonReachPhase.Open(
                centre = centre,
                path = path,
                entryPositions = phase.entryPositions + steps.map { position },
                layout = SummonReach.layoutAround(centre, config),
                finger = phase.finger,
                leftCentre = true,
                centres = phase.centres + steps.map { phase.centre },
                armed = SummonReachCentre.near(centre, phase.finger, config),
                rideLeft = SummonReachCentre.rideAllowance(config),
                mute = SummonReachCentre.positionUnder(centre, phase.finger, config),
            )
        return recentred(next, reached.effects, SummonReachEffect.Entered(path))
    }

    /** Back to the level above, drawn where it was: the thumb, coming straight back, ends where it started. */
    private fun goBack(
        reached: Reached,
        config: SummonReachConfig,
    ): SummonReachStep {
        val phase = reached.phase
        val path = phase.path.dropLast(1)
        val centre = phase.centres.lastOrNull() ?: phase.finger
        val next =
            SummonReachPhase.Open(
                centre = centre,
                path = path,
                entryPositions = phase.entryPositions.dropLast(1),
                layout = SummonReach.layoutAround(centre, config),
                finger = phase.finger,
                leftCentre = true,
                centres = phase.centres.dropLast(1),
                armed = SummonReachCentre.near(centre, phase.finger, config),
            )
        return recentred(next, reached.effects, SummonReachEffect.WentBack(path))
    }

    private fun recentred(
        next: SummonReachPhase.Open,
        effects: List<SummonReachEffect>,
        moved: SummonReachEffect,
    ): SummonReachStep = SummonReachStep(next, effects + moved + SummonReachEffect.Recentred(next.centre))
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
