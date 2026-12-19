package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.library.LibraryCategories

private const val MIN_SUGGESTED_CATEGORY_APPS = 2

/** Every collection reachable from the category roots, the roots included; safe against cycles. */
fun SummonSettings.categoryIds(): Set<SummonCollectionId> {
    val seen = linkedSetOf<SummonCollectionId>()
    val pending = ArrayDeque(categoryRoots)
    while (pending.isNotEmpty()) {
        val next = pending.removeFirst()
        if (seen.add(next)) {
            collection(next)?.items.orEmpty().filterIsInstance<SummonSlot.Collection>().forEach { pending.add(it.id) }
        }
    }
    return seen
}

/** The categories directly inside [parent] (the roots when null), in their order. */
fun SummonSettings.categoriesIn(parent: SummonCollectionId?): List<SummonCollectionId> =
    if (parent == null) {
        categoryRoots.filter { collection(it) != null }
    } else {
        collection(parent)?.items.orEmpty().filterIsInstance<SummonSlot.Collection>().map { it.id }
    }

/** These settings with [slot] taken out of every category (not out of ring folders that are no category). */
internal fun SummonSettings.withoutInCategories(slot: SummonSlot): SummonSettings {
    val ids = categoryIds()
    return copy(collections = collections.map { if (it.id in ids) it.copy(items = it.items - slot) else it })
}

/**
 * [app] taken out of every category and put at the end of [target]; a null [target] leaves it in none, so it shows in
 * Other. Unchanged when [target] is not a collection.
 */
fun SummonSettings.withAppInCategory(
    app: AppIdentity,
    target: SummonCollectionId?,
): SummonSettings {
    val slot = SummonSlot.App(app)
    return when {
        target != null && collection(target) == null -> this
        target == null -> withoutInCategories(slot)
        else -> withoutInCategories(slot).withCollectionItem(target, slot)
    }
}

/**
 * A new empty category [name] inside [parent], or among the roots when [parent] is null. Unchanged when [id] is taken
 * or [parent] is not a collection.
 */
fun SummonSettings.withCategoryInside(
    parent: SummonCollectionId?,
    id: SummonCollectionId,
    name: String,
): SummonSettings =
    when {
        collection(id) != null -> this
        parent == null -> withNewCollection(id, name).copy(categoryRoots = categoryRoots + id)
        collection(parent) == null -> this
        else -> withNewCollection(id, name).withCollectionItem(parent, SummonSlot.Collection(id))
    }

/**
 * Category [id] moved to the end of [newParent] (the roots when null). Refused, unchanged, when it would end up inside
 * itself or [newParent] is not a collection.
 */
fun SummonSettings.withCategoryMoved(
    id: SummonCollectionId,
    newParent: SummonCollectionId?,
): SummonSettings {
    val slot = SummonSlot.Collection(id)
    val detached = withoutInCategories(slot).copy(categoryRoots = categoryRoots - id)
    val moved =
        if (newParent == null) {
            detached.copy(categoryRoots = detached.categoryRoots + id)
        } else {
            detached.withCollectionItem(newParent, slot)
        }
    return if (collection(id) == null || moved == detached) this else moved
}

/** Category [id] deleted: out of the roots, out of its parent and off the ring; its apps fall to Other. */
fun SummonSettings.withoutCategory(id: SummonCollectionId): SummonSettings =
    withoutCollection(id).copy(categoryRoots = categoryRoots - id)

/** The Play Store categories worth making into categories: two apps or more, A-Z, uncategorised ones left out. */
fun summonCategorySuggestions(installed: List<InstalledApp>): List<SummonGroupSuggestion> =
    LibraryCategories
        .from(installed.filter { it.enabled })
        .filterNot { it.isOther }
        .map { SummonGroupSuggestion(it.key, it.apps.map(InstalledApp::identity)) }
        .filter { it.apps.size >= MIN_SUGGESTED_CATEGORY_APPS }

/**
 * [groups] made into root categories, in order, when there are no root categories yet; otherwise unchanged. A group
 * whose collection already exists (put on the ring earlier) becomes a root as it is.
 */
fun SummonSettings.withCategoriesSuggested(groups: List<SummonGroupSuggestion>): SummonSettings =
    if (categoryRoots.isNotEmpty()) {
        this
    } else {
        val made =
            groups
                .filter { collection(suggestedGroupCollectionId(it.category)) == null }
                .map(::suggestedCollection)
        copy(
            collections = collections + made,
            categoryRoots = groups.map { suggestedGroupCollectionId(it.category) },
        )
    }

private fun suggestedCollection(group: SummonGroupSuggestion) =
    SummonCollection(suggestedGroupCollectionId(group.category), group.category, group.apps.map(SummonSlot::App))
