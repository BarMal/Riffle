package com.riffle.core.domain.launcher.summon

val SUMMON_PUSH_THROUGH_DP_RANGE: IntRange = 36..96

/** The three named feels of Summon: how long a press is held and how far a push goes before it counts. */
enum class SummonFeelPreset(
    val armMillis: Int,
    val pushThroughDp: Int,
) {
    QUICK(armMillis = 150, pushThroughDp = 44),
    STANDARD(armMillis = 200, pushThroughDp = 56),
    CAREFUL(armMillis = 300, pushThroughDp = 72),
}

/**
 * [armMillis]: how long a press is held before the ring appears. [pushThroughDp]: how far past the ring a push goes
 * before it is deliberate.
 */
data class SummonFeel(
    val armMillis: Int,
    val pushThroughDp: Int,
) {
    fun clamped(): SummonFeel =
        SummonFeel(
            armMillis = armMillis.coerceIn(SUMMON_ARM_MILLIS_RANGE),
            pushThroughDp = pushThroughDp.coerceIn(SUMMON_PUSH_THROUGH_DP_RANGE),
        )

    /** The preset these values match exactly, or null when they are custom. */
    val preset: SummonFeelPreset?
        get() = SummonFeelPreset.entries.firstOrNull { it.armMillis == armMillis && it.pushThroughDp == pushThroughDp }

    companion object {
        fun of(preset: SummonFeelPreset): SummonFeel = SummonFeel(preset.armMillis, preset.pushThroughDp)

        val DEFAULT: SummonFeel = of(SummonFeelPreset.STANDARD)
    }
}
