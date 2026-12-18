package com.riffle.core.domain.launcher.summon

/** What a position on the ring is for. [MORE] is the synthetic item that holds a level's overflow. */
enum class SummonReachRole {
    APP,
    ACTION,
    CATEGORY,
    MORE,
}

/**
 * One thing on the ring. [childCount] is how many children its own level has (0 for a leaf). [ordered] says that
 * level is ordered (letters, categories, the apps in a category) rather than an app's fan of actions.
 */
data class SummonReachItem(
    val role: SummonReachRole,
    val childCount: Int,
    val ordered: Boolean = false,
)

/**
 * What the ring shows. [top] is the top level: exactly eight entries, null where a position is empty. [children] gives
 * the level inside the item at a path of child indices (each an index into its level's item list, not a ring
 * position); it is only asked for paths that lead to an item with children.
 */
class SummonReachTree(
    val top: List<SummonReachItem?>,
    val children: (List<Int>) -> List<SummonReachItem>,
) {
    init {
        require(top.size == SummonReachLevels.POSITIONS) { "The top level has exactly eight positions" }
    }
}

/** What sits at one ring position of the level showing. */
sealed interface SummonReachSlot {
    data object Empty : SummonReachSlot

    /** [step] is the item's child index in its level, or [SummonReachLevels.MORE_STEP] for the synthetic More item. */
    data class Item(
        val step: Int,
        val item: SummonReachItem,
    ) : SummonReachSlot
}

/**
 * Where the items of each level sit on the eight ring positions (position 0 is the top, then clockwise). The top level
 * maps item i to position i. Below it the items are placed from the position pushed through to get there ([entries],
 * one per level entered): a fan (an app's Open and actions) starts on that position and spreads either side; an
 * ordered level runs clockwise from just past the opposite position, which stays empty. At most seven items show: more
 * than seven and the first six show with a More item holding the rest.
 */
class SummonReachLevels(
    private val tree: SummonReachTree,
) {
    /** The eight positions of the level at [path], given the position each level was entered through. */
    fun slots(
        path: List<Int>,
        entries: List<Int>,
    ): List<SummonReachSlot> {
        val level = level(path)
        val entry = entries.lastOrNull()
        return when {
            level == null -> EMPTY_RING
            path.isEmpty() -> level.items.mapIndexed { index, item -> topSlot(index, item) }
            entry == null -> EMPTY_RING
            else -> below(level, entry)
        }
    }

    private fun topSlot(
        index: Int,
        item: SummonReachItem?,
    ): SummonReachSlot = item?.let { SummonReachSlot.Item(index, it) } ?: SummonReachSlot.Empty

    private fun below(
        level: Level,
        entry: Int,
    ): List<SummonReachSlot> {
        val out = EMPTY_RING.toMutableList()
        shown(level).forEachIndexed { j, slot -> out[positionOf(entry, j, level.ordered)] = slot }
        return out
    }

    /** The item at [path] (a More step gives the synthetic More item), or null when the path leads nowhere. */
    fun itemAt(path: List<Int>): SummonReachItem? {
        val parent = if (path.isEmpty()) null else level(path.dropLast(1))
        val step = path.lastOrNull()
        return when {
            parent == null || step == null -> null
            step == MORE_STEP -> moreOf(parent)
            else -> parent.items.getOrNull(step - parent.skip)
        }
    }

    /** Whether the level at [path] is a fan: its first item sits on the position it was entered through. */
    fun fans(path: List<Int>): Boolean = path.isNotEmpty() && level(path)?.ordered == false

    /** The items of the level inside the item at [path], in order (the whole level, before More splits it). */
    fun childrenOf(path: List<Int>): List<SummonReachItem> = level(path)?.items?.filterNotNull().orEmpty()

    private class Level(
        val items: List<SummonReachItem?>,
        val skip: Int,
        val ordered: Boolean,
    )

    private fun level(path: List<Int>): Level? {
        var current = Level(tree.top, 0, false)
        val real = mutableListOf<Int>()
        for (step in path) {
            current =
                if (step == MORE_STEP) {
                    Level(current.items.drop(FIRST_SHOWN), current.skip + FIRST_SHOWN, current.ordered)
                } else {
                    val item = current.items.getOrNull(step - current.skip) ?: return null
                    real += step
                    Level(tree.children(real.toList()), 0, item.ordered)
                }
        }
        return current
    }

    private fun shown(level: Level): List<SummonReachSlot.Item> {
        val items = level.items.mapIndexedNotNull { i, item -> item?.let { SummonReachSlot.Item(level.skip + i, it) } }
        if (items.size <= MAX_SHOWN) return items
        return items.take(FIRST_SHOWN) + SummonReachSlot.Item(MORE_STEP, moreOf(level))
    }

    private fun moreOf(level: Level): SummonReachItem =
        SummonReachItem(SummonReachRole.MORE, level.items.size - FIRST_SHOWN, level.ordered)

    private fun positionOf(
        entry: Int,
        j: Int,
        ordered: Boolean,
    ): Int {
        val offset = if (ordered) ORDERED_START + j else FAN_OFFSETS[j]
        return (entry + offset + POSITIONS) % POSITIONS
    }

    companion object {
        const val POSITIONS: Int = 8

        /** The path step that means "the rest of this level's items" (the More item). */
        const val MORE_STEP: Int = -1

        private const val MAX_SHOWN = 7
        private const val FIRST_SHOWN = 6
        private const val ORDERED_START = 5
        private val FAN_OFFSETS = listOf(0, 1, -1, 2, -2, 3, -3)
        private val EMPTY_RING: List<SummonReachSlot> = List(POSITIONS) { SummonReachSlot.Empty }
    }
}
