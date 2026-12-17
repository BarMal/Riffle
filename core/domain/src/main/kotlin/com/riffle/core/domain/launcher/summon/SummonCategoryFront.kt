package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity

/** What a category shows up front (the first six of a full level) and what falls behind More. */
data class SummonCategoryFront(
    val front: List<SummonSlot>,
    val behind: List<SummonSlot>,
)

/**
 * The items of category [id] as the ring orders them by [SummonSettings.categoryOrder] and [SummonSettings.usageRank]:
 * up to seven are all up front; with more, the first six are and the rest are behind More. Apps not in [apps] are left
 * out, as the ring leaves them out.
 */
fun SummonSettings.categoryFront(
    id: SummonCollectionId,
    apps: List<SummonAppEntry>,
): SummonCategoryFront {
    val tree = categoryTree(apps, collections, listOf(id), categoryOrder, usageRank::rankOf)
    val group = tree.firstOrNull { it is SummonAppNode.Group && it.collection == id } as? SummonAppNode.Group
    val children = group?.children.orEmpty()
    val (more, shown) = children.partition { it is SummonAppNode.Group && it.collection == null }
    return SummonCategoryFront(shown.flatMap { it.slots() }, more.flatMap { it.slots() })
}

private fun SummonAppNode.slots(): List<SummonSlot> =
    when (this) {
        is SummonAppNode.App -> listOf(SummonSlot.App(identity))
        is SummonAppNode.Group ->
            collection?.let { listOf(SummonSlot.Collection(it)) } ?: children.flatMap { it.slots() }
    }

/** The categories to open to see category [id]: its root first, then each category inside, ending in [id]. */
fun SummonSettings.categoryPathTo(id: SummonCollectionId): List<SummonCollectionId> =
    categoryRoots.firstNotNullOfOrNull { pathFrom(it, id, emptySet()) }.orEmpty()

private fun SummonSettings.pathFrom(
    from: SummonCollectionId,
    to: SummonCollectionId,
    seen: Set<SummonCollectionId>,
): List<SummonCollectionId>? =
    when {
        from == to -> listOf(from)
        from in seen -> null
        else ->
            categoriesIn(from)
                .firstNotNullOfOrNull { pathFrom(it, to, seen + from) }
                ?.let { listOf(from) + it }
    }

/** How many of [apps] sit in category [id], however deep. */
fun SummonSettings.categoryAppCount(
    id: SummonCollectionId,
    apps: Set<AppIdentity>,
): Int = categoryLeaves(id, emptySet()).count { it in apps }

private fun SummonSettings.categoryLeaves(
    id: SummonCollectionId,
    seen: Set<SummonCollectionId>,
): Set<AppIdentity> =
    if (id in seen) {
        emptySet()
    } else {
        collection(id)?.items.orEmpty().flatMap { slot ->
            when (slot) {
                is SummonSlot.App -> listOf(slot.identity)
                is SummonSlot.Collection -> categoryLeaves(slot.id, seen + id)
                else -> emptyList()
            }
        }.toSet()
    }

/** The apps in no category (so under Other), A-Z. */
fun SummonSettings.appsInOther(apps: List<SummonAppEntry>): List<SummonAppEntry> {
    val placed = categoryIds().flatMap { categoryLeaves(it, emptySet()) }.toSet()
    return apps.filter { it.identity !in placed }.sortedBy { foldedLabel(it.label) }
}
