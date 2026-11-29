package com.riffle.app.launcher

import com.riffle.core.domain.launcher.summon.SummonLaunch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonLinkLauncherTest {
    private val launch = SummonLaunch("google.navigation:q=Home", "com.google.android.apps.maps", "https://maps/home")

    @Test
    fun theLinkOpensInItsAppWhenThatAppTakesIt() {
        val tried = mutableListOf<SummonLinkTarget>()
        assertTrue(
            openSummonLink(launch) {
                tried += it
                true
            },
        )
        assertEquals(listOf(SummonLinkTarget("google.navigation:q=Home", "com.google.android.apps.maps")), tried)
    }

    @Test
    fun withoutThatAppTheFallbackOpensInAnything() {
        val tried = mutableListOf<SummonLinkTarget>()
        assertTrue(
            openSummonLink(launch) {
                tried += it
                it.packageName == null
            },
        )
        assertEquals(SummonLinkTarget("https://maps/home", null), tried.last())
    }

    @Test
    fun aLinkNothingOpensSaysSo() {
        assertFalse(openSummonLink(SummonLaunch("nope://x", null, null)) { false })
    }
}
