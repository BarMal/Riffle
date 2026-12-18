package com.riffle.app.launcher.summon

import androidx.compose.foundation.shape.CircleShape
import com.riffle.app.launcher.LauncherHapticEvent
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.AppShortcut
import com.riffle.core.domain.launcher.apps.AppShortcutId
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.icons.IconShape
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
    fun aCollectionWearsTheSymbolOfTheCategoryItWasMadeFromOrIsNamedAfter() {
        assertEquals("game", summonCategoryKey("category-Game"))
        assertNull(summonCategoryKey("work"))
        // Every category the Library ranks, and the rest, has a symbol.
        val ranked = listOf("Social", "Productivity", "Audio", "Video", "Image", "Game", "News", "Maps", "other")
        ranked.forEach { assertEquals(true, summonCategorySymbol("category-$it", it) != null) }
        assertEquals(ranked.map(String::lowercase).toSet(), SUMMON_SYMBOL_CATEGORIES)
        // A collection of the user's own is the same thing: its name says what it is about.
        assertEquals("game", summonCategoryNamed("Games"))
        assertEquals("audio", summonCategoryNamed("My music"))
        assertNull(summonCategoryNamed("Gamekeeper"))
        val controller = summonCategorySymbol("category-Game", "Game")
        assertEquals(controller, summonCategorySymbol("c-17", "Games"))
        // A store category with no symbol of its own goes by its name too.
        assertEquals(controller, summonCategorySymbol("category-Arcade", "Games"))
        assertNull(summonCategorySymbol("c-18", "Banking"))
    }

    @Test
    fun theRingsDiscsFollowTheChosenIconShape() {
        assertEquals(CircleShape, summonDiscShape(IconShape.SYSTEM))
        IconShape.entries.filter { it != IconShape.SYSTEM }.forEach { shape ->
            assertEquals(true, summonDiscShape(shape) != CircleShape)
        }
    }

    @Test
    fun aLevelsItemsComeInRoundTheRingFromWhereTheThumbCameInAndCountDownTheOtherWay() {
        // Going in through position 2, going back out of position 5, and the ring's first opening.
        assertEquals(2, reachSweepFrom(before = emptyList(), now = listOf(2)))
        assertEquals(5, reachSweepFrom(before = listOf(2, 5), now = listOf(2)))
        assertEquals(0, reachSweepFrom(before = emptyList(), now = emptyList()))
        // Clockwise from 2: 2 first, 3 next, 1 last. Anticlockwise: 1 is next.
        assertEquals(listOf(0, 1, 7), listOf(2, 3, 1).map { reachTurn(it, from = 2, clockwise = true) })
        assertEquals(listOf(0, 7, 1), listOf(2, 3, 1).map { reachTurn(it, from = 2, clockwise = false) })
        val sweep = ReachSweep(from = 2, restFrom = 6, clockwise = true)
        // Part way in, the first is further in than the next, and the last has not started.
        assertEquals(true, reachShown(2, sweep, appear = 0.3f, rest = 0f) > reachShown(3, sweep, 0.3f, 0f))
        assertEquals(0f, reachShown(1, sweep, appear = 0.3f, rest = 0f), 0f)
        assertEquals(List(8) { 1f }, List(8) { reachShown(it, sweep, appear = 1f, rest = 0f) })
        // The countdown goes the other way round from where the thumb came from, and ends with nothing showing.
        assertEquals(true, reachShown(6, sweep, appear = 1f, rest = 0.3f) < reachShown(5, sweep, 1f, 0.3f))
        assertEquals(1f, reachShown(7, sweep, appear = 1f, rest = 0.3f), 0f)
        assertEquals(List(8) { 0f }, List(8) { reachShown(it, sweep, appear = 1f, rest = 1f) })
        assertEquals(1f, reachPop(1f), 0f)
        assertEquals(true, reachPop(0f) < 1f)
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
