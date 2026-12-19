package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.InstalledApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SummonCategoryEditsTest {
    private fun id(name: String) = SummonCollectionId(name)

    private fun app(name: String) = SummonSlot.App(testIdentity(name))

    private fun nest(name: String) = SummonSlot.Collection(id(name))

    private fun collection(
        name: String,
        vararg items: SummonSlot,
    ) = SummonCollection(id(name), name, items.toList())

    private fun settings(
        roots: List<String>,
        vararg collections: SummonCollection,
        order: SummonCategoryOrder = SummonCategoryOrder.TITLE,
        rank: Map<String, Int> = emptyMap(),
    ) = SummonSettings(
        collections = collections.toList(),
        categoryRoots = roots.map(::id),
        categoryOrder = order,
        usageRank = SummonUsageRank(1L, rank.mapKeys { testIdentity(it.key) }),
    )

    private fun items(
        s: SummonSettings,
        name: String,
    ) = s.collection(id(name))?.items

    @Test
    fun aCollectionIsShownUnderAllAppsOrTakenOutAndIsKeptEitherWay() {
        val games = collection("Games", app("x"), app("z"))
        val s = settings(listOf("A"), collection("A", app("x"), app("y"), nest("B")), collection("B"), games)
        assertEquals(false, s.isInAllApps(id("Games")))
        assertEquals(true, s.isInAllApps(id("B")))
        val shown = s.withCollectionInAllApps(id("Games"), true)
        assertEquals(listOf(id("A"), id("Games")), shown.categoryRoots)
        // An app has one place under All apps: x leaves A for the collection now shown; the collection is untouched.
        assertEquals(listOf(app("y"), nest("B")), items(shown, "A"))
        assertEquals(games.items, items(shown, "Games"))
        assertEquals(shown, shown.withCollectionInAllApps(id("Games"), true))
        // Taken out again, root or nested, it is still a collection with what it held.
        val hidden = shown.withCollectionInAllApps(id("Games"), false)
        assertEquals(listOf(id("A")), hidden.categoryRoots)
        assertEquals(games.items, items(hidden, "Games"))
        val unnested = s.withCollectionInAllApps(id("B"), false)
        assertEquals(listOf(app("x"), app("y")), items(unnested, "A"))
        assertEquals(false, unnested.isInAllApps(id("B")))
        assertEquals(true, unnested.collection(id("B")) != null)
        assertEquals(s, s.withCollectionInAllApps(id("nowhere"), true))
    }

    @Test
    fun anAppMovesOutOfEveryCategoryAndIntoTheTarget() {
        val s = settings(listOf("A", "B"), collection("A", app("x")), collection("B", app("x"), app("y")))
        val moved = s.withAppInCategory(testIdentity("x"), id("B"))
        assertEquals(emptyList(), items(moved, "A"))
        assertEquals(listOf(app("y"), app("x")), items(moved, "B"))
    }

    @Test
    fun aNullTargetLeavesTheAppInNoCategory() {
        val s = settings(listOf("A"), collection("A", app("x"), nest("B")), collection("B", app("x")))
        val moved = s.withAppInCategory(testIdentity("x"), null)
        assertEquals(listOf(nest("B")), items(moved, "A"))
        assertEquals(emptyList(), items(moved, "B"))
    }

    @Test
    fun nestedMovesWork() {
        val s = settings(listOf("A"), collection("A", app("x"), nest("B")), collection("B"))
        val moved = s.withAppInCategory(testIdentity("x"), id("B"))
        assertEquals(listOf(nest("B")), items(moved, "A"))
        assertEquals(listOf(app("x")), items(moved, "B"))
    }

    @Test
    fun anUnknownTargetChangesNothing() {
        val s = settings(listOf("A"), collection("A", app("x")))
        assertEquals(s, s.withAppInCategory(testIdentity("x"), id("nope")))
    }

    @Test
    fun aCollectionOutsideTheCategoriesKeepsItsApps() {
        val s = settings(listOf("A"), collection("A", app("x")), collection("Ring", app("x")))
        assertEquals(listOf(app("x")), items(s.withAppInCategory(testIdentity("x"), null), "Ring"))
    }

    @Test
    fun aNewCategoryGoesAmongTheRootsOrInsideItsParent() {
        val s = settings(listOf("A"), collection("A"))
        val root = s.withCategoryInside(null, id("R"), "Root")
        assertEquals(listOf(id("A"), id("R")), root.categoryRoots)
        assertEquals("Root", root.collection(id("R"))?.name)
        val inner = s.withCategoryInside(id("A"), id("N"), "Inner")
        assertEquals(listOf(id("A")), inner.categoryRoots)
        assertEquals(listOf(nest("N")), items(inner, "A"))
        assertEquals(emptyList(), items(inner, "N"))
    }

    @Test
    fun aNewCategoryIsRefusedForATakenIdOrAMissingParent() {
        val s = settings(listOf("A"), collection("A"))
        assertEquals(s, s.withCategoryInside(null, id("A"), "Again"))
        assertEquals(s, s.withCategoryInside(id("missing"), id("N"), "N"))
    }

    @Test
    fun aCategoryMovesInsideAnotherAndOutToTheRoots() {
        val s = settings(listOf("A", "B"), collection("A"), collection("B"))
        val inside = s.withCategoryMoved(id("B"), id("A"))
        assertEquals(listOf(id("A")), inside.categoryRoots)
        assertEquals(listOf(nest("B")), items(inside, "A"))
        val out = inside.withCategoryMoved(id("B"), null)
        assertEquals(listOf(id("A"), id("B")), out.categoryRoots)
        assertEquals(emptyList(), items(out, "A"))
    }

    @Test
    fun aCategoryCannotMoveIntoItselfOrItsOwnDescendant() {
        val s = settings(listOf("A"), collection("A", nest("B")), collection("B", nest("C")), collection("C"))
        assertEquals(s, s.withCategoryMoved(id("A"), id("A")))
        assertEquals(s, s.withCategoryMoved(id("A"), id("C")))
        assertEquals(s, s.withCategoryMoved(id("B"), id("C")))
    }

    @Test
    fun movingAnUnknownCategoryChangesNothing() {
        val s = settings(listOf("A"), collection("A"))
        assertEquals(s, s.withCategoryMoved(id("zzz"), null))
        assertEquals(s, s.withCategoryMoved(id("A"), id("zzz")))
    }

    @Test
    fun deletingACategoryTakesItOutOfRootsAndParents() {
        val s = settings(listOf("A", "B"), collection("A", nest("B")), collection("B", app("x")))
        val gone = s.withoutCategory(id("B"))
        assertEquals(listOf(id("A")), gone.categoryRoots)
        assertEquals(emptyList(), items(gone, "A"))
        assertNull(gone.collection(id("B")))
    }

    private fun apps(vararg category: Pair<String, String?>) =
        category.map { (name, cat) -> InstalledApp(testIdentity(name), name, category = cat) }

    @Test
    fun suggestionsBecomeRootCategoriesOnlyWhenThereAreNone() {
        val groups = summonCategorySuggestions(apps("a" to "Social", "b" to "Social", "c" to "Audio", "d" to null))
        assertEquals(listOf("Social"), groups.map { it.category })
        val made = SummonSettings().withCategoriesSuggested(groups)
        assertEquals(listOf(suggestedGroupCollectionId("Social")), made.categoryRoots)
        assertEquals(listOf(app("a"), app("b")), made.collection(suggestedGroupCollectionId("Social"))?.items)
        val withRoots = settings(listOf("A"), collection("A"))
        assertEquals(withRoots, withRoots.withCategoriesSuggested(groups))
    }

    @Test
    fun aSuggestedGroupAlreadyAsACollectionIsReusedNotDuplicated() {
        val groups = listOf(SummonGroupSuggestion("Social", listOf(testIdentity("a"))))
        val existing = SummonCollection(suggestedGroupCollectionId("Social"), "Social", listOf(app("z")))
        val made = SummonSettings(collections = listOf(existing)).withCategoriesSuggested(groups)
        assertEquals(1, made.collections.size)
        assertEquals(listOf(existing.id), made.categoryRoots)
    }

    private val many = listOf("a", "b", "c", "d", "e", "f", "g", "h")

    private fun entries(names: List<String>) = names.map(::testEntry)

    @Test
    fun upToSevenItemsAreAllUpFront() {
        val s = settings(listOf("A"), collection("A", *many.take(7).map(::app).toTypedArray()))
        val front = s.categoryFront(id("A"), entries(many))
        assertEquals(7, front.front.size)
        assertTrue(front.behind.isEmpty())
    }

    @Test
    fun eightItemsPutTheFirstSixUpFrontByTitle() {
        val s = settings(listOf("A"), collection("A", *many.reversed().map(::app).toTypedArray()))
        val front = s.categoryFront(id("A"), entries(many))
        assertEquals(many.take(6).map(::app), front.front)
        assertEquals(listOf(app("g"), app("h")), front.behind)
    }

    @Test
    fun mostUsedPutsTheBusiestUpFrontAndKeepsCategoriesInTheCount() {
        val s =
            settings(
                listOf("A"),
                collection("A", *many.take(7).map(::app).toTypedArray(), nest("N")),
                collection("N", app("h")),
                order = SummonCategoryOrder.MOST_USED,
                rank = mapOf("g" to 9, "h" to 5),
            )
        val front = s.categoryFront(id("A"), entries(many))
        assertEquals(listOf(app("g"), nest("N")), front.front.take(2))
        assertEquals(6, front.front.size)
        assertEquals(2, front.behind.size)
    }

    @Test
    fun notInstalledAppsAreLeftOut() {
        val s = settings(listOf("A"), collection("A", app("a"), app("gone")))
        assertEquals(listOf(app("a")), s.categoryFront(id("A"), entries(many)).front)
    }

    @Test
    fun theWayToANestedCategoryStartsAtItsRoot() {
        val s = settings(listOf("A", "B"), collection("A", nest("C")), collection("B"), collection("C", nest("D")))
        assertEquals(listOf(id("A"), id("C"), id("D")), s.categoryPathTo(id("D")))
        assertEquals(listOf(id("B")), s.categoryPathTo(id("B")))
        assertEquals(emptyList(), s.categoryPathTo(id("zzz")))
    }

    @Test
    fun appCountsGoDeepAndSkipAppsNotInstalled() {
        val s = settings(listOf("A"), collection("A", app("a"), app("gone"), nest("B")), collection("B", app("b")))
        assertEquals(2, s.categoryAppCount(id("A"), many.map(::testIdentity).toSet()))
    }

    @Test
    fun appsInNoCategoryAreOtherAtoZ() {
        val s = settings(listOf("A"), collection("A", app("a"), nest("B")), collection("B", app("b")))
        assertEquals(listOf("c", "d"), s.appsInOther(entries(listOf("d", "b", "c", "a"))).map { it.label })
    }
}
