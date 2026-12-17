package com.riffle.app.launcher.summon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot

/** The form for the directions or link being edited, saving it back where it stands. */
@Composable
internal fun ShortcutEditor(
    slot: SummonSlot.Shortcut?,
    onSave: (SummonShortcut) -> Unit,
    onDismiss: () -> Unit,
) {
    when (val shortcut = slot?.shortcut) {
        is SummonShortcut.Directions ->
            SummonDirectionsDialog(SummonDirectionsDraft.of(shortcut), onSave = onSave, onDismiss = onDismiss)
        is SummonShortcut.Link -> SummonLinkDialog(shortcut, onSave = onSave, onDismiss = onDismiss)
        is SummonShortcut.Launcher, is SummonShortcut.Pair, is SummonShortcut.AppAction, null ->
            LaunchedEffect(Unit) { onDismiss() }
    }
}
