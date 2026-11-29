package com.riffle.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.riffle.app.launcher.summon.SummonDirectionsDraft
import com.riffle.app.launcher.summon.SummonDirectionsForm
import com.riffle.app.launcher.summon.SummonLinkForm
import com.riffle.app.launcher.summon.SummonPairPicker
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.GeoPoint
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The forms that make directions and links for the ring: the address lookup and what is saved. They are shown here
 * outside their dialog, since a text field in a dialog window never lets Compose go idle under Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonShortcutDialogsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val saved = mutableListOf<SummonShortcut.Directions>()

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    @Test
    fun aLinkIsSavedWithItsNameTrimmed() {
        val links = mutableListOf<SummonShortcut.Link>()
        composeRule.setContent { SummonLinkForm(SummonShortcut.Link("", ""), onSave = { links += it }) }
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        field("Name on the ring").performTextInput(" Timer ")
        field("Link or app URI").performTextInput("clock://timer")
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(listOf(SummonShortcut.Link("Timer", "clock://timer")), links)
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

    @Test
    fun aPairIsTheAppOnTheLeftThenADifferentAppBesideIt() {
        val pairs = mutableListOf<SummonShortcut.Pair>()
        val mail = AppIdentity(AppPackageName("pkg.mail"), AppActivityName("pkg.mail.Main"))
        val maps = AppIdentity(AppPackageName("pkg.maps"), AppActivityName("pkg.maps.Main"))
        composeRule.setContent {
            SummonPairPicker(listOf(InstalledApp(mail, "Mail"), InstalledApp(maps, "Maps")), { pairs += it }) {}
        }
        composeRule.onNodeWithText("Maps").performClick()
        composeRule.onNodeWithText("Choose the app on the right, beside Maps").assertExists()
        composeRule.onNodeWithText("Back").performClick()
        composeRule.onNodeWithText("Mail").performClick()
        composeRule.onNodeWithText("Mail").assertDoesNotExist()
        composeRule.onNodeWithText("Maps").performClick()
        assertEquals(listOf(SummonShortcut.Pair(mail, maps)), pairs)
    }

    private fun showDirections(found: GeoPoint?) {
        composeRule.setContent {
            ScreenshotBackdrop {
                // The dialog's surface, which the form sits on in the app.
                Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.padding(24.dp)) {
                    Box(Modifier.padding(24.dp)) {
                        SummonDirectionsForm(
                            initial = SummonDirectionsDraft.new("Home"),
                            onSave = { saved += it },
                            geocoder = { found },
                        )
                    }
                }
            }
        }
    }
}
