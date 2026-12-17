package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity

private const val OTHER_LABEL = "Other"

/**
 * Apps by the user's categories: [roots] are the top level, in their order; a category holds apps and other
 * categories. Apps in no reachable category go in a final "Other". Every level is ordered by [order], then paged.
 */
fun categoryTree(
    apps: List<SummonAppEntry>,
    collections: List<SummonCollection>,
    roots: List<SummonCollectionId>,
    order: SummonCategoryOrder,
    rank: (AppIdentity) -> Int,
): List<SummonAppNode> {
    val builder = CategoryBuilder(apps.associateBy { it.identity }, collections.associateBy { it.id }, order, rank)
    val top = roots.mapNotNull { builder.category(it, emptySet()) }
    val placed = top.flatMap { it.leaves() }.map { it.identity }.toSet()
    val other = apps.filter { it.identity !in placed }.map { SummonAppNode.App(it.identity, it.label) }
    val others = SummonAppNode.Group(OTHER_LABEL, builder.level(other))
    val otherGroup = if (other.isEmpty()) emptyList() else listOf(others)
    return pagedLevel(builder.sorted(top) + otherGroup)
}

private class CategoryBuilder(
    private val installed: Map<AppIdentity, SummonAppEntry>,
    private val collections: Map<SummonCollectionId, SummonCollection>,
    private val order: SummonCategoryOrder,
    private val rank: (AppIdentity) -> Int,
) {
    fun category(
        id: SummonCollectionId,
        path: Set<SummonCollectionId>,
    ): SummonAppNode.Group? {
        val collection = collections[id]
        return if (collection == null || id in path) {
            null
        } else {
            val children = collection.items.mapNotNull { child(it, path + id) }
            SummonAppNode.Group(collection.name, level(children), id)
        }
    }

    private fun child(
        slot: SummonSlot,
        path: Set<SummonCollectionId>,
    ): SummonAppNode? =
        when (slot) {
            is SummonSlot.App -> installed[slot.identity]?.let { SummonAppNode.App(it.identity, it.label) }
            is SummonSlot.Collection -> category(slot.id, path)
            else -> null
        }

    /** [nodes] sorted by the order, then paged. */
    fun level(nodes: List<SummonAppNode>): List<SummonAppNode> = pagedLevel(sorted(nodes))

    fun sorted(nodes: List<SummonAppNode>): List<SummonAppNode> = sortedNodes(nodes, order, rank)
}

/** [nodes] in the order a category level shows them: by title, or by how much their apps were launched. */
fun sortedNodes(
    nodes: List<SummonAppNode>,
    order: SummonCategoryOrder,
    rank: (AppIdentity) -> Int,
): List<SummonAppNode> =
    when (order) {
        SummonCategoryOrder.TITLE -> nodes.sortedBy { foldedLabel(it.label) }
        SummonCategoryOrder.MOST_USED ->
            nodes.sortedWith(
                compareByDescending<SummonAppNode> { node -> node.leaves().sumOf { rank(it.identity) } }
                    .thenBy { foldedLabel(it.label) },
            )
    }
