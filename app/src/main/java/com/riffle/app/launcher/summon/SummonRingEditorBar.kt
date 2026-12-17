package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.app.launcher.LABEL_TEXT_SHADOW
import com.riffle.app.launcher.designsystem.RiffleSpacing

/** The editor's title, what a tap does now, and its buttons: Undo, a new collection, Done. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorBar(
    hint: String,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onNewCollection: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(RiffleSpacing.l),
        verticalArrangement = Arrangement.spacedBy(RiffleSpacing.xs),
    ) {
        Text(
            stringResource(R.string.summon_editor_title),
            style = MaterialTheme.typography.titleLarge.copy(shadow = LABEL_TEXT_SHADOW),
            color = Color.White,
        )
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall.copy(shadow = LABEL_TEXT_SHADOW),
            color = Color.White,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
            FilledTonalButton(onClick = onUndo, enabled = canUndo) { Text(stringResource(R.string.stream_undo)) }
            FilledTonalButton(onClick = onNewCollection) {
                Text(stringResource(R.string.settings_summon_collection_new))
            }
            FilledTonalButton(onClick = onDone) { Text(stringResource(R.string.action_done)) }
        }
    }
}
