package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import kotlin.test.Test
import kotlin.test.assertEquals

class SummonAddSearchTest {
    private fun app(label: String) =
        SummonAddCandidate(SummonSlot.App(testIdentity(label)), label, SummonAddSection.APPS)

    private fun labels(list: List<SummonAddCandidate>) = list.map { it.label }

    @Test
    fun aBlankQueryKeepsEverythingInOrder() {
        val all = listOf(app("Zed"), app("Alpha"), app("Mid"))
        assertEquals(all, filterAddCandidates(all, ""))
        assertEquals(all, filterAddCandidates(all, "   "))
    }

    @Test
    fun caseIsIgnored() {
        assertEquals(listOf("Maps"), labels(filterAddCandidates(listOf(app("Maps"), app("Mail")), "MAP")))
    }

    @Test
    fun accentsAreFoldedBothWays() {
        val all = listOf(app("Café"), app("Cable"))
        assertEquals(listOf("Café"), labels(filterAddCandidates(all, "cafe")))
        assertEquals(listOf("Cafe"), labels(filterAddCandidates(listOf(app("Cafe")), "CAFÉ")))
    }

    @Test
    fun wordStartsRankBeforeMatchesElsewhere() {
        val all = listOf(app("Chomp"), app("Home"), app("Smart Home"), app("Homer"))
        assertEquals(listOf("Home", "Smart Home", "Homer", "Chomp"), labels(filterAddCandidates(all, "hom")))
    }

    @Test
    fun theOriginalOrderIsKeptWithinARank() {
        val all = listOf(app("Beta Map"), app("Alpha Map"), app("Map"))
        assertEquals(listOf("Beta Map", "Alpha Map", "Map"), labels(filterAddCandidates(all, "map")))
    }

    @Test
    fun nothingMatchingIsEmpty() {
        assertEquals(emptyList(), filterAddCandidates(listOf(app("Maps")), "zzz"))
    }

    @Test
    fun sectionsKeepTheirOrderWhenSearching() {
        val glance =
            SummonAddCandidate(SummonSlot.Glance(GlanceWidgetKind.NEXT_EVENT), "Next event", SummonAddSection.GLANCES)
        val all = listOf(glance, app("Next app"))
        assertEquals(listOf("Next app", "Next event"), labels(filterAddCandidates(all, "next")))
    }

    @Test
    fun slotsAreListedUnderTheirSection() {
        assertEquals(SummonAddSection.RIFFLE, SummonSlot.AllApps.addSection())
        assertEquals(SummonAddSection.RIFFLE, SummonSlot.Favourites.addSection())
        assertEquals(SummonAddSection.RIFFLE, SummonSlot.MostUsed.addSection())
        assertEquals(SummonAddSection.GLANCES, SummonSlot.Glance(GlanceWidgetKind.TOP_STORY).addSection())
        assertEquals(SummonAddSection.APPS, SummonSlot.App(testIdentity("x")).addSection())
    }
}
