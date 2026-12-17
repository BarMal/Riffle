package com.riffle.core.domain.launcher.summon

/** What letting go (or pushing through) would do, for the card's second line. */
enum class SummonReachHint {
    /** An app with nothing to slide out to: letting go opens it. */
    RELEASE_TO_OPEN,

    /** An app with quick actions: letting go opens it, sliding out reaches them. */
    OPEN_OR_ACTIONS,

    /** An action: letting go runs it. */
    RELEASE_TO_RUN,

    /** An action with steps of its own: letting go runs it, pushing through opens them. */
    RUN_OR_PUSH,

    /** A category or More: pushing through opens it; letting go closes the ring. */
    PUSH_TO_OPEN,

    /** Back: pushing through goes up a level; letting go closes the ring. */
    PUSH_TO_GO_BACK,

    /** The Edit chip: letting go edits the item. */
    RELEASE_TO_EDIT,

    /** The "All" chip: pushing through opens the app's whole level. */
    PUSH_FOR_ALL,
}

/** What the card shows: nothing, the level you are in, the item aimed, or the chip on an aimed item's outer ring. */
sealed interface SummonReachCard {
    data object Hidden : SummonReachCard

    /** Inside a level with nothing aimed: [owner] names it. */
    data class Level(
        val owner: SummonRingNode,
    ) : SummonReachCard

    /** An item aimed; [path] is its real path of child indices. */
    data class Aimed(
        val node: SummonRingNode,
        val path: List<Int>,
        val hint: SummonReachHint,
    ) : SummonReachCard

    /** On a chip of [owner] (at [path]): [child] is the action it stands for, when it stands for one. */
    data class OnChip(
        val owner: SummonRingNode,
        val path: List<Int>,
        val chip: SummonOuterChip,
        val child: SummonRingNode?,
        val hint: SummonReachHint,
    ) : SummonReachCard

    data class OnMore(
        val owner: SummonRingNode?,
    ) : SummonReachCard

    data object OnBack : SummonReachCard
}

/** The card for an open ring: what it shows follows the aim, with no waiting. */
object SummonReachCards {
    fun of(
        phase: SummonReachPhase.Open,
        plan: SummonReachPlan,
    ): SummonReachCard {
        val aim = phase.aim ?: return level(phase, plan)
        return when (val slot = plan.levels.slots(phase.path, phase.entryPositions)[aim]) {
            SummonReachSlot.Back -> SummonReachCard.OnBack
            SummonReachSlot.Empty -> level(phase, plan)
            is SummonReachSlot.Item -> item(phase, slot, plan)
        }
    }

    private fun level(
        phase: SummonReachPhase.Open,
        plan: SummonReachPlan,
    ): SummonReachCard =
        plan.ownerOf(phase.path)?.let { SummonReachCard.Level(it) } ?: SummonReachCard.Hidden

    private fun item(
        phase: SummonReachPhase.Open,
        slot: SummonReachSlot.Item,
        plan: SummonReachPlan,
    ): SummonReachCard {
        val path = phase.path + slot.step
        val node = plan.nodeAt(path) ?: return SummonReachCard.OnMore(plan.ownerOf(phase.path))
        val chip = phase.chip?.let { SummonReachMove.chipsOf(phase.path, slot.step, slot.item, plan.levels)[it] }
        val real = path.filter { it != SummonReachLevels.MORE_STEP }
        return if (chip == null) {
            SummonReachCard.Aimed(node, real, hintFor(node))
        } else {
            onChip(node, real, chip)
        }
    }

    private fun onChip(
        owner: SummonRingNode,
        path: List<Int>,
        chip: SummonOuterChip,
    ): SummonReachCard {
        val child = (chip as? SummonOuterChip.Child)?.let { owner.children.getOrNull(it.index) }
        val hint =
            when {
                chip == SummonOuterChip.Edit -> SummonReachHint.RELEASE_TO_EDIT
                chip == SummonOuterChip.All -> SummonReachHint.PUSH_FOR_ALL
                chip == SummonOuterChip.GoIn -> SummonReachHint.PUSH_TO_OPEN
                child != null -> hintFor(child)
                else -> SummonReachHint.RELEASE_TO_RUN
            }
        return SummonReachCard.OnChip(owner, path, chip, child, hint)
    }

    private fun hintFor(node: SummonRingNode): SummonReachHint =
        when (node) {
            is SummonRingNode.App ->
                if (node.children.isEmpty()) SummonReachHint.RELEASE_TO_OPEN else SummonReachHint.OPEN_OR_ACTIONS
            is SummonRingNode.Action ->
                if (node.children.isEmpty()) SummonReachHint.RELEASE_TO_RUN else SummonReachHint.RUN_OR_PUSH
            is SummonRingNode.Category -> SummonReachHint.PUSH_TO_OPEN
        }
}
