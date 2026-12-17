package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class SummonUsageRankTest {
    private val app = testIdentity("A")
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun firstRefreshTakesASnapshotWhenClosed() {
        val rank = SummonUsageRank.EMPTY.refreshed(1000, mapOf(app to 3), ringOpen = false)
        assertEquals(3, rank.rankOf(app))
        assertEquals(1000, rank.takenAtMillis)
    }

    @Test
    fun firstRefreshWaitsWhileOpen() {
        assertSame(SummonUsageRank.EMPTY, SummonUsageRank.EMPTY.refreshed(1000, mapOf(app to 3), ringOpen = true))
        assertEquals(0, SummonUsageRank.EMPTY.rankOf(app))
    }

    @Test
    fun noRefreshInsideSevenDays() {
        val rank = SummonUsageRank(0, mapOf(app to 1))
        assertSame(rank, rank.refreshed(7 * day - 1, mapOf(app to 9), ringOpen = false))
    }

    @Test
    fun noRefreshWhileOpenEvenAfterSevenDays() {
        val rank = SummonUsageRank(0, mapOf(app to 1))
        assertSame(rank, rank.refreshed(30 * day, mapOf(app to 9), ringOpen = true))
    }

    @Test
    fun refreshesAfterSevenDaysWhenClosed() {
        val rank = SummonUsageRank(0, mapOf(app to 1)).refreshed(7 * day, mapOf(app to 9), ringOpen = false)
        assertEquals(9, rank.rankOf(app))
        assertEquals(7 * day, rank.takenAtMillis)
    }
}
