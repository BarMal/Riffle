package com.riffle.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.summon.SummonCoachCard
import com.riffle.app.launcher.summon.SummonEntry
import com.riffle.app.launcher.summon.SummonFold
import com.riffle.app.launcher.summon.SummonReachHeaderSlot
import com.riffle.app.launcher.summon.SummonReachModel
import com.riffle.app.launcher.summon.SummonReachRing
import com.riffle.app.launcher.summon.SummonReachWords
import com.riffle.app.launcher.summon.SummonReadoutArea
import com.riffle.app.launcher.summon.SummonReadoutCard
import com.riffle.app.launcher.summon.SummonRingLook
import com.riffle.app.launcher.summon.reachOf
import com.riffle.app.launcher.summon.summonHeaderSpot
import com.riffle.app.launcher.summon.summonReachReadout
import com.riffle.app.launcher.summon.summonReadoutPlacement
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.summon.RingBounds
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonCoachStep
import com.riffle.core.domain.launcher.summon.SummonReachCards
import com.riffle.core.domain.launcher.summon.SummonReachPhase
import com.riffle.core.domain.launcher.summon.SummonRingGeometry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.cos
import kotlin.math.sin

/**
 * The reach-through Summon ring over the stand-in wallpaper: open at the top with nothing aimed, an app aimed with
 * its outer ring and Edit under the thumb, inside a category and inside an app, the header moved clear of
 * a high ring, and the first-run coach.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [ScreenshotDevices.SDK], qualifiers = ScreenshotDevices.COMPACT_PHONE)
class SummonReachScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theRingOpenAtTheTopWithNothingAimedShowsEightPlacesAndNoCard() {
        composeRule.setContent { ScreenshotBackdrop { OpenReach { centre, _ -> spec(centre) } } }
        composeRule.captureScreen()
    }

    @Test
    fun anAppAimedShowsItsOuterRingWithEditUnderTheThumb() {
        composeRule.setContent {
            ScreenshotBackdrop {
                OpenReach { centre, outer ->
                    val finger = onOuterRing(centre, outer, position = 0, offset = -1)
                    spec(centre, aim = 0, outer = true, chip = -1, finger = finger)
                }
            }
        }
        composeRule.captureScreen()
    }

    @Test
    fun anAppAimedBeforeTheThumbIsOutOnTheOuterRingKeepsTheChipsDim() {
        composeRule.setContent {
            ScreenshotBackdrop {
                OpenReach { centre, _ -> spec(centre, aim = 0, finger = RingPoint(centre.x, centre.y - 150f)) }
            }
        }
        composeRule.captureScreen()
    }

    @Test
    fun insideACategoryTheHubIsDrawn() {
        composeRule.setContent {
            ScreenshotBackdrop { OpenReach { centre, _ -> spec(centre, path = listOf(2), entries = listOf(2)) } }
        }
        composeRule.captureScreen()
    }

    @Test
    fun insideAnAppItsFirstItemOpensItAndItsActionsFanOut() {
        composeRule.setContent {
            ScreenshotBackdrop {
                OpenReach { centre, _ -> spec(centre, path = listOf(0), entries = listOf(0), aim = 0) }
            }
        }
        composeRule.captureScreen()
    }

    @Test
    fun theCoachShowsItsFirstStepAtTheBottomOfHome() {
        composeRule.setContent {
            ScreenshotBackdrop {
                SummonCoachCard(step = SummonCoachStep.HOLD, reducedMotion = true, onNext = {}, onDismiss = {})
            }
        }
        composeRule.captureScreen()
    }

    @Test
    fun aHighRingMovesTheHeaderClearOfItToTheBottom() {
        composeRule.setContent {
            ScreenshotBackdrop { OpenReach(centreY = 0.3f, header = true) { centre, _ -> spec(centre) } }
        }
        composeRule.captureScreen()
    }

    @Test
    fun aLowRingLeavesTheHeaderAtTheTop() {
        composeRule.setContent {
            ScreenshotBackdrop { OpenReach(header = true) { centre, _ -> spec(centre) } }
        }
        composeRule.captureScreen()
    }

    private fun spec(
        centre: RingPoint,
        path: List<Int> = emptyList(),
        entries: List<Int> = emptyList(),
        aim: Int? = null,
        outer: Boolean = false,
        chip: Int? = null,
        finger: RingPoint = centre,
    ) = PhaseSpec(path, entries, aim, outer, chip, finger)

    private class PhaseSpec(
        val path: List<Int>,
        val entries: List<Int>,
        val aim: Int?,
        val outer: Boolean,
        val chip: Int?,
        val finger: RingPoint,
    )

    private fun onOuterRing(
        centre: RingPoint,
        outerRadius: Float,
        position: Int,
        offset: Int,
    ): RingPoint {
        val radians = Math.toRadians((-90.0 + 45.0 * position) + 20.0 * offset)
        return RingPoint(
            centre.x + (outerRadius * cos(radians)).toFloat(),
            centre.y + (outerRadius * sin(radians)).toFloat(),
        )
    }

    @Composable
    private fun OpenReach(
        centreY: Float = 0.62f,
        header: Boolean = false,
        specOf: (RingPoint, Float) -> PhaseSpec,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val width = with(density) { maxWidth.toPx() }
            val height = with(density) { maxHeight.toPx() }
            val radius = with(density) { 108.dp.toPx() }
            val outerRadius = radius + with(density) { 64.dp.toPx() }
            val half = with(density) { 28.dp.toPx() }
            val centre = RingPoint(width * 0.5f, height * centreY)
            val ring =
                SummonRingGeometry.layout(
                    centre = centre,
                    count = 8,
                    bounds = RingBounds(half, half, width - half, height - half),
                    radius = radius,
                    clearance = with(density) { 34.dp.toPx() },
                )
            val shape = specOf(centre, outerRadius)
            val phase =
                SummonReachPhase.Open(
                    centre = centre,
                    path = shape.path,
                    entryPositions = shape.entries,
                    layout = ring,
                    finger = shape.finger,
                    aim = shape.aim,
                    outer = shape.outer,
                    chip = shape.chip,
                    leftCentre = shape.aim != null,
                )
            Box(Modifier.fillMaxSize()) {
                if (header) {
                    val placement = summonReadoutPlacement(centre, height, SummonFold.None, density.density)
                    SummonReachHeaderSlot(summonHeaderSpot(placement), millis = 0, insets = PaddingValues(0.dp)) {
                        Text("12:45", style = MaterialTheme.typography.displayLarge, color = Color.White)
                    }
                }
                SummonReachRing(
                    phase = phase,
                    model = model,
                    appIconLoader = SolidColorAppIconLoader(),
                    look = SummonRingLook(iconSize = 44.dp, reducedMotion = true),
                    outerRadius = outerRadius,
                )
                val card = SummonReachCards.of(phase, model.plan)
                val placement = summonReadoutPlacement(centre, height, SummonFold.None, density.density)
                summonReachReadout(card, phase.path, model, words)?.let { readout ->
                    SummonReadoutCard(
                        readout = readout,
                        area = SummonReadoutArea(placement),
                        live = false,
                        showHint = true,
                        appIconLoader = SolidColorAppIconLoader(),
                        insets = PaddingValues(0.dp),
                    )
                }
            }
        }
    }

    private companion object {
        fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

        fun entryApp(
            name: String,
            vararg actions: String,
        ) = SummonEntry.App(
            identity = app(name),
            label = name.replaceFirstChar(Char::uppercase),
            actions = actions.map { SummonEntry.Action(app(name), it, LauncherShellAction.OpenAppInfo(app(name))) },
        )

        val words = SummonReachWords(more = "More")

        val tools =
            SummonEntry.Folder(
                id = "tools",
                label = "Tools",
                items =
                    listOf("clock", "files", "notes", "wallet", "scanner", "recorder", "compass", "level", "ruler")
                        .map { entryApp(it) },
            )

        val allApps = SummonEntry.Folder(id = "all-apps", label = "All apps", items = emptyList())

        val model =
            SummonReachModel(
                listOf(
                    entryApp("maps", "Directions", "Save place", "Share location", "Offline maps"),
                    entryApp("mail", "Compose"),
                    tools,
                    SummonEntry.Glance(GlanceWidgetKind.NOW_PLAYING, "Now playing"),
                    null,
                    entryApp("camera"),
                    allApps,
                    entryApp("phone"),
                ).map { it?.let { entry -> reachOf(entry, "Open") } },
            )
    }
}
