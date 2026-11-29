package com.riffle.app.screenshots

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.summon.SummonRingEditor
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
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Editing the ring in place: removing an item saves the ring without it, collections open, apps open Change icon. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonRingEditorTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<LauncherShellAction>()

    @Test
    fun removingAnItemSavesTheRingWithoutIt() {
        show()
        composeRule.onNodeWithContentDescription("Remove Mail").performClick()
        assertEquals(
            LauncherShellAction.SetSummonSettings(summon.copy(slots = listOf(SummonSlot.App(maps), travelSlot))),
            actions.single(),
        )
    }

    @Test
    fun aCollectionOpensAndItsItemsCanBeRemoved() {
        show()
        composeRule.onNodeWithText("Travel").performClick()
        composeRule.onNodeWithText("Ring › Travel").assertExists()
        composeRule.onNodeWithContentDescription("Remove Maps").performClick()
        val saved = actions.single() as LauncherShellAction.SetSummonSettings
        assertEquals(emptyList<SummonSlot>(), saved.settings.collections.single().items)
        assertEquals(summon.slots, saved.settings.slots)
    }

    @Test
    fun tappingAnAppOpensItsChangeIconSheet() {
        show()
        composeRule.onNodeWithText("Mail").performClick()
        assertEquals(LauncherShellAction.OpenChangeIcon(mail, "Mail"), actions.single())
    }

    @Test
    fun aLinkIsEditedWhereItStands() {
        show(summon.copy(slots = summon.slots + link))
        composeRule.onNodeWithText("Docs").performClick()
        val name = composeRule.onNode(hasSetTextAction() and hasText("Name on the ring"))
        name.performTextClearance()
        name.performTextInput("Team Docs")
        composeRule.onNodeWithText("Save").performClick()
        val saved = actions.single() as LauncherShellAction.SetSummonSettings
        assertEquals(SummonSlot.Shortcut(SummonShortcut.Link("Team Docs", "https://docs")), saved.settings.slots.last())
        assertEquals(summon.slots, saved.settings.slots.dropLast(1))
    }

    @Test
    fun theEditorReads() {
        show()
        composeRule.captureScreen()
    }

    @Test
    fun insideACollectionItsPathAndButtonsRead() {
        show()
        composeRule.onNodeWithText("Travel").performClick()
        composeRule.captureScreen()
    }

    private fun show(settings: SummonSettings = summon) {
        composeRule.setContent {
            ScreenshotBackdrop {
                SummonRingEditor(
                    summon = settings,
                    layout = layout,
                    installed = listOf(InstalledApp(mail, "Mail"), InstalledApp(maps, "Maps")),
                    appIconLoader = SolidColorAppIconLoader(),
                    onAction = { actions += it },
                    onClose = {},
                )
            }
        }
    }

    private companion object {
        fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

        val mail = app("mail")
        val maps = app("maps")
        val travel = SummonCollectionId("travel")
        val travelSlot = SummonSlot.Collection(travel)
        val link = SummonSlot.Shortcut(SummonShortcut.Link("Docs", "https://docs"))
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
