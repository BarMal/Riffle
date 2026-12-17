package com.riffle.core.domain.launcher.summon

/** The three lines of the first-run coach, in the order they teach the ring. */
enum class SummonCoachStep {
    /** "Hold anywhere". */
    HOLD,

    /** "Slide to aim, let go to open". */
    AIM,

    /** "Push through to go deeper". */
    PUSH,
}

/** What the user has done with the reach-through ring so far: the coach reads it to know which line to show. */
data class SummonCoachProgress(
    val armed: Boolean = false,
    val entered: Boolean = false,
    val launched: Boolean = false,
    /** Steps the user moved on by hand with the coach's Next button. */
    val advanced: Int = 0,
) {
    /** The progress after [effect]: arming, the first push through, and the first launch are what it watches for. */
    fun after(effect: SummonReachEffect): SummonCoachProgress =
        when (effect) {
            SummonReachEffect.Armed -> copy(armed = true)
            is SummonReachEffect.Entered -> copy(entered = true)
            is SummonReachEffect.Launch -> copy(launched = true)
            else -> this
        }

    fun advancedByHand(): SummonCoachProgress = copy(advanced = advanced + 1)
}

/** Which coach line to show: it follows what the user does, and the Next button can move it on. */
object SummonCoach {
    /**
     * The step to show, or null when the coach is done: shown before ([shown]), or the first launch from the ring
     * happened, or the user has been through every line.
     */
    fun step(
        progress: SummonCoachProgress,
        shown: Boolean,
    ): SummonCoachStep? {
        val steps = SummonCoachStep.entries
        val reached =
            when {
                progress.entered -> SummonCoachStep.PUSH.ordinal
                progress.armed -> SummonCoachStep.AIM.ordinal
                else -> SummonCoachStep.HOLD.ordinal
            }
        val index = maxOf(reached, progress.advanced)
        return if (shown || progress.launched) null else steps.getOrNull(index)
    }

    /** Whether the line shown is the last, so the button says "Got it" rather than "Next". */
    fun isLast(step: SummonCoachStep): Boolean = step == SummonCoachStep.entries.last()
}
