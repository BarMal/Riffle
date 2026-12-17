package com.riffle.core.domain.launcher.summon

/** The seven letter groups, in ring order: label and the letters each holds. The first also holds "#". */
private val LETTER_GROUPS =
    listOf("ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "T–Z").zip(
        listOf("ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUVWXYZ"),
    )

private const val OTHER_LETTER = '#'

/**
 * Apps by alphabet: seven fixed letter groups, a level of letters inside each, and the apps under their letter. The
 * path to an app follows from its name alone, so nothing moves when apps come and go; a letter with one app is that
 * app, and a letter with more than seven pages with More. Empty groups stay, with no children.
 */
fun alphabetTree(apps: List<SummonAppEntry>): List<SummonAppNode> {
    val byLetter = apps.groupBy { letterOf(it.label) }
    return LETTER_GROUPS.mapIndexed { index, (label, letters) ->
        val keys = if (index == 0) listOf(OTHER_LETTER) + letters.toList() else letters.toList()
        SummonAppNode.Group(label, pagedLevel(keys.mapNotNull { letterNode(it, byLetter[it]) }))
    }
}

private fun letterNode(
    letter: Char,
    apps: List<SummonAppEntry>?,
): SummonAppNode? {
    val sorted = apps?.sortedWith(compareBy({ foldedLabel(it.label) }, { it.label }, { it.identity.toString() }))
    return when {
        sorted.isNullOrEmpty() -> null
        sorted.size == 1 -> sorted.first().let { SummonAppNode.App(it.identity, it.label) }
        else -> {
            val children = sorted.map { SummonAppNode.App(it.identity, it.label) }
            SummonAppNode.Group(letter.toString(), pagedLevel(children))
        }
    }
}

/** The upper-case Latin letter [label] starts with once accents are folded, or "#" for anything else. */
private fun letterOf(label: String): Char {
    val first = foldedLabel(label).firstOrNull()?.uppercaseChar()
    return if (first != null && first in 'A'..'Z') first else OTHER_LETTER
}
