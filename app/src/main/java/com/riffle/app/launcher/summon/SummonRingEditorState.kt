package com.riffle.app.launcher.summon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonPositions
import com.riffle.core.domain.launcher.summon.SummonRingDraft
import com.riffle.core.domain.launcher.summon.SummonSlot

/** An item picked up by a tap or a drag: the one at a ring position, or one on the shelf. */
internal sealed interface EditorPick {
    data class OnRing(val index: Int) : EditorPick

    data class OnShelf(val slot: SummonSlot) : EditorPick
}

/**
 * What the ring editor holds: the [draft] (every edit is already saved by the host as it is made), what is picked, the
 * position the add dialog is open for, and the item the last edit moved (for the words beside Undo). Taps and drops
 * are the two ways to say the same thing; both end in the draft's edits.
 */
internal class SummonRingEditorState(
    start: SummonPositions,
    focus: Int?,
) {
    var draft by mutableStateOf(SummonRingDraft(start))
    var picked by
        mutableStateOf<EditorPick?>(
            focus?.takeIf { start.positions.getOrNull(it) != null }?.let(EditorPick::OnRing),
        )
    var adding by mutableStateOf<Int?>(null)
    var touched by mutableStateOf<SummonSlot?>(null)

    /** A collection made here, kept until saved with the ring (making it again is harmless). */
    var pendingCollection: Pair<SummonCollectionId, String>? = null

    /** Set by [undo] so the saver does not announce the step back as if it were an edit. */
    var justUndid: Boolean = false

    fun slotOf(pick: EditorPick?): SummonSlot? =
        when (pick) {
            is EditorPick.OnRing -> draft.positions.positions.getOrNull(pick.index)
            is EditorPick.OnShelf -> pick.slot
            null -> null
        }

    /** What [target] holds: the item at a ring position or on the shelf, if any. */
    fun pickAt(target: EditorTarget?): EditorPick? =
        when (target) {
            is EditorTarget.Ring -> EditorPick.OnRing(target.index).takeIf { slotOf(it) != null }
            is EditorTarget.ShelfItem -> draft.positions.shelf.getOrNull(target.index)?.let(EditorPick::OnShelf)
            EditorTarget.Shelf, null -> null
        }

    /** A tap: pick up an item, or put the picked one where the tap is; an empty position with nothing picked adds. */
    fun tap(target: EditorTarget) {
        val held = picked
        when {
            held == null -> pickOrAdd(target)
            target is EditorTarget.ShelfItem && held is EditorPick.OnShelf ->
                picked = pickAt(target).takeIf { it != held }
            else -> dropOn(held, target)
        }
    }

    private fun pickOrAdd(target: EditorTarget) {
        picked = pickAt(target)
        if (picked == null && target is EditorTarget.Ring) adding = target.index
    }

    /** [pick] let go over [target]: onto a position it swaps or places; onto the shelf it leaves the ring. */
    fun dropOn(
        pick: EditorPick,
        target: EditorTarget?,
    ) {
        touched = slotOf(pick)
        draft =
            when {
                target is EditorTarget.Ring -> placeAt(pick, target.index)
                target != null && pick is EditorPick.OnRing -> draft.clear(pick.index)
                else -> draft
            }
        picked = null
    }

    private fun placeAt(
        pick: EditorPick,
        index: Int,
    ): SummonRingDraft =
        when (pick) {
            is EditorPick.OnRing -> draft.swap(pick.index, index)
            is EditorPick.OnShelf -> draft.takeFromShelf(pick.slot, index)
        }

    /** The picked item leaves the ring for the shelf, or the shelf altogether. */
    fun removePicked() {
        val pick = picked ?: return
        touched = slotOf(pick)
        draft =
            when (pick) {
                is EditorPick.OnRing -> draft.clear(pick.index)
                is EditorPick.OnShelf -> draft.dropFromShelf(pick.slot)
            }
        picked = null
    }

    /**
     * [slot] chosen in the add dialog goes to the position it was opened at; a new collection (no dialog) goes to the
     * first empty position, or onto the shelf when the ring is full.
     */
    fun added(slot: SummonSlot) {
        touched = slot
        val at = adding ?: draft.positions.firstEmpty()
        draft = if (at >= 0) draft.place(at, slot) else draft.addToShelf(slot)
    }

    /** The shortcut at ring position [index] saved after editing. */
    fun replaced(
        index: Int,
        slot: SummonSlot,
    ) {
        touched = slot
        draft = draft.replace(index, slot)
        picked = EditorPick.OnRing(index)
    }

    fun undo() {
        justUndid = true
        draft = draft.undo()
        picked = null
    }
}
