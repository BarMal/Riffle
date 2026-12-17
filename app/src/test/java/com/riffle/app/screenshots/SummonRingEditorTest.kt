package com.riffle.app.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.summon.EditorTarget
import com.riffle.app.launcher.summon.SummonRingEditor
import com.riffle.app.launcher.summon.SummonRingEditorState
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
import com.riffle.core.domain.launcher.summon.SummonCollection
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonPositions
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Editing the ring in place: items swap, move and go to the shelf by taps (drags do the same), and Undo steps back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonRingEditorTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<LauncherShellAction>()

    private fun savedPositions(): SummonPositions {
        composeRule.waitForIdle()
        return (actions.last() as LauncherShellAction.SetSummonSettings).settings.ringPositions
    }

    @Test
    fun removingAPickedItemPutsItOnTheShelf() {
        show()
        composeRule.onNodeWithContentDescription("Mail, up").performClick()
        composeRule.onNodeWithContentDescription("Remove Mail").performClick()
        val saved = savedPositions()
        assertNull(saved.positions[0])
        assertEquals(listOf<SummonSlot>(SummonSlot.App(mail)), saved.shelf)
    }

    @Test
    fun tappingAnItemThenAnEmptyPositionMovesIt() {
        show()
        composeRule.onNodeWithContentDescription("Mail, up").performClick()
        composeRule.onNodeWithContentDescription("Empty, down").performClick()
        val saved = savedPositions()
        assertNull(saved.positions[0])
        assertEquals(SummonSlot.App(mail), saved.positions[4])
        assertEquals(SummonSlot.App(maps), saved.positions[1])
    }

    @Test
    fun tappingAnItemThenAnotherSwapsThem() {
        show()
        composeRule.onNodeWithContentDescription("Mail, up").performClick()
        composeRule.onNodeWithContentDescription("Maps, up and right").performClick()
        val saved = savedPositions()
        assertEquals(SummonSlot.App(maps), saved.positions[0])
        assertEquals(SummonSlot.App(mail), saved.positions[1])
    }

    @Test
    fun undoPutsTheRingBack() {
        show()
        composeRule.onNodeWithContentDescription("Mail, up").performClick()
        composeRule.onNodeWithContentDescription("Maps, up and right").performClick()
        composeRule.onAllNodesWithText("Undo").onFirst().performClick()
        assertEquals(summon.migratedToPositions().ringPositions, savedPositions())
    }

    /**
     * Checked on the editor's state, not the screen: the add dialog holds a text field, and a text field in a dialog
     * window never lets Compose go idle under Robolectric (see SummonShortcutDialogsTest).
     */
    @Test
    fun tappingAnEmptyPositionWithNothingPickedAsksToAddThere() {
        val state = SummonRingEditorState(summon.migratedToPositions().ringPositions, focus = null)
        state.tap(EditorTarget.Ring(EMPTY_POSITION))
        assertEquals(EMPTY_POSITION, state.adding)
    }

    @Test
    fun aPickedAppOffersChangeIcon() {
        show()
        composeRule.onNodeWithContentDescription("Mail, up").performClick()
        composeRule.onNodeWithText("Change icon").performClick()
        assertEquals(LauncherShellAction.OpenChangeIcon(mail, "Mail"), actions.single())
    }

    @Test
    fun aPickedCollectionOffersEditCollection() {
        show()
        composeRule.onNodeWithContentDescription("Travel, right").performClick()
        composeRule.onNodeWithText("Edit collection").assertExists()
    }

    @Test
    fun allAppsIsOnTheRingAndSpokenByName() {
        show()
        composeRule.onNodeWithContentDescription("All apps, down and left").assertExists()
    }

    @Test
    fun theEditorReads() {
        show()
        composeRule.captureScreen()
    }

    @Test
    fun anItemPickedUpReads() {
        show()
        composeRule.onNodeWithContentDescription("Mail, up").performClick()
        composeRule.captureScreen()
    }

    @Test
    fun openedOnAPositionItShowsThatItemPicked() {
        show(focus = 2)
        composeRule.onNodeWithText("Edit collection").assertExists()
        composeRule.captureScreen()
    }

    private fun show(
        settings: SummonSettings = summon,
        focus: Int? = null,
    ) {
        composeRule.setContent {
            ScreenshotBackdrop {
                SummonRingEditor(
                    summon = settings,
                    layout = layout,
                    installed = listOf(InstalledApp(mail, "Mail"), InstalledApp(maps, "Maps")),
                    appShortcuts = emptyMap(),
                    appIconLoader = SolidColorAppIconLoader(),
                    onAction = { actions += it },
                    onClose = {},
                    focus = focus,
                )
            }
        }
    }

    private companion object {
        const val EMPTY_POSITION = 4

        fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

        val mail = app("mail")
        val maps = app("maps")
        val travel = SummonCollectionId("travel")
        val travelSlot = SummonSlot.Collection(travel)
        val summon =
            SummonSettings(
                slots = listOf(SummonSlot.App(mail), SummonSlot.App(maps), travelSlot),
                collections = listOf(SummonCollection(travel, "Travel", listOf(SummonSlot.App(maps)))),
            )
        val layout =
            HomeLayout(
                viewMode = LauncherViewMode.STANDARD_APP_DRAWER,
                pages = listOf(LauncherPage(LauncherPageId("p0"), grid = GridDimensions(4, 5))),
                selectedPageId = LauncherPageId("p0"),
                dock = DockModel(capacity = 4, items = emptyList()),
            )
    }
}
