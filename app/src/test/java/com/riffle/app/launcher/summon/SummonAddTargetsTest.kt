package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.summon.SummonCollection
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class SummonAddTargetsTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val work = SummonCollectionId("work")

    @Test
    fun eachPlaceSaysWhetherTheAppCanBeAddedThereAndWhatAddingDoes() {
        val settings =
            SummonSettings(
                slotCount = 3,
                slots = listOf(SummonSlot.App(app("maps")), SummonSlot.Collection(work), SummonSlot.Favourites),
                collections = listOf(SummonCollection(work, "Work", listOf(SummonSlot.App(app("mail"))))),
            )
        assertEquals(
            listOf(
                SummonAddTarget(emptyList(), SummonAddStatus.FULL, null),
                SummonAddTarget(listOf("Work"), SummonAddStatus.ADDED, null),
            ),
            summonAddTargets(settings, app("mail")),
        )
        assertEquals(
            SummonAddTarget(
                listOf("Work"),
                SummonAddStatus.AVAILABLE,
                LauncherShellAction.AddAppToSummon(app("chat"), SummonDestination.InCollection(work)),
            ),
            summonAddTargets(settings, app("chat"))[1],
        )
    }
}
