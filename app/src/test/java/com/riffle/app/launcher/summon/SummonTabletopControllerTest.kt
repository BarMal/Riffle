package com.riffle.app.launcher.summon

import androidx.compose.ui.geometry.Offset
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.NoopLauncherHaptics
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
import com.riffle.core.domain.launcher.summon.RingBounds
import com.riffle.core.domain.launcher.summon.RingPoint
import com.riffle.core.domain.launcher.summon.SummonEvent
import com.riffle.core.domain.launcher.summon.SummonGestureConfig
import com.riffle.core.domain.launcher.summon.SummonPhase
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.SummonTimings
import org.junit.Assert.assertEquals
import org.junit.Test

/** Half-folded, a hold above the fold opens the ring in the lower half, and the finger aims by how it moves. */
class SummonTabletopControllerTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val actions = mutableListOf<LauncherShellAction>()
    private val maps = app("maps")
    private val model =
        SummonRingModel.from(
            settings = SummonSettings(slots = listOf(SummonSlot.App(maps), SummonSlot.App(app("mail")))),
            layout =
                HomeLayout(
                    viewMode = LauncherViewMode.STANDARD_APP_DRAWER,
                    pages = listOf(LauncherPage(LauncherPageId("p"), grid = GridDimensions(4, 5))),
                    selectedPageId = LauncherPageId("p"),
                    dock = DockModel(capacity = 4),
                ),
            installed = listOf("maps", "mail").map { InstalledApp(app(it), it) },
            glanceLabel = { "" },
            favouritesLabel = "Favourites",
        )

    private fun controller(foldBottom: Float?) =
        SummonController(
            haptics = { NoopLauncherHaptics },
            onAction = { { actions += it } },
            model = { model },
            config = {
                SummonGestureConfig(
                    timings = SummonTimings(),
                    bounds = RingBounds(40f, 1040f, 1040f, 1960f),
                    radius = 300f,
                    clearance = 90f,
                    deadZone = 80f,
                    pushThrough = 130f,
                    touchSlop = 24f,
                    foldBottom = foldBottom,
                )
            },
        )

    private fun SummonController.holdAt(position: Offset) {
        press(position, atMillis = 1_000)
        dispatch(SummonEvent.Tick(1_000 + SummonTimings().armMillis.toLong()))
    }

    @Test
    fun aHoldAboveTheFoldOpensTheRingInTheMiddleOfTheLowerHalf() {
        val controller = controller(foldBottom = 1000f)
        controller.holdAt(Offset(540f, 400f))
        assertEquals(RingPoint(540f, 1500f), (controller.phase as SummonPhase.Open).layout.centre)
    }

    @Test
    fun theFingerAimsByHowFarItMovesFromWhereItPressed() {
        val controller = controller(foldBottom = 1000f)
        controller.holdAt(Offset(540f, 400f))
        controller.move(Offset(540f, 150f), atMillis = 1_300)
        assertEquals(0, (controller.phase as SummonPhase.Open).aim)
        controller.dispatch(SummonEvent.Up(1_400))
        assertEquals(listOf<LauncherShellAction>(LauncherShellAction.LaunchApp(maps)), actions)
    }

    @Test
    fun aFlatScreenOpensTheRingUnderTheFinger() {
        val controller = controller(foldBottom = null)
        controller.holdAt(Offset(540f, 1500f))
        assertEquals(RingPoint(540f, 1500f), (controller.phase as SummonPhase.Open).layout.centre)
    }
}
