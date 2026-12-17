package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SummonAllAppsCategoriesTest {
    private fun id(name: String) = SummonCollectionId(name)

    private fun collection(
        name: String,
        vararg items: SummonSlot,
    ) = SummonCollection(id(name), name, items.toList())

    private fun slot(name: String) = SummonSlot.App(testIdentity(name))

    private fun nest(name: String) = SummonSlot.Collection(id(name))

    private fun tree(
        apps: List<String>,
        collections: List<SummonCollection>,
        roots: List<String>,
        order: SummonCategoryOrder = SummonCategoryOrder.TITLE,
        rank: Map<String, Int> = emptyMap(),
    ) = categoryTree(apps.map(::testEntry), collections, roots.map(::id), order) {
        rank[it.packageName.value.removePrefix("pkg.")] ?: 0
    }

    private fun labels(nodes: List<SummonAppNode>) = nodes.map { it.label }

    @Test
    fun nestsCategoriesAndKeepsOtherLast() {
        val result =
            tree(
                apps = listOf("Mail", "Chat", "Maps", "Solo"),
                collections =
                    listOf(
                        collection("Social", slot("Chat"), nest("Work")),
                        collection("Work", slot("Mail")),
                    ),
                roots = listOf("Social"),
            )
        assertEquals(listOf("Social", "Other"), labels(result))
        val social = result[0] as SummonAppNode.Group
        assertEquals(id("Social"), social.collection)
        assertEquals(listOf("Chat", "Work"), labels(social.children))
        assertEquals(listOf("Maps", "Solo"), labels((result[1] as SummonAppNode.Group).children))
    }

    @Test
    fun cycleIsSkippedAndUninstalledAndOtherSlotsIgnored() {
        val result =
            tree(
                apps = listOf("A"),
                collections =
                    listOf(
                        collection("X", slot("A"), nest("Y"), slot("Gone"), SummonSlot.Favourites),
                        collection("Y", nest("X")),
                    ),
                roots = listOf("X"),
            )
        val x = result.single() as SummonAppNode.Group
        assertEquals(listOf("A", "Y"), labels(x.children))
        assertTrue((x.children[1] as SummonAppNode.Group).children.isEmpty())
    }

    @Test
    fun noOtherGroupWhenEverythingIsPlaced() {
        val result = tree(listOf("A"), listOf(collection("X", slot("A"))), listOf("X"))
        assertEquals(listOf("X"), labels(result))
    }

    @Test
    fun titleOrderMixesGroupsAndAppsAndFoldsAccents() {
        val result =
            tree(
                apps = listOf("Zed", "Éa", "Mid"),
                collections =
                    listOf(
                        collection("X", slot("Zed"), slot("Éa"), nest("Inner")),
                        collection("Inner", slot("Mid")),
                    ),
                roots = listOf("X"),
            )
        assertEquals(listOf("Éa", "Inner", "Zed"), labels((result.single() as SummonAppNode.Group).children))
    }

    @Test
    fun mostUsedOrdersByWeightAndGroupsSumTheirApps() {
        val result =
            tree(
                apps = listOf("A", "B", "C", "D"),
                collections =
                    listOf(
                        collection("X", slot("A"), slot("B"), nest("G")),
                        collection("G", slot("C"), slot("D")),
                    ),
                roots = listOf("X"),
                order = SummonCategoryOrder.MOST_USED,
                rank = mapOf("A" to 5, "B" to 1, "C" to 4, "D" to 3),
            )
        assertEquals(listOf("G", "A", "B"), labels((result.single() as SummonAppNode.Group).children))
    }

    @Test
    fun rootsFollowTheSameOrderRule() {
        val collections = listOf(collection("Low", slot("A")), collection("High", slot("B")))
        val byTitle = tree(listOf("A", "B"), collections, listOf("Low", "High"))
        assertEquals(listOf("High", "Low"), labels(byTitle))
        val used = mapOf("A" to 9)
        val byUse = tree(listOf("A", "B"), collections, listOf("Low", "High"), SummonCategoryOrder.MOST_USED, used)
        assertEquals(listOf("Low", "High"), labels(byUse))
    }

    @Test
    fun moreComesAfterSorting() {
        val names = (1..9).map { "App$it" }
        val result =
            tree(
                apps = names,
                collections = listOf(collection("X", *names.map(::slot).toTypedArray())),
                roots = listOf("X"),
                order = SummonCategoryOrder.MOST_USED,
                rank = names.associateWith { it.last().digitToInt() },
            )
        val children = (result.single() as SummonAppNode.Group).children
        val shown = labels(children).let { it.take(6) + it.last() }
        assertEquals(listOf("App9", "App8", "App7", "App6", "App5", "App4", "More"), shown)
        assertEquals(7, children.size)
        assertEquals(listOf("App3", "App2", "App1"), labels((children.last() as SummonAppNode.Group).children))
    }

    @Test
    fun moreRootsPageToo() {
        val names = (1..8).map { "C$it" }
        val result = tree(emptyList(), names.map { collection(it) }, names)
        assertEquals(7, result.size)
        assertEquals("More", result.last().label)
    }

    @Test
    fun categoriesWithoutRootsFallBackToTheAlphabet() {
        val apps = listOf(testEntry("Camera"))
        val order = SummonCategoryOrder.TITLE
        val result = allAppsTree(SummonAllAppsLayout.CATEGORIES, apps, emptyList(), emptyList(), order) { 0 }
        assertEquals(alphabetTree(apps), result)
    }

    @Test
    fun alphabetLayoutIgnoresCategories() {
        val apps = listOf(testEntry("Camera"))
        val c = listOf(collection("X", slot("Camera")))
        val order = SummonCategoryOrder.TITLE
        val result = allAppsTree(SummonAllAppsLayout.ALPHABET, apps, c, listOf(id("X")), order) { 0 }
        assertEquals(alphabetTree(apps), result)
    }
}
