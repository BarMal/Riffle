package com.riffle.app.launcher.summon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.graphics.vector.ImageVector
import com.riffle.core.domain.launcher.summon.SummonOuterChip
import com.riffle.core.domain.launcher.summon.SummonReachCard
import com.riffle.core.domain.launcher.summon.SummonReachHint
import com.riffle.core.domain.launcher.summon.SummonReachLevels

private const val READOUT_NOTIFICATIONS = 3
private const val BACK_ID = "back"
private const val MORE_ID = "more"

/** The glyph the card draws for Back and More, which have no entry of their own; null for anything else. */
internal fun summonReachGlyph(entry: SummonEntry): ImageVector? =
    when ((entry as? SummonEntry.Folder)?.id) {
        BACK_ID -> Icons.AutoMirrored.Filled.ArrowBack
        MORE_ID -> Icons.Filled.MoreVert
        else -> null
    }

/** The words the card needs for the two things that have no entry of their own. */
internal class SummonReachWords(
    val back: String,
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
        is SummonReachCard.OnChip -> chipReadout(card, model)
        is SummonReachCard.OnMore -> readoutOf(plain(MORE_ID, words.more), SummonReadoutHint.PUSH_TO_OPEN)
        SummonReachCard.OnBack -> readoutOf(plain(BACK_ID, words.back), SummonReadoutHint.PUSH_TO_GO_BACK)
    }

private fun chipReadout(
    card: SummonReachCard.OnChip,
    model: SummonReachModel,
): SummonReadout? {
    val chip = card.chip
    val target = if (chip is SummonOuterChip.Child) card.path + chip.index else card.path
    return model.entryAt(target)?.let { readoutOf(it, card.hint.toReadout()) }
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
        SummonReachHint.PUSH_TO_GO_BACK -> SummonReadoutHint.PUSH_TO_GO_BACK
        SummonReachHint.RELEASE_TO_EDIT -> SummonReadoutHint.RELEASE_TO_EDIT
        SummonReachHint.PUSH_FOR_ALL -> SummonReadoutHint.PUSH_FOR_ALL
    }
