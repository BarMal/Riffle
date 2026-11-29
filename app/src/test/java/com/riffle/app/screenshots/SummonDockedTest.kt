package com.riffle.app.screenshots

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.riffle.app.launcher.HOME_DOCK_PULL_TEST_TAG
import com.riffle.app.launcher.HomeDestination
import com.riffle.core.domain.launcher.home.DockPosition
import com.riffle.core.domain.launcher.summon.SummonDockMode
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Summon with the Dock docked: the Dock on the edge its settings give it, and Summon laid out clear of it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonDockedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val summonSurface = "Home. Hold anywhere and aim to open an app; tap for the menu."

    @Test
    fun dockedAtTheBottomSummonEndsAboveTheDock() {
        show(DockPosition.BOTTOM, SummonDockMode.DOCKED)
        val dock = composeRule.onNodeWithTag(HOME_DOCK_PULL_TEST_TAG).assertIsDisplayed().getBoundsInRoot()
        val summon = composeRule.onNodeWithContentDescription(summonSurface).getBoundsInRoot()
        assertTrue("Summon ends at ${summon.bottom}, the Dock starts at ${dock.top}", summon.bottom <= dock.top)
        composeRule.captureScreen()
    }

    @Test
    fun dockedOnTheLeftSummonStartsBesideTheDock() {
        show(DockPosition.LEFT, SummonDockMode.DOCKED)
        val dock = composeRule.onNodeWithTag(HOME_DOCK_PULL_TEST_TAG).assertIsDisplayed().getBoundsInRoot()
        val summon = composeRule.onNodeWithContentDescription(summonSurface).getBoundsInRoot()
        assertTrue("Summon starts at ${summon.left}, the Dock ends at ${dock.right}", summon.left >= dock.right)
        composeRule.captureScreen()
    }

    @Test
    fun hiddenOrFloatingThereIsNoDock() {
        show(DockPosition.BOTTOM, SummonDockMode.DOCKED, shown = false)
        composeRule.onNodeWithTag(HOME_DOCK_PULL_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun floatingThereIsNoDock() {
        show(DockPosition.BOTTOM, SummonDockMode.FLOATING)
        composeRule.onNodeWithTag(HOME_DOCK_PULL_TEST_TAG).assertDoesNotExist()
    }

    private fun show(
        edge: DockPosition,
        mode: SummonDockMode,
        shown: Boolean = true,
    ) {
        val home = ScreenshotFixtures.homeState(dockPosition = edge)
        val state =
            home.copy(
                launcherSettings =
                    home.launcherSettings.copy(
                        features = home.launcherSettings.features.copy(summon = true),
                        summon =
                            SummonSettings(
                                slots = listOf(SummonSlot.Favourites),
                                dockMode = mode,
                                dockShown = shown,
                            ),
                    ),
            )
        composeRule.setContent {
            ScreenshotBackdrop {
                HomeDestination(state = state, appIconLoader = SolidColorAppIconLoader(), onAction = {})
            }
        }
        composeRule.waitForIdle()
    }
}
