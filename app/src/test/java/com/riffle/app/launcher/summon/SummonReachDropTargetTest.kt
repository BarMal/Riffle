package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.summon.SUMMON_ALL_APPS_POSITION
import com.riffle.core.domain.launcher.summon.SummonCollection
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonPositions
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonReachDropTargetTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val work = SummonCollectionId("work")
    private val chat = app("chat")
    private val settings =
        SummonSettings(
            positions =
                SummonPositions(
                    List(8) {
                        when (it) {
                            0 -> SummonSlot.App(app("maps"))
                            1 -> SummonSlot.Collection(work)
                            else -> null
                        }
                    },
                ),
            collections = listOf(SummonCollection(work, "Work", emptyList())),
        )

    @Test
    fun aDropOnAPositionStoresTheNewPositions() {
        val action = summonReachDropAction(settings, aimed = 2, app = chat) as LauncherShellAction.SetSummonSettings
        assertEquals(SummonSlot.App(chat), action.settings.ringPositions.positions[2])
    }

    @Test
    fun anOccupiedPositionSendsItsOccupantToTheShelf() {
        val action = summonReachDropAction(settings, aimed = 0, app = chat) as LauncherShellAction.SetSummonSettings
        assertTrue(SummonSlot.App(app("maps")) in action.settings.ringPositions.shelf)
    }

    @Test
    fun aDropOnACollectionAddsTheAppToIt() {
        assertEquals(
            LauncherShellAction.AddAppToSummon(chat, SummonDestination.InCollection(work)),
            summonReachDropAction(settings, aimed = 1, app = chat),
        )
    }

    @Test
    fun aDropOnAllAppsChangesNothing() {
        val migrated = settings.copy(positions = null, slots = emptyList())
        assertNull(summonReachDropAction(migrated, aimed = SUMMON_ALL_APPS_POSITION, app = chat))
    }
}
