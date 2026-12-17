package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SummonCoachTest {
    private val fresh = SummonCoachProgress()

    @Test
    fun theFirstLineIsHoldUntilTheRingHasArmed() {
        assertEquals(SummonCoachStep.HOLD, SummonCoach.step(fresh, shown = false))
    }

    @Test
    fun armingMovesOnToAimingAndTheFirstPushThroughToPushing() {
        val armed = fresh.after(SummonReachEffect.Armed)
        assertEquals(SummonCoachStep.AIM, SummonCoach.step(armed, shown = false))
        val entered = armed.after(SummonReachEffect.Entered(listOf(2)))
        assertEquals(SummonCoachStep.PUSH, SummonCoach.step(entered, shown = false))
    }

    @Test
    fun theFirstLaunchEndsTheCoach() {
        val launched = fresh.after(SummonReachEffect.Armed).after(SummonReachEffect.Launch(listOf(0)))
        assertTrue(launched.launched)
        assertNull(SummonCoach.step(launched, shown = false))
    }

    @Test
    fun aCoachAlreadyShownNeverAppears() {
        assertNull(SummonCoach.step(fresh, shown = true))
    }

    @Test
    fun otherEffectsChangeNothing() {
        assertEquals(fresh, fresh.after(SummonReachEffect.Aimed(emptyList(), 1)))
        assertEquals(fresh, fresh.after(SummonReachEffect.Cancelled))
    }

    @Test
    fun theNextButtonMovesOnByHandAndTheLastStepEndsIt() {
        val once = fresh.advancedByHand()
        assertEquals(SummonCoachStep.AIM, SummonCoach.step(once, shown = false))
        val twice = once.advancedByHand()
        assertEquals(SummonCoachStep.PUSH, SummonCoach.step(twice, shown = false))
        assertTrue(SummonCoach.isLast(SummonCoachStep.PUSH))
        assertFalse(SummonCoach.isLast(SummonCoachStep.HOLD))
        assertNull(SummonCoach.step(twice.advancedByHand(), shown = false))
    }

    @Test
    fun handAdvanceNeverGoesBackBehindWhatTheUserDid() {
        val entered = fresh.after(SummonReachEffect.Entered(listOf(1))).advancedByHand()
        assertEquals(SummonCoachStep.PUSH, SummonCoach.step(entered, shown = false))
    }
}
