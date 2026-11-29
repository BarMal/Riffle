package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.summon.SummonShortcut

private val PAIR_PICKER_MAX_HEIGHT = 480.dp

/** A pair for the ring, in two picks: the app on the left, then the one beside it (any other app). */
@Composable
internal fun SummonPairPicker(
    apps: List<InstalledApp>,
    onPick: (SummonShortcut.Pair) -> Unit,
    onDismiss: () -> Unit,
) {
    var first by remember { mutableStateOf<InstalledApp?>(null) }
    val chosen = first
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (chosen == null) {
                    stringResource(R.string.summon_pair_choose_first)
                } else {
                    stringResource(R.string.summon_pair_choose_second, chosen.label)
                },
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            LazyColumn(Modifier.heightIn(max = PAIR_PICKER_MAX_HEIGHT)) {
                items(apps.filter { it.identity != chosen?.identity }, key = { it.identity.toString() }) { app ->
                    TextButton(onClick = {
                        if (chosen == null) {
                            first = app
                        } else {
                            onPick(SummonShortcut.Pair(chosen.identity, app.identity))
                            onDismiss()
                        }
                    }) { Text(app.label) }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = { if (chosen == null) onDismiss() else first = null }) {
                Text(stringResource(if (chosen == null) R.string.action_cancel else R.string.menu_back))
            }
        },
    )
}
