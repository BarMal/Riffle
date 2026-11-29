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
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonEvent
import com.riffle.core.domain.launcher.summon.SummonGestureConfig
import com.riffle.core.domain.launcher.summon.SummonPhase
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.SummonTimings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonDropControllerTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private val actions = mutableListOf<LauncherShellAction>()
    private val model =
        SummonRingModel.from(
            settings = SummonSettings(slots = listOf(SummonSlot.App(app("maps")), SummonSlot.App(app("mail")))),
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
    private val controller =
        SummonController(
            haptics = { NoopLauncherHaptics },
            onAction = { { actions += it } },
            model = { model },
            config = {
                SummonGestureConfig(
                    timings = SummonTimings(),
                    bounds = RingBounds(40f, 100f, 1040f, 2200f),
                    radius = 300f,
                    clearance = 90f,
                    deadZone = 80f,
                    pushThrough = 130f,
                    touchSlop = 24f,
                )
            },
        )

    @Test
    fun carryingAnAppOpensTheRingAndLettingGoOnAnItemPutsItThereWithoutLaunchingAnything() {
        val chat = app("chat")
        controller.startDrop(chat, Offset(540f, 1100f), now = 1_000)
        assertTrue(controller.phase is SummonPhase.Open)
        controller.dispatch(SummonEvent.Move(RingPoint(540f, 900f), atMillis = 1_050))
        controller.finishDrop(add = true)
        assertEquals(
            listOf<LauncherShellAction>(LauncherShellAction.AddAppToSummon(chat, SummonDestination.Ring, 0)),
            actions,
        )
        assertEquals(SummonPhase.Idle, controller.phase)
        assertNull(controller.dropping)
    }
}
