@file:Suppress("MatchingDeclarationName") // The sweep and the sums that draw it read as one file.

package com.riffle.app.launcher.summon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private const val SWEEP_POSITIONS = 8

/** How much of a whole sweep one item takes to pop in or out; the items overlap, each starting after the one before. */
private const val SWEEP_SPAN = 0.4f

/** How small an item is when it starts to pop in. */
private const val POP_FROM = 0.6f

/** How many times the ring's motion time a whole sweep in takes. */
internal const val SWEEP_MOTION_FACTOR = 2

/**
 * How a level's items come and go: they pop in one after another round the ring, [clockwise] or not, starting at
 * [from] (where the thumb came in), and while the thumb rests in the hub they go out one after another the other way
 * round, starting at [restFrom] (where the thumb came from), as the countdown to going back.
 */
internal class ReachSweep(
    val from: Int,
    val restFrom: Int,
    val clockwise: Boolean,
)

/** Where a sweep in starts when the entry positions change from [before] to [now]: the position gone through. */
internal fun reachSweepFrom(
    before: List<Int>,
    now: List<Int>,
): Int =
    when {
        now.size > before.size -> now.last()
        now.size < before.size -> before.last()
        else -> now.lastOrNull() ?: 0
    }

/** [reachSweepFrom] for the level at [path], remembering the entry positions of the level shown before it. */
@Composable
internal fun rememberReachSweepFrom(
    path: List<Int>,
    entries: List<Int>,
): Int {
    val was = remember { arrayOf(entries) }
    return remember(path) {
        val before = was[0]
        was[0] = entries
        reachSweepFrom(before, entries)
    }
}

/** When [position] takes its turn (0 first) in a sweep round the ring that starts at [from]. */
internal fun reachTurn(
    position: Int,
    from: Int,
    clockwise: Boolean,
): Int = (if (clockwise) position - from else from - position).mod(SWEEP_POSITIONS)

/** 0..1: how far through its own pop the item whose turn is [turn] is, [progress] (0..1) through the whole sweep. */
internal fun reachTurnProgress(
    turn: Int,
    progress: Float,
): Float {
    val start = turn / (SWEEP_POSITIONS - 1f) * (1f - SWEEP_SPAN)
    // A finished sweep is whole for every item, whatever the rounding of the last one's start.
    return if (progress >= 1f) 1f else ((progress - start) / SWEEP_SPAN).coerceIn(0f, 1f)
}

/**
 * 0..1: how much of the item at [position] shows, as its level [appear]s (0..1) and as a rest in the hub fills
 * ([rest], 0..1): in when its turn comes in the sweep in, out when its turn comes in the countdown.
 */
internal fun reachShown(
    position: Int,
    sweep: ReachSweep,
    appear: Float,
    rest: Float,
): Float {
    val cameIn = reachTurnProgress(reachTurn(position, sweep.from, sweep.clockwise), appear)
    val wentOut = reachTurnProgress(reachTurn(position, sweep.restFrom, !sweep.clockwise), rest)
    return cameIn * (1f - wentOut)
}

/** How big an item draws when [shown] (0..1) of it shows: it pops up to its size. */
internal fun reachPop(shown: Float): Float = POP_FROM + (1f - POP_FROM) * shown
