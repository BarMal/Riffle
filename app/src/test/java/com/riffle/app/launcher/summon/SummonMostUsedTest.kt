package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.apps.RecentAppUsage
import com.riffle.core.domain.launcher.home.DockModel
import com.riffle.core.domain.launcher.home.GridDimensions
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.home.LauncherPage
import com.riffle.core.domain.launcher.home.LauncherPageId
import com.riffle.core.domain.launcher.home.LauncherViewMode
import com.riffle.core.domain.launcher.summon.SummonEffect
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.SummonSlotRole
import org.junit.Assert.assertEquals
import org.junit.Test

class SummonMostUsedTest {
    private fun app(name: String) = AppIdentity(AppPackageName("pkg.$name"), AppActivityName("pkg.$name.Main"))

    private fun usage(
        name: String,
        minutes: Long,
    ) = RecentAppUsage(AppPackageName("pkg.$name"), lastUsedAtMillis = 0L, foregroundMillis = minutes * 60_000)

    private val names = listOf("riffle", "maps", "mail", "music", "notes", "camera", "chat", "bank", "files", "idle")
    private val installed = names.map { InstalledApp(app(it), it) }

    @Test
    fun theMostUsedAreTheTopSevenByTimeInTheForegroundLeavingRiffleAndUnusedAppsOut() {
        val usages =
            listOf(
                usage("riffle", 999),
                usage("maps", 40),
                usage("mail", 90),
                usage("music", 10),
                usage("notes", 5),
                usage("camera", 3),
                usage("chat", 60),
                usage("bank", 2),
                usage("files", 1),
                usage("idle", 0),
                usage("uninstalled", 500),
            )
        assertEquals(
            listOf("mail", "chat", "maps", "music", "notes", "camera", "bank").map(::app),
            summonMostUsedApps(usages, installed, ownPackage = AppPackageName("pkg.riffle")),
        )
    }

    private fun model(mostUsed: SummonMostUsed) =
        SummonRingModel.from(
            settings = SummonSettings(slots = listOf(SummonSlot.MostUsed)),
            layout =
                HomeLayout(
                    viewMode = LauncherViewMode.STANDARD_APP_DRAWER,
                    pages = listOf(LauncherPage(LauncherPageId("p"), grid = GridDimensions(4, 5))),
                    selectedPageId = LauncherPageId("p"),
                    dock = DockModel(capacity = 4),
                ),
            installed = installed,
            glanceLabel = { "" },
            favouritesLabel = "Favourites",
            extras = SummonRingExtras(mostUsed = mostUsed),
        )

    @Test
    fun withUsageAccessMostUsedOpensToItsApps() {
        val ring = model(SummonMostUsed("Most used", hasAccess = true, apps = listOf(app("mail"), app("maps"))))
        assertEquals(SummonSlotRole.FOLDER, ring.roles(emptyList()).single())
        assertEquals(listOf("mail", "maps"), ring.level(listOf(0)).map { it.label })
    }

    @Test
    fun withoutUsageAccessLettingGoAsksForIt() {
        val ring = model(SummonMostUsed("Most used", hasAccess = false))
        assertEquals(SummonSlotRole.APP, ring.roles(emptyList()).single())
        assertEquals(
            LauncherShellAction.RequestUsageAccess,
            summonActionFor(SummonEffect.Launch(emptyList(), 0), ring),
        )
    }
}
