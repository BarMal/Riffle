package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SummonFirstRingTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private fun apps(
        prefix: String,
        count: Int,
    ) = (1..count).map { app("$prefix$it") }

    @Test
    fun noAppsGivesAnEmptyRing() {
        assertEquals(SummonPositions.EMPTY, firstSummonRing(emptyList(), emptyList()))
    }

    @Test
    fun threeAppsFillTheFirstThreePositions() {
        val ring = firstSummonRing(apps("m", 3), emptyList())
        assertEquals(apps("m", 3).map(SummonSlot::App), ring.positions.take(3))
        assertTrue(ring.positions.drop(3).all { it == null })
        assertTrue(ring.shelf.isEmpty())
    }

    @Test
    fun sevenAppsSkipTheLowerLeftPosition() {
        val ring = firstSummonRing(apps("m", 7), emptyList())
        assertNull(ring.positions[5])
        assertEquals(apps("m", 7).map(SummonSlot::App), ring.positions.filterNotNull())
        assertEquals(SummonSlot.App(app("m6")), ring.positions[6])
        assertEquals(SummonSlot.App(app("m7")), ring.positions[7])
    }

    @Test
    fun manyAppsStopAtSevenAndLeaveTheShelfEmpty() {
        val ring = firstSummonRing(apps("m", 20), apps("f", 5))
        assertEquals(7, ring.positions.filterNotNull().size)
        assertNull(ring.positions[5])
        assertEquals(apps("m", 7).map(SummonSlot::App), ring.positions.filterNotNull())
        assertTrue(ring.shelf.isEmpty())
    }

    @Test
    fun favouritesTopUpWithoutDuplicates() {
        val most = apps("m", 2)
        val favourites = listOf(most[0]) + apps("f", 3)
        val ring = firstSummonRing(most, favourites)
        assertEquals(
            listOf(most[0], most[1]) + apps("f", 3),
            ring.positions.filterNotNull().map { (it as SummonSlot.App).identity },
        )
    }
}
