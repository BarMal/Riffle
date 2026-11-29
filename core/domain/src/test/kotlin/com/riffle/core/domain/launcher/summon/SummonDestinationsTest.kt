package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals

class SummonDestinationsTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val work = SummonCollectionId("work")
    private val tools = SummonCollectionId("tools")
    private val loose = SummonCollectionId("loose")

    private val settings =
        SummonSettings(
            slotCount = 3,
            slots = listOf(SummonSlot.App(app("maps")), SummonSlot.Collection(work)),
            collections =
                listOf(
                    SummonCollection(work, "Work", listOf(SummonSlot.App(app("mail")), SummonSlot.Collection(tools))),
                    SummonCollection(tools, "Tools"),
                    SummonCollection(loose, "Loose"),
                ),
        )

    @Test
    fun theRingComesFirstThenCollectionsNestedAsTheyAreThenAnyNotPlacedAnywhere() {
        assertEquals(
            listOf(
                SummonDestinationChoice(SummonDestination.Ring, emptyList()),
                SummonDestinationChoice(SummonDestination.InCollection(work), listOf("Work")),
                SummonDestinationChoice(SummonDestination.InCollection(tools), listOf("Work", "Tools")),
                SummonDestinationChoice(SummonDestination.InCollection(loose), listOf("Loose")),
            ),
            summonDestinations(settings),
        )
    }

    @Test
    fun anAppGoesOnTheRingWhileItHasRoomAndIntoAnyCollection() {
        val onRing = settings.withSlotIn(SummonDestination.Ring, SummonSlot.App(app("chat")))
        assertEquals(SummonSlot.App(app("chat")), onRing.ringSlots.last())
        assertEquals(true, onRing.isFull(SummonDestination.Ring))
        assertEquals(onRing, onRing.withSlotIn(SummonDestination.Ring, SummonSlot.App(app("notes"))))

        val inTools = settings.withSlotIn(SummonDestination.InCollection(tools), SummonSlot.App(app("files")))
        assertEquals(listOf<SummonSlot>(SummonSlot.App(app("files"))), inTools.collection(tools)?.items)
    }

    @Test
    fun aDestinationSaysWhetherItAlreadyHoldsTheApp() {
        assertEquals(true, settings.holds(SummonDestination.Ring, SummonSlot.App(app("maps"))))
        assertEquals(true, settings.holds(SummonDestination.InCollection(work), SummonSlot.App(app("mail"))))
        assertEquals(false, settings.holds(SummonDestination.InCollection(tools), SummonSlot.App(app("mail"))))
    }

    @Test
    fun anItemCanBeInsertedAtAPlaceEvenOnAFullRingWhichThenShowsOneFewer() {
        val full = settings.withSlotIn(SummonDestination.Ring, SummonSlot.App(app("chat")))
        val inserted = full.withSlotInsertedIn(SummonDestination.Ring, SummonSlot.App(app("notes")), index = 0)
        assertEquals(
            listOf(SummonSlot.App(app("notes")), SummonSlot.App(app("maps")), SummonSlot.Collection(work)),
            inserted.ringSlots,
        )
        assertEquals(SummonSlot.App(app("chat")), inserted.slots.last())

        val intoWork = settings.withSlotInsertedIn(SummonDestination.InCollection(work), SummonSlot.App(app("x")), 0)
        assertEquals(SummonSlot.App(app("x")), intoWork.collection(work)?.items?.first())
        assertEquals(settings, settings.withSlotInsertedIn(SummonDestination.Ring, SummonSlot.App(app("maps")), 1))
    }

    @Test
    fun eachPlaceListsWhatItShowsAndAnItemCanBeTakenOutOfIt() {
        assertEquals(
            listOf(SummonSlot.App(app("maps")), SummonSlot.Collection(work)),
            settings.itemsIn(SummonDestination.Ring),
        )
        assertEquals(
            listOf(SummonSlot.Collection(work)),
            settings.withoutItemIn(SummonDestination.Ring, 0).itemsIn(SummonDestination.Ring),
        )
        assertEquals(
            listOf<SummonSlot>(SummonSlot.Collection(tools)),
            settings.withoutItemIn(
                SummonDestination.InCollection(work),
                0,
            ).itemsIn(SummonDestination.InCollection(work)),
        )
    }
}
