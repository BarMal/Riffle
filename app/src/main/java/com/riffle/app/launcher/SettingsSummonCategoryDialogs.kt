package com.riffle.app.launcher

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.categoryPathTo
import com.riffle.core.domain.launcher.summon.collection
import com.riffle.core.domain.launcher.summon.renamedCollection
import com.riffle.core.domain.launcher.summon.withCategoryInside
import java.util.UUID

/** The "+ Category" and rename dialogs, whichever the editor state has open. */
@Composable
internal fun CategoryDialogs(
    settings: SummonSettings,
    state: CategoryEditorState,
    apply: (String, SummonSettings) -> Unit,
) {
    val res = LocalContext.current.resources
    state.addingTo?.let { parentKey ->
        val parent = parentKey.takeIf(String::isNotEmpty)?.let(::SummonCollectionId)
        CategoryNameDialog(
            title = stringResource(R.string.summon_cat_new_title),
            initial = "",
            onDismiss = { state.addingTo = null },
        ) { name ->
            val id = SummonCollectionId(UUID.randomUUID().toString())
            val next = settings.withCategoryInside(parent, id, name)
            val inside = parent?.let { settings.collection(it)?.name }
            apply(
                if (inside == null) {
                    res.getString(R.string.summon_cat_added, name)
                } else {
                    res.getString(R.string.summon_cat_added_inside, name, inside)
                },
                next,
            )
            state.path = next.categoryPathTo(id)
            state.addingTo = null
        }
    }
    state.renaming?.let { key ->
        val id = SummonCollectionId(key)
        CategoryNameDialog(
            title = stringResource(R.string.summon_cat_rename_title),
            initial = settings.collection(id)?.name.orEmpty(),
            onDismiss = { state.renaming = null },
        ) { name ->
            apply(res.getString(R.string.summon_cat_renamed, name), settings.renamedCollection(id, name))
            state.renaming = null
        }
    }
}

/** Asks for a name in a text field, as the collection editor does; Save stays off while it is blank. */
@Composable
private fun CategoryNameDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.summon_cat_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim()) }) {
                Text(stringResource(R.string.summon_cat_name_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
