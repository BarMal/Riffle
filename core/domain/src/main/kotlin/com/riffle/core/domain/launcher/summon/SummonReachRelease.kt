package com.riffle.core.domain.launcher.summon

/**
 * What letting go does. On a chip: Edit asks to edit the item, a child runs that child. On an app or action it runs it
 * (even from out on its outer ring: overshoot is harmless). Paths in effects are real child indices: a More step is
 * dropped, since the items it holds keep their own indices. On a category, More or Back it cancels. With nothing aimed,
 * letting go at the top without ever leaving the centre asks for the menu; anywhere else it cancels.
 */
internal object SummonReachRelease {
    fun effectOf(
        phase: SummonReachPhase.Open,
        levels: SummonReachLevels,
    ): SummonReachEffect {
        val aim = phase.aim
        val slot = aim?.let { levels.slots(phase.path, phase.entryPositions)[it] }
        return when {
            aim == null -> if (!phase.leftCentre && phase.path.isEmpty()) SummonReachEffect.MenuRequested else cancelled
            slot !is SummonReachSlot.Item -> cancelled
            else -> onItem(phase, aim, slot, levels)
        }
    }

    private fun onItem(
        phase: SummonReachPhase.Open,
        aim: Int,
        slot: SummonReachSlot.Item,
        levels: SummonReachLevels,
    ): SummonReachEffect {
        val itemPath = (phase.path + slot.step).filter { it != SummonReachLevels.MORE_STEP }
        val chip = phase.chip?.let { SummonReachMove.chipsOf(phase.path, slot.step, slot.item, levels)[it] }
        val runs = slot.item.role == SummonReachRole.APP || slot.item.role == SummonReachRole.ACTION
        return when {
            chip == SummonOuterChip.Edit -> SummonReachEffect.EditRequested(itemPath, aim)
            chip is SummonOuterChip.Child -> SummonReachEffect.Launch(itemPath + chip.index)
            runs -> SummonReachEffect.Launch(itemPath)
            else -> cancelled
        }
    }

    private val cancelled = SummonReachEffect.Cancelled
}
