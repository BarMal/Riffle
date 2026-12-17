@file:Suppress("MatchingDeclarationName") // The actions and the row that offers them read as one file.

package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot

/** What can be done to the picked item besides moving it. */
internal data class EditorItemActions(
    val onEditCollection: (SummonCollectionId) -> Unit,
    val onChangeIcon: (SummonSlot.App) -> Unit,
    val onEditShortcut: (Int) -> Unit,
)

/** The buttons for the picked item: Remove always, and Edit or Change icon where the item has one. */
@Composable
internal fun EditorActions(
    state: SummonRingEditorState,
    name: String,
    actions: EditorItemActions,
    modifier: Modifier = Modifier,
) {
    val picked = state.picked ?: return
    val slot = state.slotOf(picked) ?: return
    val remove = stringResource(R.string.summon_editor_remove, name)
    Row(
        modifier.padding(horizontal = RiffleSpacing.l),
        horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = state::removePicked,
            modifier = Modifier.semantics { contentDescription = remove },
        ) { Text(stringResource(R.string.summon_editor_action_remove)) }
        when {
            slot is SummonSlot.Collection ->
                EditorActionButton(R.string.summon_editor_action_edit_collection) { actions.onEditCollection(slot.id) }
            slot is SummonSlot.App ->
                EditorActionButton(R.string.summon_editor_action_change_icon) { actions.onChangeIcon(slot) }
            slot.isEditableShortcut() && picked is EditorPick.OnRing ->
                EditorActionButton(R.string.summon_editor_action_edit) { actions.onEditShortcut(picked.index) }
        }
    }
}

@Composable
private fun EditorActionButton(
    text: Int,
    onClick: () -> Unit,
) {
    FilledTonalButton(onClick = onClick) { Text(stringResource(text)) }
}

/** Directions and links have a form to edit; the other shortcuts are only placed. */
private fun SummonSlot.isEditableShortcut(): Boolean =
    this is SummonSlot.Shortcut && (shortcut is SummonShortcut.Directions || shortcut is SummonShortcut.Link)
