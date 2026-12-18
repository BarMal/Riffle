package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherHapticEvent
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.AppShortcut
import com.riffle.core.domain.launcher.apps.AppShortcutId
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.summon.RingBounds
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonReachCard
import com.riffle.core.domain.launcher.summon.SummonReachCards
import com.riffle.core.domain.launcher.summon.SummonReachEffect
import com.riffle.core.domain.launcher.summon.SummonReachLevels
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonRingGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummonReachModelTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val mail = app("mail")
    private val compose = AppShortcut(AppShortcutId("compose"), mail, shortLabel = "Compose")
    private val composeEntry = SummonEntry.Action(mail, "Compose", LauncherShellAction.LaunchAppShortcut(compose))
    private val mailEntry = SummonEntry.App(mail, "Mail", actions = listOf(composeEntry))
    private val tools =
        SummonEntry.Folder(
            "tools",
            "Tools",
            List(9) { SummonEntry.App(app("t$it"), "Tool $it") },
        )
    private val glance = SummonEntry.Glance(GlanceWidgetKind.NOW_PLAYING, "Now playing")
    private val words = SummonReachWords(more = "More")

    private val model =
        SummonReachModel(
            listOf(mailEntry, null, tools, glance, null, null, null, null).map {
                it?.let {
                        entry ->
                    reachOf(entry, "Open")
                }
            },
        )

    @Test
    fun entriesAreFoundByThePathsTheReducerReports() {
        assertEquals("Mail", model.entryAt(listOf(0))?.label)
        // An app's first item opens it; its quick actions follow.
        assertEquals("Open", model.entryAt(listOf(0, 0))?.label)
        assertEquals("Compose", model.entryAt(listOf(0, 1))?.label)
        assertEquals("Tool 8", model.entryAt(listOf(2, 8))?.label)
        assertNull(model.entryAt(emptyList()))
        assertNull(model.entryAt(listOf(1)))
    }

    @Test
    fun aMoreStepIsSkippedAndAMoreItemHasNoEntry() {
        val more = SummonReachLevels.MORE_STEP
        assertEquals("Tool 8", model.entryAt(listOf(2, more, 8))?.label)
        assertNull(model.entryAt(listOf(2, more)))
    }

    @Test
    fun lettingGoRunsWhatTheNodeIs() {
        assertEquals(LauncherShellAction.LaunchApp(mail), model.actionAt(listOf(0)))
        assertEquals(LauncherShellAction.LaunchApp(mail), model.actionAt(listOf(0, 0)))
        assertEquals(LauncherShellAction.LaunchAppShortcut(compose), model.actionAt(listOf(0, 1)))
        assertEquals(LauncherShellAction.OpenStream, model.actionAt(listOf(3)))
        assertNull(model.actionAt(listOf(2)))
    }

    @Test
    fun aShortcutIsDrawnWithItsOwnIconAndAnAppWithItsOwn() {
        assertEquals("shortcut-icon:${mail.profile.id.value}/pkg.mail/compose", composeEntry.shortcutImage()?.key)
        assertNull(mailEntry.shortcutImage())
        // Open is the app itself, so it draws the app's icon.
        assertNull(model.entryAt(listOf(0, 0))?.shortcutImage())
        assertNull(glance.shortcutImage())
    }

    @Test
    fun theRingOpensOutGoingInAndClosesInGoingBackOrWhileResting() {
        val centre = RingPoint(100f, 100f)
        val item = RingPoint(200f, 100f)
        // Going in: the items start inside the ring and end in place.
        assertEquals(true, reachSpread(start = 0.45f, appear = 0f, rest = 0f) < 1f)
        assertEquals(1f, reachSpread(start = 0.45f, appear = 1f, rest = 0f), 0f)
        // Going back: they start beyond it.
        assertEquals(true, reachSpread(start = 1.4f, appear = 0f, rest = 0f) > 1f)
        // Resting in the hub closes the ring in.
        assertEquals(true, reachSpread(start = 1f, appear = 1f, rest = 1f) < 1f)
        assertEquals(RingPoint(150f, 100f), item.spreadFrom(centre, 0.5f))
        assertEquals(item, item.spreadFrom(centre, 1f))
    }

    @Test
    fun theAppsOnTheTopLevelAreListedOnceEach() {
        assertEquals(listOf("Mail"), model.topApps.map { it.label })
    }

    private fun open(
        path: List<Int> = emptyList(),
        entries: List<Int> = emptyList(),
        aim: Int? = null,
    ): SummonReachPhase.Open {
        val centre = RingPoint(500f, 1000f)
        val layout =
            SummonRingGeometry.layout(centre, 8, RingBounds(0f, 0f, 1000f, 2000f), 300f, 90f)
        return SummonReachPhase.Open(centre, path, entries, layout, centre, aim)
    }

    private fun readout(phase: SummonReachPhase.Open): SummonReadout? =
        summonReachReadout(SummonReachCards.of(phase, model.plan), phase.path, model, words)

    @Test
    fun nothingAimedAtTheTopShowsNoCard() {
        assertNull(readout(open()))
    }

    @Test
    fun anAimedAppShowsItsCardAtOnce() {
        val card = readout(open(aim = 0))
        assertEquals("Mail", card?.entry?.label)
        assertEquals(SummonReadoutHint.OPEN_OR_SLIDE, card?.hint)
    }

    @Test
    fun insideALevelWithNothingAimedTheCardNamesTheLevel() {
        val card = readout(open(listOf(2), listOf(2)))
        assertEquals("Tools", card?.entry?.label)
        assertEquals(SummonReadoutHint.IN_LEVEL, card?.hint)
    }

    @Test
    fun moreHasACardOfItsOwn() {
        // The ninth tool sits behind More, which is at position 5 of an ordered level entered through position 2.
        val more = readout(open(listOf(2), listOf(2), aim = 5))
        assertEquals("More", more?.entry?.label)
        assertEquals(SummonReachCard.Hidden, SummonReachCards.of(open(), model.plan))
    }

    @Test
    fun hapticsTickOnAimAndConfirmOnLaunch() {
        assertEquals(LauncherHapticEvent.DETENT, summonReachHapticFor(SummonReachEffect.Aimed(emptyList(), 0)))
        assertEquals(LauncherHapticEvent.BOUNDARY, summonReachHapticFor(SummonReachEffect.Entered(listOf(2))))
        assertEquals(LauncherHapticEvent.COMMIT, summonReachHapticFor(SummonReachEffect.Launch(listOf(0))))
        assertNull(summonReachHapticFor(SummonReachEffect.Cancelled))
    }
}
