package com.riffle.app.screenshots

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.riffle.app.launcher.SummonAddDialog
import com.riffle.app.launcher.summon.SummonAddChoices
import com.riffle.app.launcher.summon.SummonDirectionsDialog
import com.riffle.app.launcher.summon.SummonDirectionsDraft
import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Making directions and links for the ring: the add picker's forms, the address lookup and what is saved. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonShortcutDialogsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val added = mutableListOf<SummonSlot>()
    private val saved = mutableListOf<SummonShortcut.Directions>()

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    @Test
    fun aLinkIsMadeInTheAddPicker() {
        composeRule.setContent {
            SummonAddDialog("Add", SummonAddChoices(emptyList(), emptyList(), emptyList()), { "" }, { added += it }) {}
        }
        composeRule.onNodeWithText("Link…").performClick()
        field("Name on the ring").performTextInput("Timer")
        field("Link or app URI").performTextInput("clock://timer")
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(listOf(SummonSlot.Shortcut(SummonShortcut.Link("Timer", "clock://timer"))), added)
    }

    @Test
    fun savingDirectionsLooksTheAddressUp() {
        showDirections(found = GeoPoint(51.5, -0.12))
        field("Address").performTextInput("1 High St")
        composeRule.onNodeWithText("Citymapper").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf(
                SummonShortcut.Directions(
                    "Home",
                    "1 High St",
                    GeoPoint(51.5, -0.12),
                    DirectionsApp.CITYMAPPER,
                    TravelMode.DRIVE,
                ),
            ),
            saved,
        )
    }

    @Test
    fun citymapperAsksForCoordinatesWhenTheAddressIsNotFound() {
        showDirections(found = null)
        field("Address").performTextInput("Nowhere")
        composeRule.onNodeWithText("Citymapper").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertTrue(saved.isEmpty())
        composeRule.onNodeWithText("Citymapper needs coordinates", substring = true).assertExists()
        field("Coordinates (optional)").performTextInput("51.5, -0.12")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals(GeoPoint(51.5, -0.12), saved.single().point)
    }

    @Test
    fun googleMapsOffersTravelModesAndTheFormReads() {
        showDirections(found = null)
        field("Name on the ring").performTextClearance()
        field("Name on the ring").performTextInput("Gym")
        field("Address").performTextInput("2 Low Rd")
        composeRule.onNodeWithText("Walk").performClick()
        composeRule.captureScreen()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals(TravelMode.WALK, saved.single().mode)
        assertEquals("Gym", saved.single().name)
    }

    private fun showDirections(found: GeoPoint?) {
        composeRule.setContent {
            ScreenshotBackdrop {
                SummonDirectionsDialog(
                    initial = SummonDirectionsDraft.new("Home"),
                    onSave = { saved += it },
                    onDismiss = {},
                    geocoder = { found },
                )
            }
        }
    }
}
