package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal fun testIdentity(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

internal fun testEntry(label: String) = SummonAppEntry(testIdentity(label), label)

class SummonAllAppsAlphabetTest {
    private fun group(
        tree: List<SummonAppNode>,
        label: String,
    ) = tree.filterIsInstance<SummonAppNode.Group>().first { it.label == label }

    private fun maxLevel(node: SummonAppNode): Int =
        when (node) {
            is SummonAppNode.App -> 0
            is SummonAppNode.Group -> maxOf(node.children.size, node.children.maxOfOrNull { maxLevel(it) } ?: 0)
        }

    /** [count] apps spread over the alphabet, at most [perLetter] under any letter. */
    private fun spread(
        count: Int,
        perLetter: Int,
    ): List<SummonAppEntry> =
        (0 until count).map { i -> testEntry("${'A' + (i % 26)}${i / 26 % perLetter}x$i") }

    @Test
    fun alwaysSevenGroupsEvenWhenEmpty() {
        val tree = alphabetTree(emptyList())
        assertEquals(listOf("ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "T–Z"), tree.map { it.label })
        assertTrue(tree.all { (it as SummonAppNode.Group).children.isEmpty() })
    }

    @Test
    fun everyAppIsReachableAndDepthStaysWithinFive() {
        for (count in listOf(10, 53, 300)) {
            val apps = spread(count, 4)
            val tree = alphabetTree(apps)
            assertEquals(apps.size, tree.sumOf { it.appCount })
            apps.forEach { app ->
                val moves = assertNotNull(tree.movesTo(app.identity), app.label)
                assertTrue(moves <= 5, "${app.label} took $moves moves of $count apps")
            }
            assertTrue(tree.all { maxLevel(it) <= 7 })
        }
    }

    @Test
    fun aLetterWithThirteenAppsStillFitsInFiveMoves() {
        val apps = (0 until 13).map { testEntry("A%02d".format(it)) }
        val tree = alphabetTree(apps)
        assertEquals(5, apps.maxOf { tree.movesTo(it.identity)!! })
    }

    @Test
    fun beyondThirteenAppsInOneLetterTheMoreChainGoesDeeper() {
        val apps = (0 until 14).map { testEntry("A%02d".format(it)) }
        val tree = alphabetTree(apps)
        assertEquals(6, apps.maxOf { tree.movesTo(it.identity)!! })
        assertEquals(14, tree.sumOf { it.appCount })
    }

    @Test
    fun aSingleAppLetterSkipsItsLevel() {
        val tree = alphabetTree(listOf(testEntry("Camera")))
        val abc = group(tree, "ABC")
        assertEquals(listOf("Camera"), abc.children.map { it.label })
        assertTrue(abc.children.single() is SummonAppNode.App)
        assertEquals(3, tree.movesTo(testIdentity("Camera")))
    }

    @Test
    fun diacriticsFoldToTheirLetter() {
        val tree = alphabetTree(listOf(testEntry("Éclair"), testEntry("Eagle")))
        val def = group(tree, "DEF")
        val e = def.children.single() as SummonAppNode.Group
        assertEquals("E", e.label)
        assertEquals(listOf("Eagle", "Éclair"), e.children.map { it.label })
    }

    @Test
    fun digitsSymbolsAndOtherScriptsGoUnderHash() {
        val tree = alphabetTree(listOf(testEntry("1Password"), testEntry("日本"), testEntry("_x"), testEntry("Ant")))
        val abc = group(tree, "ABC")
        val hash = abc.children.first() as SummonAppNode.Group
        assertEquals("#", hash.label)
        assertEquals(3, hash.appCount)
        assertEquals("A", abc.children[1].let { it as? SummonAppNode.Group }?.label ?: "A")
    }

    @Test
    fun caseIsIgnoredAndOrderIsStable() {
        val a = testEntry("apple")
        val b = testEntry("Apple")
        val c = testEntry("Avocado")
        val first = alphabetTree(listOf(c, b, a))
        val second = alphabetTree(listOf(a, b, c))
        assertEquals(first, second)
        val letter = group(first, "ABC").children.single() as SummonAppNode.Group
        assertEquals(listOf("Apple", "apple", "Avocado"), letter.children.map { it.label })
    }

    @Test
    fun tToZGroupHoldsItsLetters() {
        val tree = alphabetTree(listOf(testEntry("Tea"), testEntry("Zoo"), testEntry("Zed")))
        assertEquals(listOf("Tea", "Z"), group(tree, "T–Z").children.map { it.label })
    }
}
