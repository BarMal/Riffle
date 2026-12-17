package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity

/**
 * One thing on the ring as the launcher describes it: an app (its [children] are its quick actions), an action that
 * runs (its [children] are the steps of its own, such as a conversation's), or a category that opens a level of other
 * nodes. Nothing here knows how a node is drawn or run; the app maps a node's path to that.
 */
sealed interface SummonRingNode {
    val label: String
    val children: List<SummonRingNode>

    data class App(
        val identity: AppIdentity,
        override val label: String,
        override val children: List<SummonRingNode> = emptyList(),
    ) : SummonRingNode

    data class Action(
        override val label: String,
        override val children: List<SummonRingNode> = emptyList(),
    ) : SummonRingNode

    /** [collection] is the Summon collection it came from, when it came from one (and so can be edited). */
    data class Category(
        override val label: String,
        override val children: List<SummonRingNode>,
        val collection: SummonCollectionId? = null,
    ) : SummonRingNode
}

/**
 * The reducer's view of a ring described by [top] (eight positions, null where empty): the [tree] it walks, and the
 * node at any path of child indices it reports. A More step in a path is skipped: the items More holds keep their own
 * indices in their level.
 */
class SummonReachPlan(
    val top: List<SummonRingNode?>,
) {
    init {
        require(top.size == SummonReachLevels.POSITIONS) { "The top level has exactly eight positions" }
    }

    val tree: SummonReachTree =
        SummonReachTree(top.map { it?.let(::itemOf) }) { path -> nodeAt(path)?.children.orEmpty().map(::itemOf) }

    val levels: SummonReachLevels = SummonReachLevels(tree)

    /** The node at [path]; null for the empty path, a path that leads nowhere, or one ending at a More item. */
    fun nodeAt(path: List<Int>): SummonRingNode? =
        if (path.lastOrNull() == SummonReachLevels.MORE_STEP) null else ownerOf(path)

    /** The node whose own level [path] shows (a trailing More step shows its owner's level too); null at the top. */
    fun ownerOf(path: List<Int>): SummonRingNode? {
        val real = path.filter { it != SummonReachLevels.MORE_STEP }
        var level: List<SummonRingNode?> = top
        var node: SummonRingNode? = null
        for (step in real) {
            node = level.getOrNull(step) ?: return null
            level = node.children
        }
        return node
    }

    fun roleOf(node: SummonRingNode): SummonReachRole =
        when (node) {
            is SummonRingNode.App -> SummonReachRole.APP
            is SummonRingNode.Action -> SummonReachRole.ACTION
            is SummonRingNode.Category -> SummonReachRole.CATEGORY
        }

    /** Whether the level inside [node] is ordered (a category's), rather than an app's fan of actions. */
    fun ordered(node: SummonRingNode): Boolean = node is SummonRingNode.Category

    /** The outer ring's chips for the item in [slot] of the level at [path], by offset from straight on. */
    fun chipsOf(
        path: List<Int>,
        slot: SummonReachSlot.Item,
    ): Map<Int, SummonOuterChip> = SummonReachMove.chipsOf(path, slot.step, slot.item, levels)

    private fun itemOf(node: SummonRingNode): SummonReachItem =
        SummonReachItem(roleOf(node), node.children.size, ordered(node))
}

/**
 * The All apps tree as ring nodes: a group becomes a category (keeping its collection), an app becomes an app whose
 * children are whatever [actionsOf] gives for it (its quick actions).
 */
fun List<SummonAppNode>.toRingNodes(actionsOf: (AppIdentity) -> List<SummonRingNode>): List<SummonRingNode> =
    map { node ->
        when (node) {
            is SummonAppNode.App -> SummonRingNode.App(node.identity, node.label, actionsOf(node.identity))
            is SummonAppNode.Group ->
                SummonRingNode.Category(node.label, node.children.toRingNodes(actionsOf), node.collection)
        }
    }
