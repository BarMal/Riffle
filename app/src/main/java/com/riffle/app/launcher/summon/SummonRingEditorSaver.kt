package com.riffle.app.launcher.summon

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.announceWithUndo
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonDraftChange
import com.riffle.core.domain.launcher.summon.SummonPositions
import com.riffle.core.domain.launcher.summon.SummonRingDraft
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.withNewCollection

/** Remembers the draft last saved, so a change is saved once. */
private class SavedDraft(
    var draft: SummonRingDraft,
)

/**
 * Saves the ring each time the draft changes (an edit, or Undo), and after an edit says what it did with Undo on a
 * snackbar. Nothing here moves, so it honours reduced motion.
 */
@Composable
internal fun SummonRingEditorSaver(
    state: SummonRingEditorState,
    summon: SummonSettings,
    snackbar: SnackbarHostState,
    label: (SummonSlot) -> String,
    onAction: (LauncherShellAction) -> Unit,
) {
    val latest by rememberUpdatedState(summon)
    val latestLabel by rememberUpdatedState(label)
    val scope = rememberCoroutineScope()
    val saved = remember { SavedDraft(state.draft) }
    val undo = stringResource(R.string.stream_undo)
    val words =
        mapOf(
            SummonDraftChange.Swapped to stringResource(R.string.summon_editor_swapped),
            SummonDraftChange.Placed to stringResource(R.string.summon_editor_placed),
            SummonDraftChange.Removed to stringResource(R.string.summon_editor_removed),
        )
    LaunchedEffect(state.draft) {
        val now = state.draft
        if (now === saved.draft) return@LaunchedEffect
        saved.draft = now
        val stepBack = state.justUndid
        state.justUndid = false
        onAction(LauncherShellAction.SetSummonSettings(latest.withRing(now.positions, state.pendingCollection)))
        val change = now.lastChange
        val message = change?.let { words[it]?.format(state.touched?.let(latestLabel).orEmpty()) }
        if (!stepBack && message != null) scope.announceWithUndo(snackbar, message, undo) { state.undo() }
    }
}

private fun SummonSettings.withRing(
    positions: SummonPositions,
    pending: Pair<SummonCollectionId, String>?,
): SummonSettings {
    val base = migratedToPositions()
    return (pending?.let { base.withNewCollection(it.first, it.second) } ?: base).withPositions(positions)
}
