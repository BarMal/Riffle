package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.home.AppShortcutItem
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.library.LibraryCategories

private const val MIN_SUGGESTED_APPS = 2

/** A collection Summon could make from one Play Store category: its [category] name and its apps, A-Z. */
data class SummonGroupSuggestion(
    val category: String,
    val apps: List<AppIdentity>,
)

/** The id a category's collection takes, so a category already added is not suggested again. */
fun suggestedGroupCollectionId(category: String): SummonCollectionId = SummonCollectionId("category-$category")

/**
 * Collections worth suggesting: each Play Store category with at least two apps, in the Library's category order.
 * Apps with no category are left out, as are apps already on the ring or among Favourites (the Dock), and categories
 * already added.
 */
fun summonSuggestedGroups(
    settings: SummonSettings,
    layout: HomeLayout,
    installed: List<InstalledApp>,
): List<SummonGroupSuggestion> {
    val onRing = settings.slots.filterIsInstance<SummonSlot.App>().map { it.identity }.toSet()
    val favourites = layout.dock.items.filterIsInstance<AppShortcutItem>().map { it.appIdentity }.toSet()
    val candidates = installed.filter { it.enabled && it.identity !in onRing && it.identity !in favourites }
    return LibraryCategories
        .from(candidates)
        .filterNot { it.isOther || settings.collection(suggestedGroupCollectionId(it.key)) != null }
        .map { SummonGroupSuggestion(it.key, it.apps.map(InstalledApp::identity)) }
        .filter { it.apps.size >= MIN_SUGGESTED_APPS }
}

/** [suggestion] made into a collection named after its category, and put on the ring. */
fun SummonSettings.withSuggestedGroup(suggestion: SummonGroupSuggestion): SummonSettings {
    val id = suggestedGroupCollectionId(suggestion.category)
    if (collection(id) != null) return this
    val collection = SummonCollection(id, suggestion.category, suggestion.apps.map(SummonSlot::App))
    return copy(collections = collections + collection).added(SummonSlot.Collection(id))
}

/**
 * These settings as the ring reads them: with Categories chosen and no categories made yet, All apps shows the
 * suggested ones (nothing is stored), so choosing Categories changes the ring at once.
 */
fun SummonSettings.withCategoriesForRing(installed: List<InstalledApp>): SummonSettings =
    if (allAppsLayout == SummonAllAppsLayout.CATEGORIES && categoryRoots.isEmpty()) {
        withCategoriesSuggested(summonCategorySuggestions(installed))
    } else {
        this
    }
