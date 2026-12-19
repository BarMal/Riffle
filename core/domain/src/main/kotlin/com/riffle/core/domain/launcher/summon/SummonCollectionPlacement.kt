package com.riffle.core.domain.launcher.summon

/**
 * Whether collection [id] shows under All apps: it is one of the roots there, or sits inside one. A collection is one
 * thing wherever it shows; this is the only difference between one that All apps lists and one that it does not.
 */
fun SummonSettings.isInAllApps(id: SummonCollectionId): Boolean = id in categoryIds()

/**
 * Collection [id] shown under All apps, or taken out of it; the collection itself, its name, icon and contents, is
 * kept either way, as is its place on the ring. An app has one place under All apps: showing a collection there takes
 * its apps out of the collections already there. Unchanged when [id] is no collection or nothing would change.
 */
fun SummonSettings.withCollectionInAllApps(
    id: SummonCollectionId,
    shown: Boolean,
): SummonSettings {
    val collection = collection(id)
    val slot = SummonSlot.Collection(id)
    return when {
        collection == null || shown == isInAllApps(id) -> this
        shown ->
            collection.items
                .filterIsInstance<SummonSlot.App>()
                .fold(this) { settings, app -> settings.withoutInCategories(app) }
                .let { it.copy(categoryRoots = it.categoryRoots + id) }
        else -> withoutInCategories(slot).let { it.copy(categoryRoots = it.categoryRoots - id) }
    }
}
