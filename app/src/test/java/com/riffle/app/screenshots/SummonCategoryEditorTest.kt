package com.riffle.app.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.riffle.app.launcher.SummonAllAppsSettings
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.summon.SummonAllAppsLayout
import com.riffle.core.domain.launcher.summon.SummonCollection
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.collection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings > Summon > All apps: the layout choice on Alphabet, Categories with one category open (a category inside
 * it, apps behind More), and an app picked for a move with the ring of places showing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonCategoryEditorTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun identity(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private fun slot(name: String) = SummonSlot.App(identity(name))

    private val media =
        listOf("Camera", "Gallery", "Music", "Photos", "Podcasts", "Radio", "Recorder", "Video")
    private val games = listOf("Chess", "Crossword", "Puzzle")
    private val talk = listOf("Mail", "Messages", "Phone")
    private val installed = (media + games + talk + "Clock").map { InstalledApp(identity(it), it) }

    private val mediaId = SummonCollectionId("media")
    private val gamesId = SummonCollectionId("games")
    private val talkId = SummonCollectionId("talk")

    private val categories =
        SummonSettings(
            allAppsLayout = SummonAllAppsLayout.CATEGORIES,
            categoryRoots = listOf(talkId, mediaId),
            collections =
                listOf(
                    SummonCollection(talkId, "Talk", talk.map(::slot)),
                    SummonCollection(
                        mediaId,
                        "Media",
                        media.map(::slot) + SummonSlot.Collection(gamesId),
                    ),
                    SummonCollection(gamesId, "Games", games.map(::slot)),
                ),
        )

    private var settings by mutableStateOf(SummonSettings())

    private fun show(initial: SummonSettings) {
        settings = initial
        composeRule.setContent {
            ScreenshotBackdrop {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    SummonAllAppsSettings(settings, installed, { settings = it })
                }
            }
        }
    }

    @Test
    fun theLayoutChoiceOnAlphabetHasNoCategoryEditor() {
        show(SummonSettings())
        composeRule.onNodeWithText("Alphabet").assertExists()
        composeRule.onNodeWithText("Talk").assertDoesNotExist()
        composeRule.captureScreen()
    }

    @Test
    fun categoriesWithOneOpenShowNestedChipsAndMore() {
        show(categories)
        composeRule.onNodeWithText("Media").performClick()
        composeRule.onNodeWithText("Games · 3").performClick()
        composeRule.onNodeWithText("Inside Games", substring = true).assertExists()
        composeRule.captureScreen()
    }

    @Test
    fun anAppPickedForAMoveShowsTheRing() {
        show(categories)
        composeRule.onNodeWithText("Media").performClick()
        composeRule.onNodeWithText("Camera").performClick()
        composeRule.onNodeWithContentDescription("Move to Talk").assertExists()
        composeRule.captureScreen()
    }

    @Test
    fun movingToACategoryWithOthersInsideAsksWhichThenUndoIsOffered() {
        show(categories)
        composeRule.onNodeWithText("Media").performClick()
        composeRule.onNodeWithText("Camera").performClick()
        composeRule.onNodeWithContentDescription("Move to Media").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Move to Games").performScrollTo().performClick()
        assertEquals(slot("Camera"), settings.collection(gamesId)?.items?.last())
        composeRule.onNodeWithText("Undo").performClick()
        assertEquals(categories, settings)
    }
}
