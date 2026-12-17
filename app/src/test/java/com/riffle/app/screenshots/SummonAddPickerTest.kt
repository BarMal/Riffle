package com.riffle.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.riffle.app.launcher.summon.SummonAddChoices
import com.riffle.app.launcher.summon.SummonAddPickerContent
import com.riffle.app.launcher.summon.summonAddCandidates
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.summon.SummonLauncherAction
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The add picker's body: sections with icons, and the search narrowing them. It is shown outside its dialog, since a
 * text field in a dialog window never lets Compose go idle under Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonAddPickerTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val picked = mutableListOf<SummonSlot>()

    private fun app(name: String) =
        InstalledApp(AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main")), name)

    private val choices =
        SummonAddChoices(
            places = listOf(SummonSlot.Favourites, SummonSlot.MostUsed),
            glances = listOf(SummonSlot.Glance(GlanceWidgetKind.NEXT_EVENT)),
            apps = listOf(app("Mail"), app("Maps"), app("Music")),
            shortcuts = listOf(SummonSlot.Shortcut(SummonShortcut.Launcher(SummonLauncherAction.entries.first()))),
        )

    private fun show(query: String = "") {
        composeRule.setContent {
            ScreenshotBackdrop {
                var typed by remember { mutableStateOf(query) }
                Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.padding(24.dp)) {
                    Box(Modifier.padding(24.dp)) {
                        SummonAddPickerContent(
                            candidates = summonAddCandidates(choices) { slot -> labelOf(slot) },
                            query = typed,
                            canPair = true,
                            onQueryChange = { typed = it },
                            onMake = {},
                            onPick = { picked += it },
                        )
                    }
                }
            }
        }
    }

    private fun labelOf(slot: SummonSlot): String =
        when (slot) {
            is SummonSlot.App -> choices.apps.first { it.identity == slot.identity }.label
            SummonSlot.Favourites -> "Favourites"
            SummonSlot.MostUsed -> "Most used"
            is SummonSlot.Glance -> "Next event"
            else -> "Lock screen"
        }

    @Test
    fun thePickerListsSectionsWithTheirItems() {
        show()
        composeRule.onNodeWithText("Apps").assertExists()
        composeRule.onNodeWithText("Glances").assertExists()
        composeRule.onNodeWithText("Mail").assertExists()
        composeRule.captureScreen()
    }

    @Test
    fun typingNarrowsTheListAndAPickAddsTheSlot() {
        show()
        composeRule.onNode(hasSetTextAction()).performTextInput("ma")
        composeRule.onNodeWithText("Music").assertDoesNotExist()
        composeRule.onNodeWithText("Mail").assertExists()
        composeRule.captureScreen()
        composeRule.onNodeWithText("Maps").performClick()
        assertEquals(listOf<SummonSlot>(SummonSlot.App(app("Maps").identity)), picked)
    }
}
