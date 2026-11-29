package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.home.AppShortcutItem
import com.riffle.core.domain.launcher.home.DockModel
import com.riffle.core.domain.launcher.home.GridDimensions
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.LauncherItemId
import com.riffle.core.domain.launcher.home.LauncherPage
import com.riffle.core.domain.launcher.home.LauncherPageId
import com.riffle.core.domain.launcher.home.LauncherViewMode
import kotlin.test.Test
import kotlin.test.assertEquals

class SummonSuggestedGroupsTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private fun installed(
        name: String,
        category: String?,
    ) = InstalledApp(app(name), name, category = category)

    private val apps =
        listOf(
            installed("chat", "Social"),
            installed("forum", "Social"),
            installed("photos", "Social"),
            installed("music", "Audio"),
            installed("podcasts", "Audio"),
            installed("maps", "Maps"),
            installed("notes", null),
            installed("files", null),
        )

    private fun layout(dock: List<String> = emptyList()) =
        HomeLayout(
            viewMode = LauncherViewMode.STANDARD_APP_DRAWER,
            pages = listOf(LauncherPage(LauncherPageId("p"), grid = GridDimensions(4, 5))),
            selectedPageId = LauncherPageId("p"),
            dock = DockModel(capacity = 4, items = dock.map { AppShortcutItem(LauncherItemId(it), app(it), it) }),
        )

    @Test
    fun eachCategoryWithTwoOrMoreAppsIsSuggestedAndUncategorisedAppsAreLeftOut() {
        val suggestions = summonSuggestedGroups(SummonSettings(), layout(), apps)
        assertEquals(
            listOf(
                SummonGroupSuggestion("Social", listOf(app("chat"), app("forum"), app("photos"))),
                SummonGroupSuggestion("Audio", listOf(app("music"), app("podcasts"))),
            ),
            suggestions,
        )
    }

    @Test
    fun appsOnTheRingOrInFavouritesAreLeftOutOfSuggestions() {
        val settings = SummonSettings(slots = listOf(SummonSlot.App(app("chat")), SummonSlot.Favourites))
        val suggestions = summonSuggestedGroups(settings, layout(dock = listOf("music")), apps)
        assertEquals(listOf(SummonGroupSuggestion("Social", listOf(app("forum"), app("photos")))), suggestions)
    }

    @Test
    fun addingASuggestionMakesItACollectionOnTheRingAndStopsSuggestingIt() {
        val social = summonSuggestedGroups(SummonSettings(), layout(), apps).first()
        val added = SummonSettings().withSuggestedGroup(social)
        val id = suggestedGroupCollectionId("Social")
        assertEquals(listOf<SummonSlot>(SummonSlot.Collection(id)), added.slots)
        assertEquals(
            SummonCollection(id, "Social", social.apps.map(SummonSlot::App)),
            added.collection(id),
        )
        assertEquals(listOf("Audio"), summonSuggestedGroups(added, layout(), apps).map { it.category })
    }
}
