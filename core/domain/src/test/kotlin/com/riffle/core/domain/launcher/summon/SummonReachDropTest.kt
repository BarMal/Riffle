package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SummonReachDropTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val work = SummonCollectionId("work")
    private val maps = SummonSlot.App(app("maps"))
    private val mail = SummonSlot.App(app("mail"))
    private val chat = app("chat")

    private fun settings(vararg items: SummonSlot?): SummonSettings =
        SummonSettings(
            positions = SummonPositions(List(SUMMON_POSITION_COUNT) { items.getOrNull(it) }),
            collections = listOf(SummonCollection(work, "Work", listOf(mail))),
        )

    @Test
    fun anEmptyPositionIsFilled() {
        val outcome = SummonReachDrop.decide(settings(maps, null, mail), aimed = 1, app = chat)
        val place = assertIs<SummonDropOutcome.Place>(outcome)
        assertEquals(1, place.position)
        assertEquals(SummonSlot.App(chat), place.settings.ringPositions.positions[1])
        assertEquals(emptyList(), place.settings.ringPositions.shelf)
    }

    @Test
    fun anOccupiedPositionTakesTheAppAndTheOccupantGoesToTheShelf() {
        val place = assertIs<SummonDropOutcome.Place>(SummonReachDrop.decide(settings(maps, mail), 0, chat))
        assertEquals(SummonSlot.App(chat), place.settings.ringPositions.positions[0])
        assertEquals(listOf<SummonSlot>(maps), place.settings.ringPositions.shelf)
    }

    @Test
    fun aCollectionTakesTheAppInstead() {
        val outcome = SummonReachDrop.decide(settings(maps, SummonSlot.Collection(work)), aimed = 1, app = chat)
        assertEquals(SummonDropOutcome.IntoCollection(work), outcome)
    }

    @Test
    fun aCollectionThatAlreadyHoldsTheAppChangesNothing() {
        val outcome = SummonReachDrop.decide(settings(SummonSlot.Collection(work)), aimed = 0, app = app("mail"))
        assertEquals(SummonDropOutcome.Nothing, outcome)
    }

    @Test
    fun allAppsIsNeverDisplaced() {
        val outcome = SummonReachDrop.decide(settings(SummonSlot.AllApps), aimed = 0, app = chat)
        assertEquals(SummonDropOutcome.Nothing, outcome)
    }

    @Test
    fun nothingAimedFillsTheFirstEmptyPosition() {
        val place = assertIs<SummonDropOutcome.Place>(SummonReachDrop.decide(settings(maps, mail), null, chat))
        assertEquals(2, place.position)
    }

    @Test
    fun nothingAimedOnAFullRingChangesNothing() {
        val full = settings(*Array(SUMMON_POSITION_COUNT) { SummonSlot.App(app("a$it")) })
        assertEquals(SummonDropOutcome.Nothing, SummonReachDrop.decide(full, aimed = null, app = chat))
    }

    @Test
    fun anAppAlreadyAtThatPositionChangesNothing() {
        assertEquals(SummonDropOutcome.Nothing, SummonReachDrop.decide(settings(maps), aimed = 0, app = app("maps")))
    }

    @Test
    fun anAppElsewhereOnTheRingSwapsPlaces() {
        val place = assertIs<SummonDropOutcome.Place>(SummonReachDrop.decide(settings(maps, mail), 1, app("maps")))
        assertEquals(listOf<SummonSlot?>(mail, maps), place.settings.ringPositions.positions.take(2))
    }
}

class SummonReachTopOnlyTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    @Test
    fun theTopLevelKeepsItsItemsButNothingIsBelowThem() {
        val leaf = SummonRingNode.Action("Compose")
        val plan =
            SummonReachPlan(
                List(SummonReachLevels.POSITIONS) {
                    if (it == 0) SummonRingNode.App(app("mail"), "Mail", listOf(leaf)) else null
                },
            )
        val flat = plan.topOnly()
        assertEquals("Mail", flat.top[0]?.label)
        assertEquals(emptyList(), flat.top[0]?.children)
        assertEquals(listOf(leaf), plan.top[0]?.children)
    }
}
