package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.settings.EffectiveFeatures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummonReachAccessTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private fun entryApp(name: String) = SummonEntry.App(app(name), name.replaceFirstChar(Char::uppercase))

    private val work = SummonEntry.Folder("work", "Work", listOf(entryApp("mail"), entryApp("chat")))
    private val allApps = SummonEntry.Folder(ALL_APPS_ID, "All apps", emptyList())
    private val glance = SummonEntry.Glance(GlanceWidgetKind.NOW_PLAYING, "Now playing")

    private val model =
        SummonReachModel(
            listOf(entryApp("maps"), null, work, glance, null, null, allApps, null).map {
                it?.let {
                        entry ->
                    reachOf(entry, "Open")
                }
            },
        )

    private val items = summonReachAccessItems(model)

    @Test
    fun everyItemIsListedWithItsPosition() {
        assertEquals(
            listOf("Maps", "Mail", "Chat", "Now playing", "All apps"),
            items.map { it.label },
        )
        assertEquals(listOf(0, 2, 2, 3, 6), items.map { it.position })
    }

    @Test
    fun theMenuDoesNotOfferAPlaceTheRingAlreadyHolds() {
        val all = summonMenuPlaces(EffectiveFeatures(), emptyList()).map { it.action }
        assertEquals(LauncherShellAction.OpenSearch, all.first())
        val left = summonMenuPlaces(EffectiveFeatures(), listOf(items.last().action)).map { it.action }
        assertEquals(all - LauncherShellAction.OpenAppDrawer, left)
    }

    @Test
    fun anItemInACollectionIsDrawnAsItself() {
        assertEquals("Mail", items[1].entry.label)
        assertEquals(allApps, items.last().entry)
    }

    @Test
    fun allAppsOpensTheLibraryAndAnAppLaunches() {
        assertEquals(LauncherShellAction.OpenAppDrawer, items.last().action)
        assertEquals(LauncherShellAction.LaunchApp(app("maps")), items.first().action)
        assertEquals(LauncherShellAction.OpenStream, items[3].action)
    }

    @Test
    fun theAppsOfACollectionAreNamedAfterIt() {
        assertEquals(listOf(null, "Work", "Work", null, null), items.map { it.inside })
    }

    @Test
    fun theLabelNamesTheItemAndItsDirection() {
        val string: (Int, Array<out Any>) -> String = { id, args -> "$id:${args.joinToString("|")}" }
        val label = reachAccessLabel(string, items.first())
        assertEquals(true, label.contains("Maps"))
        assertNull(items.first().inside)
    }
}
