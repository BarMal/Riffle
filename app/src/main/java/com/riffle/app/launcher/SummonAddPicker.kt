package com.riffle.app.launcher

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.app.launcher.summon.SummonAddChoices
import com.riffle.app.launcher.summon.SummonAddPickerContent
import com.riffle.app.launcher.summon.SummonDirectionsDialog
import com.riffle.app.launcher.summon.SummonDirectionsDraft
import com.riffle.app.launcher.summon.SummonLinkDialog
import com.riffle.app.launcher.summon.SummonPairPicker
import com.riffle.app.launcher.summon.SummonShortcutKind
import com.riffle.app.launcher.summon.summonAddCandidates
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot

/**
 * The picker that adds to the ring or a collection: a search field, then apps (with their icons), Riffle's own items,
 * glances, collections and shortcuts. Only what is not already there is offered.
 */
@Composable
internal fun SummonAddDialog(
    title: String,
    choices: SummonAddChoices,
    label: (SummonSlot) -> String,
    onAdd: (SummonSlot) -> Unit,
    onDismiss: () -> Unit,
) {
    var making by rememberSaveable { mutableStateOf<SummonShortcutKind?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    making?.let { kind ->
        SummonShortcutMaker(kind, choices, onAdd, onDismiss)
        return
    }
    val candidates = remember(choices) { summonAddCandidates(choices, label) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            SummonAddPickerContent(
                candidates = candidates,
                query = query,
                canPair = choices.pairable.size > 1,
                onQueryChange = { query = it },
                onMake = { making = it },
                onPick = {
                    onAdd(it)
                    onDismiss()
                },
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
}

/** The form or picker that makes a shortcut of [kind], adding it when done. */
@Composable
private fun SummonShortcutMaker(
    kind: SummonShortcutKind,
    choices: SummonAddChoices,
    onAdd: (SummonSlot) -> Unit,
    onDismiss: () -> Unit,
) {
    when (kind) {
        SummonShortcutKind.DIRECTIONS -> {
            val name = stringResource(R.string.summon_directions_default_name)
            SummonDirectionsDialog(
                initial = SummonDirectionsDraft.new(name),
                onSave = { onAdd(SummonSlot.Shortcut(it)) },
                onDismiss = onDismiss,
            )
        }
        SummonShortcutKind.LINK -> {
            SummonLinkDialog(
                initial = SummonShortcut.Link("", ""),
                onSave = { onAdd(SummonSlot.Shortcut(it)) },
                onDismiss = onDismiss,
            )
        }
        SummonShortcutKind.PAIR -> {
            SummonPairPicker(choices.pairable, onPick = { onAdd(SummonSlot.Shortcut(it)) }, onDismiss = onDismiss)
        }
    }
}
