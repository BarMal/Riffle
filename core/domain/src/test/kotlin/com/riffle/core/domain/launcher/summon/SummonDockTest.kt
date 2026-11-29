package com.riffle.core.domain.launcher.summon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonDockTest {
    @Test
    fun theDockFloatsByTheThumbUnlessItIsDocked() {
        assertEquals(SummonDockMode.FLOATING, SummonSettings().dockMode)
        assertFalse(SummonSettings().showsDock)
    }

    @Test
    fun dockedTheDockShowsUntilItIsHidden() {
        val docked = SummonSettings(dockMode = SummonDockMode.DOCKED)
        assertTrue(docked.showsDock)
        assertFalse(docked.withDockToggled().showsDock)
        assertTrue(docked.withDockToggled().withDockToggled().showsDock)
    }

    @Test
    fun hidingTheDockIsRememberedWhileItFloats() {
        val hidden = SummonSettings(dockMode = SummonDockMode.DOCKED).withDockToggled()
        val floating = hidden.copy(dockMode = SummonDockMode.FLOATING)
        assertFalse(floating.showsDock)
        assertFalse(floating.copy(dockMode = SummonDockMode.DOCKED).showsDock)
    }
}
