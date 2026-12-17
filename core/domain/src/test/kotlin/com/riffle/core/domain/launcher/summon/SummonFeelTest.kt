package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SummonFeelTest {
    @Test
    fun presetsHaveTheDocumentedValues() {
        assertEquals(150 to 44, SummonFeelPreset.QUICK.let { it.armMillis to it.pushThroughDp })
        assertEquals(200 to 56, SummonFeelPreset.STANDARD.let { it.armMillis to it.pushThroughDp })
        assertEquals(300 to 72, SummonFeelPreset.CAREFUL.let { it.armMillis to it.pushThroughDp })
    }

    @Test
    fun theDefaultIsStandard() {
        assertEquals(SummonFeelPreset.STANDARD, SummonFeel.DEFAULT.preset)
    }

    @Test
    fun everyPresetRoundTripsThroughOfAndPreset() {
        SummonFeelPreset.entries.forEach { assertEquals(it, SummonFeel.of(it).preset) }
    }

    @Test
    fun customValuesHaveNoPreset() {
        assertNull(SummonFeel(armMillis = 200, pushThroughDp = 57).preset)
        assertNull(SummonFeel(armMillis = 201, pushThroughDp = 56).preset)
    }

    @Test
    fun clampingKeepsValuesInRange() {
        assertEquals(SummonFeel(100, 36), SummonFeel(10, 5).clamped())
        assertEquals(SummonFeel(600, 96), SummonFeel(9000, 500).clamped())
        val ok = SummonFeel(250, 60)
        assertEquals(ok, ok.clamped())
        assertTrue(SummonFeelPreset.entries.all { SummonFeel.of(it) == SummonFeel.of(it).clamped() })
    }
}
