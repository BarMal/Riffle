package com.riffle.core.domain.launcher.summon

/** The sections of the add picker, in the order they are listed. */
enum class SummonAddSection { APPS, RIFFLE, GLANCES, COLLECTIONS, SHORTCUTS }

/** One thing the add picker offers: the [slot] it adds, the [label] it is searched by and the [section] it sits in. */
data class SummonAddCandidate(
    val slot: SummonSlot,
    val label: String,
    val section: SummonAddSection,
)

/** The section a slot is listed under. */
fun SummonSlot.addSection(): SummonAddSection =
    when (this) {
        is SummonSlot.App -> SummonAddSection.APPS
        is SummonSlot.Folder, SummonSlot.Favourites, SummonSlot.MostUsed, SummonSlot.AllApps -> SummonAddSection.RIFFLE
        is SummonSlot.Glance -> SummonAddSection.GLANCES
        is SummonSlot.Collection -> SummonAddSection.COLLECTIONS
        is SummonSlot.Shortcut -> SummonAddSection.SHORTCUTS
    }

/**
 * The candidates whose label matches [query]: case and accents ignored, a match at the start of a word ranked before
 * one elsewhere, the sections in their own order and the original order kept within a rank. A blank query keeps
 * them all in the order given.
 */
fun filterAddCandidates(
    all: List<SummonAddCandidate>,
    query: String,
): List<SummonAddCandidate> {
    val needle = foldedLabel(query)
    return if (needle.isEmpty()) {
        all
    } else {
        all
            .mapNotNull { candidate -> matchRank(foldedLabel(candidate.label), needle)?.let { candidate to it } }
            .sortedWith(compareBy({ it.first.section }, { it.second }))
            .map { it.first }
    }
}

private const val WORD_START = 0
private const val ELSEWHERE = 1

private fun matchRank(
    label: String,
    needle: String,
): Int? =
    when {
        wordStartsMatch(label, needle) -> WORD_START
        label.contains(needle) -> ELSEWHERE
        else -> null
    }

private fun wordStartsMatch(
    label: String,
    needle: String,
): Boolean =
    label.indices.any { (it == 0 || !label[it - 1].isLetterOrDigit()) && label.startsWith(needle, it) }
