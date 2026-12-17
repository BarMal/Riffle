package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SummonSettingsRingTest {
    private fun app(name: String) = SummonSlot.App(AppIdentity(AppPackageName("pkg.$name"), AppActivityName("$name.M")))

    @Test
    fun theNewSettingsHaveTheirDefaults() {
        val settings = SummonSettings()
        assertEquals(SummonFeel.DEFAULT, settings.feel)
        assertEquals(SummonAllAppsLayout.ALPHABET, settings.allAppsLayout)
        assertEquals(SummonCategoryOrder.TITLE, settings.categoryOrder)
        assertTrue(settings.categoryRoots.isEmpty())
        assertSame(SummonUsageRank.EMPTY, settings.usageRank)
        assertFalse(settings.coachShown)
        assertTrue(settings.reach)
    }

    @Test
    fun aFeelIsClampedAndTheArmTimeFollowsIt() {
        val settings = SummonSettings().withFeel(SummonFeel(armMillis = 5000, pushThroughDp = 1))
        assertEquals(SummonFeel(armMillis = 600, pushThroughDp = 36), settings.feel)
        assertEquals(600, settings.timings.armMillis)
        assertEquals(350, settings.timings.previewMillis)
    }

    @Test
    fun theOtherEditsReplaceOnlyTheirOwnField() {
        val roots = listOf(SummonCollectionId("a"), SummonCollectionId("b"), SummonCollectionId("a"))
        val settings =
            SummonSettings()
                .withAllAppsLayout(SummonAllAppsLayout.CATEGORIES)
                .withCategoryOrder(SummonCategoryOrder.MOST_USED)
                .withCategoryRoots(roots)
                .withCoachShown()
        assertEquals(SummonAllAppsLayout.CATEGORIES, settings.allAppsLayout)
        assertEquals(SummonCategoryOrder.MOST_USED, settings.categoryOrder)
        assertEquals(listOf(SummonCollectionId("a"), SummonCollectionId("b")), settings.categoryRoots)
        assertTrue(settings.coachShown)
    }

    @Test
    fun migrationPutsAllAppsAtItsPositionWhenFree() {
        val migrated = SummonSettings(slots = listOf(app("a"), app("b"))).migratedToPositions()
        val ring = checkNotNull(migrated.positions)
        assertEquals(app("a"), ring.positions[0])
        assertEquals(SummonSlot.AllApps, ring.positions[SUMMON_ALL_APPS_POSITION])
    }

    @Test
    fun migrationUsesTheFirstEmptyPositionWhenItsOwnIsTaken() {
        val slots = (0..5).map { app("a$it") }
        val ring = checkNotNull(SummonSettings(slots = slots).migratedToPositions().positions)
        assertEquals(app("a5"), ring.positions[5])
        assertEquals(SummonSlot.AllApps, ring.positions[6])
    }

    @Test
    fun migrationShelvesAllAppsWhenTheRingIsFullAndDisplacesNothing() {
        val slots = (0..7).map { app("a$it") }
        val ring = checkNotNull(SummonSettings(slots = slots).migratedToPositions().positions)
        assertEquals(slots, ring.positions)
        assertEquals(listOf(SummonSlot.AllApps), ring.shelf)
    }

    @Test
    fun migrationIsIdempotentAndLeavesMigratedSettingsAlone() {
        val once = SummonSettings(slots = listOf(app("a"))).migratedToPositions()
        assertSame(once, once.migratedToPositions())
    }

    @Test
    fun migrationKeepsAllAppsWhereTheUserAlreadyHasIt() {
        val slots = listOf(SummonSlot.AllApps, app("a"))
        val ring = checkNotNull(SummonSettings(slots = slots).migratedToPositions().positions)
        assertEquals(SummonSlot.AllApps, ring.positions[0])
        assertEquals(1, ring.toLegacySlots().count { it == SummonSlot.AllApps })
    }
}
