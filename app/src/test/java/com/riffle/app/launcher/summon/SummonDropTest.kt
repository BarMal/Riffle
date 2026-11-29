package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.home.DockModel
import com.riffle.core.domain.launcher.home.GridDimensions
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.LauncherPage
import com.riffle.core.domain.launcher.home.LauncherPageId
import com.riffle.core.domain.launcher.home.LauncherViewMode
import com.riffle.core.domain.launcher.summon.RingLayout
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonCollection
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonPhase
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummonDropTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val work = SummonCollectionId("work")
    private val chat = app("chat")

    private val model =
        SummonRingModel.from(
            settings =
                SummonSettings(
                    slots = listOf(SummonSlot.App(app("maps")), SummonSlot.Collection(work), SummonSlot.MostUsed),
                    collections = listOf(SummonCollection(work, "Work", listOf(SummonSlot.App(app("mail"))))),
                ),
            layout =
                HomeLayout(
                    viewMode = LauncherViewMode.STANDARD_APP_DRAWER,
                    pages = listOf(LauncherPage(LauncherPageId("p"), grid = GridDimensions(4, 5))),
                    selectedPageId = LauncherPageId("p"),
                    dock = DockModel(capacity = 4),
                ),
            installed = listOf("maps", "mail").map { InstalledApp(app(it), it) },
            glanceLabel = { "" },
            favouritesLabel = "Favourites",
            extras =
                SummonRingExtras(
                    mostUsed = SummonMostUsed("Most used", hasAccess = true, apps = listOf(app("maps"))),
                ),
        )

    private fun open(
        path: List<Int>,
        aim: Int?,
    ) = SummonPhase.Open(
        origin = RingPoint(0f, 0f),
        path = path,
        layout = RingLayout(RingPoint(0f, 0f), 100f, listOf(-90f, 30f, 150f), 90f, true),
        finger = RingPoint(0f, 0f),
        aim = aim,
    )

    @Test
    fun droppedOnAnItemTheAppTakesItsPlace() {
        assertEquals(
            LauncherShellAction.AddAppToSummon(chat, SummonDestination.Ring, index = 0),
            summonDropAction(open(emptyList(), aim = 0), model, chat),
        )
    }

    @Test
    fun droppedOnAClosedCollectionTheAppGoesIntoIt() {
        assertEquals(
            LauncherShellAction.AddAppToSummon(chat, SummonDestination.InCollection(work)),
            summonDropAction(open(emptyList(), aim = 1), model, chat),
        )
    }

    @Test
    fun droppedInTheCentreTheAppGoesAtTheEndOfTheLevelShowing() {
        assertEquals(
            LauncherShellAction.AddAppToSummon(chat, SummonDestination.InCollection(work)),
            summonDropAction(open(listOf(1), aim = null), model, chat),
        )
        assertEquals(
            LauncherShellAction.AddAppToSummon(chat, SummonDestination.Ring),
            summonDropAction(open(emptyList(), aim = null), model, chat),
        )
    }

    @Test
    fun insideALevelThatIsNotACollectionNothingCanBeDroppedButOnItItTakesItsPlace() {
        assertNull(summonDropAction(open(listOf(2), aim = null), model, chat))
        assertEquals(
            LauncherShellAction.AddAppToSummon(chat, SummonDestination.Ring, index = 2),
            summonDropAction(open(emptyList(), aim = 2), model, chat),
        )
    }
}
