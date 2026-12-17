package com.riffle.app.launcher.summon

import org.junit.Assert.assertEquals
import org.junit.Test

class SummonReachMotionTest {
    @Test
    fun reducedMotionMeansNoMotion() {
        assertEquals(0, summonReachMotionMillis(reducedMotion = true, slideMillis = 600))
    }

    @Test
    fun otherwiseItIsAThirdOfTheSlide() {
        assertEquals(200, summonReachMotionMillis(reducedMotion = false, slideMillis = 600))
    }
}
