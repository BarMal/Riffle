package com.riffle.app.launcher

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.home.LauncherItemId
import com.riffle.core.domain.launcher.icons.IconPackDrawableRef
import com.riffle.core.domain.launcher.settings.FeatureSettings
import com.riffle.core.domain.launcher.settings.LauncherSettings
import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonAllAppsLayout
import com.riffle.core.domain.launcher.summon.SummonCategoryOrder
import com.riffle.core.domain.launcher.summon.SummonCollection
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonDockMode
import com.riffle.core.domain.launcher.summon.SummonFeel
import com.riffle.core.domain.launcher.summon.SummonHeader
import com.riffle.core.domain.launcher.summon.SummonKeepGesture
import com.riffle.core.domain.launcher.summon.SummonLauncherAction
import com.riffle.core.domain.launcher.summon.SummonPositions
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.SummonTimings
import com.riffle.core.domain.launcher.summon.SummonUsageRank
import com.riffle.core.domain.launcher.summon.TravelMode
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonSettingsJsonCodecTest {
    private val mail = AppIdentity(AppPackageName("com.example.mail"), AppActivityName("com.example.mail.Main"))
    private val maps = AppIdentity(AppPackageName("com.example.maps"), AppActivityName("com.example.maps.Main"))

    private val custom =
        SummonSettings(
            slotCount = 6,
            slots =
                listOf(
                    SummonSlot.App(mail),
                    SummonSlot.Folder(LauncherItemId("folder-1")),
                    SummonSlot.Glance(GlanceWidgetKind.NOW_PLAYING),
                    SummonSlot.Favourites,
                    SummonSlot.Collection(SummonCollectionId("work")),
                ),
            collections =
                listOf(
                    SummonCollection(
                        SummonCollectionId("work"),
                        "Work",
                        listOf(SummonSlot.App(mail), SummonSlot.Collection(SummonCollectionId("tools"))),
                        icon = IconPackDrawableRef("pack.icons", "folder_work"),
                    ),
                    SummonCollection(SummonCollectionId("tools"), "Tools"),
                ),
            header = SummonHeader.HomeWidget(LauncherItemId("widget-3")),
            timings = SummonTimings(armMillis = 250, previewMillis = 400, acceptMillis = 500, slideMillis = 700),
            showHints = false,
            invertRingMotion = true,
            iconSizeDp = 52,
            keepGesture = SummonKeepGesture.REST_TO_LOCK,
            dockMode = SummonDockMode.DOCKED,
            dockShown = false,
        )

    @Test
    fun summonSettingsAndTheSwitchSurviveARoundTrip() {
        val settings = LauncherSettings(features = FeatureSettings(summon = true), summon = custom)
        val decoded = decodeLauncherSettings(encodeLauncherSettings(settings))
        assertEquals(custom, decoded.summon)
        assertEquals(true, decoded.features.summon)
    }

    @Test
    fun everyShortcutSurvivesARoundTripAndOneThatCannotBeReadIsSkipped() {
        val shortcuts =
            SummonLauncherAction.entries.map(SummonShortcut::Launcher) +
                listOf(
                    SummonShortcut.Directions(
                        "Home",
                        "1 High St",
                        GeoPoint(51.5, -0.12),
                        DirectionsApp.CITYMAPPER,
                        TravelMode.TRANSIT,
                    ),
                    SummonShortcut.Directions("Work", "2 Low Rd", null, DirectionsApp.GOOGLE_MAPS, TravelMode.CYCLE),
                    SummonShortcut.Link("Timer", "clock://timer"),
                    SummonShortcut.Pair(mail, maps),
                    SummonShortcut.AppAction(mail, "compose", "New message"),
                )
        val settings = SummonSettings(slots = shortcuts.map(SummonSlot::Shortcut))
        val saved = JSONObject(encodeLauncherSettings(LauncherSettings(summon = settings)))
        assertEquals(settings.slots, decodeLauncherSettings(saved.toString()).summon.slots)

        saved.getJSONObject("summon").getJSONArray("slots").getJSONObject(0).put("place", "TELEPORT")
        assertEquals(settings.slots.drop(1), decodeLauncherSettings(saved.toString()).summon.slots)
    }

    @Test
    fun aLauncherActionSavedAsAPlaceStillReads() {
        val saved = JSONObject(encodeLauncherSettings(LauncherSettings(summon = SummonSettings())))
        saved.getJSONObject("summon").put(
            "slots",
            JSONArray().put(JSONObject().put("kind", "shortcut").put("type", "place").put("place", "LIBRARY")),
        )
        assertEquals(
            listOf(SummonSlot.Shortcut(SummonShortcut.Launcher(SummonLauncherAction.LIBRARY))),
            decodeLauncherSettings(saved.toString()).summon.slots,
        )
    }

    @Test
    fun theRingsAnimationIsNotReversedInSettingsSavedBeforeTheChoice() {
        val reversed = LauncherSettings(summon = SummonSettings(invertRingMotion = true))
        val saved = JSONObject(encodeLauncherSettings(reversed))
        assertEquals(true, decodeLauncherSettings(saved.toString()).summon.invertRingMotion)
        saved.getJSONObject("summon").remove("invertRingMotion")
        assertEquals(false, decodeLauncherSettings(saved.toString()).summon.invertRingMotion)
    }

    @Test
    fun categorySymbolsAreOnUnlessTurnedOff() {
        val off = LauncherSettings(summon = SummonSettings(categorySymbols = false))
        val saved = JSONObject(encodeLauncherSettings(off))
        assertEquals(false, decodeLauncherSettings(saved.toString()).summon.categorySymbols)
        saved.getJSONObject("summon").remove("categorySymbols")
        assertEquals(true, decodeLauncherSettings(saved.toString()).summon.categorySymbols)
    }

    @Test
    fun hintsAreShownUnlessTurnedOff() {
        assertEquals(true, SummonSettings().showHints)
        val saved = JSONObject(encodeLauncherSettings(LauncherSettings(summon = SummonSettings())))
        saved.getJSONObject("summon").remove("showHints")
        assertEquals(true, decodeLauncherSettings(saved.toString()).summon.showHints)
    }

    @Test
    fun everyHeaderSurvivesARoundTrip() {
        listOf(
            SummonHeader.None,
            SummonHeader.Clock,
            SummonHeader.ClockAndDate,
            SummonHeader.Glance(GlanceWidgetKind.NEXT_EVENT),
            SummonHeader.HomeWidget(LauncherItemId("w")),
        ).forEach { header ->
            val settings = LauncherSettings(summon = SummonSettings(header = header))
            assertEquals(header, decodeLauncherSettings(encodeLauncherSettings(settings)).summon.header)
        }
    }

    @Test
    fun settingsSavedBeforeSummonDecodeWithItOffAndDefaults() {
        val old = JSONObject(encodeLauncherSettings(LauncherSettings()))
        old.remove("summon")
        old.getJSONObject("features").remove("summonMode")
        val decoded = decodeLauncherSettings(old.toString())
        assertFalse(decoded.features.summon)
        assertEquals(SummonSettings(), decoded.summon)
    }

    @Test
    fun unknownSlotsAreSkippedAndBadValuesFallBackOrClamp() {
        val json = JSONObject(encodeLauncherSettings(LauncherSettings(summon = custom)))
        val summon = json.getJSONObject("summon")
        summon.getJSONArray("slots").put(JSONObject().put("kind", "teleporter"))
        summon.getJSONArray("slots").put(JSONObject().put("kind", "glance").put("widget", "no-such-widget"))
        summon.put("slotCount", 99)
        summon.put("header", JSONObject().put("kind", "hologram"))
        summon.getJSONObject("timings").put("armMillis", 1)
        val decoded = decodeLauncherSettings(json.toString()).summon
        assertEquals(custom.slots, decoded.slots)
        assertEquals(8, decoded.slotCount)
        assertEquals(SummonHeader.DEFAULT, decoded.header)
        assertEquals(100, decoded.timings.armMillis)
    }

    @Test
    fun aBrokenSummonBlockFallsBackToDefaultsWithoutLosingTheRest() {
        val json = JSONObject(encodeLauncherSettings(LauncherSettings(features = FeatureSettings(summon = true))))
        json.put("summon", JSONObject().put("slots", "not an array"))
        val decoded = decodeLauncherSettings(json.toString())
        assertEquals(SummonSettings().slots, decoded.summon.slots)
        assertEquals(true, decoded.features.summon)
    }

    @Test
    fun settingsSavedBeforePositionsStillDecodeWithoutThemAndWithTheNewDefaults() {
        val saved =
            """
            {"summon":{"slotCount":6,"slots":[{"kind":"favourites"},{"kind":"most_used"}],"collections":[],
            "header":{"kind":"clock"},"showHints":true,"iconSizeDp":44,"keepGesture":"PUSH_THROUGH",
            "dockMode":"FLOATING","dockShown":true,
            "timings":{"armMillis":250,"previewMillis":350,"acceptMillis":450,"slideMillis":600}}}
            """.trimIndent()
        val decoded = decodeLauncherSettings(saved).summon
        assertNull(decoded.positions)
        assertEquals(listOf(SummonSlot.Favourites, SummonSlot.MostUsed), decoded.slots)
        assertEquals(250, decoded.timings.armMillis)
        assertEquals(SummonFeel.DEFAULT, decoded.feel)
        assertEquals(SummonAllAppsLayout.ALPHABET, decoded.allAppsLayout)
        assertEquals(SummonCategoryOrder.TITLE, decoded.categoryOrder)
        assertTrue(decoded.categoryRoots.isEmpty())
        assertEquals(SummonUsageRank.EMPTY, decoded.usageRank)
        assertFalse(decoded.coachShown)
        assertTrue(decoded.reach)
    }

    @Test
    fun theRingWithGapsTheShelfAllAppsFeelCategoriesAndUsageSurviveARoundTrip() {
        val ring =
            SummonPositions(
                positions =
                    listOf(
                        SummonSlot.App(mail),
                        null,
                        SummonSlot.Favourites,
                        null,
                        null,
                        SummonSlot.AllApps,
                        SummonSlot.Collection(SummonCollectionId("work")),
                        null,
                    ),
                shelf = listOf(SummonSlot.MostUsed, SummonSlot.App(maps)),
            )
        val settings =
            SummonSettings(collections = custom.collections)
                .withPositions(ring)
                .withFeel(SummonFeel(armMillis = 300, pushThroughDp = 72))
                .withAllAppsLayout(SummonAllAppsLayout.CATEGORIES)
                .withCategoryOrder(SummonCategoryOrder.MOST_USED)
                .withCategoryRoots(listOf(SummonCollectionId("work"), SummonCollectionId("tools")))
                .withCoachShown()
                .copy(reach = false, usageRank = SummonUsageRank(123_456L, mapOf(mail to 7, maps to 2)))
        val decoded = decodeLauncherSettings(encodeLauncherSettings(LauncherSettings(summon = settings))).summon
        assertEquals(settings, decoded)
        assertEquals(ring, decoded.positions)
    }

    @Test
    fun unknownEnumNamesFallBackToTheirDefaults() {
        val json = JSONObject(encodeLauncherSettings(LauncherSettings(summon = SummonSettings())))
        json.getJSONObject("summon")
            .put("allAppsLayout", "SPIRAL")
            .put("categoryOrder", "RANDOM")
        val decoded = decodeLauncherSettings(json.toString()).summon
        assertEquals(SummonAllAppsLayout.ALPHABET, decoded.allAppsLayout)
        assertEquals(SummonCategoryOrder.TITLE, decoded.categoryOrder)
    }
}
