package com.riffle.app.launcher.summon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.graphics.vector.ImageVector
import com.riffle.core.domain.launcher.summon.SummonReachCard
import com.riffle.core.domain.launcher.summon.SummonReachHint
import com.riffle.core.domain.launcher.summon.SummonReachLevels

private const val READOUT_NOTIFICATIONS = 3
private const val MORE_ID = "more"

/** The glyph the card draws for More, which has no entry of its own; null for anything else. */
internal fun summonReachGlyph(entry: SummonEntry): ImageVector? =
    when ((entry as? SummonEntry.Folder)?.id) {
        MORE_ID -> Icons.Filled.MoreVert
        else -> null
    }

/** The words the card needs for the thing that has no entry of its own. */
internal class SummonReachWords(
    val more: String,
)

/**
 * What the readout card shows for [card] on the ring at [level] (the path of child indices it shows): the aimed item,
 * or the item whose chip the finger is on, or the level you are in. Null when nothing shows.
 */
internal fun summonReachReadout(
    card: SummonReachCard,
    level: List<Int>,
    model: SummonReachModel,
    words: SummonReachWords,
): SummonReadout? =
    when (card) {
        SummonReachCard.Hidden -> null
        is SummonReachCard.Level ->
            model.entryAt(level.dropLastWhile { it == SummonReachLevels.MORE_STEP })?.let {
                readoutOf(it, SummonReadoutHint.IN_LEVEL)
            }
        is SummonReachCard.Aimed -> model.entryAt(card.path)?.let { readoutOf(it, card.hint.toReadout()) }
        is SummonReachCard.OnChip -> model.entryAt(card.path)?.let { readoutOf(it, card.hint.toReadout()) }
        is SummonReachCard.OnMore -> readoutOf(plain(MORE_ID, words.more), SummonReadoutHint.PUSH_TO_OPEN)
    }

private fun plain(
    id: String,
    label: String,
): SummonEntry = SummonEntry.Folder(id, label, emptyList())

private fun readoutOf(
    entry: SummonEntry,
    hint: SummonReadoutHint,
): SummonReadout {
    val group = (entry as? SummonEntry.App)?.notifications
    return SummonReadout(
        entry = entry,
        notifications = group?.notifications.orEmpty().take(READOUT_NOTIFICATIONS),
        notificationCount = group?.count ?: 0,
        hint = hint,
    )
}

private fun SummonReachHint.toReadout(): SummonReadoutHint =
    when (this) {
        SummonReachHint.RELEASE_TO_OPEN -> SummonReadoutHint.RELEASE_TO_OPEN
        SummonReachHint.OPEN_OR_ACTIONS -> SummonReadoutHint.OPEN_OR_SLIDE
        SummonReachHint.RELEASE_TO_RUN -> SummonReadoutHint.RELEASE_TO_RUN
        SummonReachHint.RUN_OR_PUSH -> SummonReadoutHint.RUN_OR_PUSH
        SummonReachHint.PUSH_TO_OPEN -> SummonReadoutHint.PUSH_TO_OPEN
        SummonReachHint.RELEASE_TO_EDIT -> SummonReadoutHint.RELEASE_TO_EDIT
    }
