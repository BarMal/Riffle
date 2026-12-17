package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity

/**
 * How often each app was launched, as of one snapshot. Most-used ordering reads this instead of live counts, so the
 * ring only re-ranks about once a week and never while it is open under the thumb.
 */
data class SummonUsageRank(
    val takenAtMillis: Long,
    val launches: Map<AppIdentity, Int>,
) {
    /** [current] as a new snapshot when a week has passed and the ring is closed; otherwise this one. */
    fun refreshed(
        nowMillis: Long,
        current: Map<AppIdentity, Int>,
        ringOpen: Boolean,
    ): SummonUsageRank =
        if (!ringOpen && (this === EMPTY || nowMillis - takenAtMillis >= REFRESH_MILLIS)) {
            SummonUsageRank(nowMillis, current)
        } else {
            this
        }

    /** The launch count for [identity] in this snapshot; 0 when unknown. */
    fun rankOf(identity: AppIdentity): Int = launches[identity] ?: 0

    companion object {
        const val REFRESH_MILLIS: Long = 7L * 24 * 60 * 60 * 1000

        /** Nothing taken yet: the first refresh with the ring closed always takes a snapshot. */
        val EMPTY = SummonUsageRank(Long.MIN_VALUE, emptyMap())
    }
}
