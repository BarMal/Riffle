package com.riffle.app.launcher.summon

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.SummonAddDialog
import com.riffle.app.launcher.SummonCollectionEditor
import com.riffle.app.launcher.rememberSummonSlotLabel
import com.riffle.core.domain.launcher.apps.AppShortcutsByApp
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.collection
import java.util.UUID

private const val SCRIM_ALPHA = 0.55f

/**
 * Summon's ring drawn as the ring itself for editing: eight fixed positions clockwise from the top, and a shelf of
 * what is held off the ring. Drag an item onto another position to swap, from the shelf to place it, off the ring onto
 * the shelf to put it away; or tap an item, then tap where it goes. An empty position with nothing picked opens the
 * add dialog. Every edit is saved as it is made and offers Undo. [focus] is the position to show picked on opening.
 */
@Composable
@Suppress("LongParameterList") // Fixed by its one call site in SummonHome, plus the position to open on.
internal fun SummonRingEditor(
    summon: SummonSettings,
    layout: HomeLayout,
    installed: List<InstalledApp>,
    appShortcuts: AppShortcutsByApp,
    appIconLoader: AppIconLoader,
    onAction: (LauncherShellAction) -> Unit,
    onClose: () -> Unit,
    focus: Int? = null,
) {
    val state = remember { SummonRingEditorState(summon.migratedToPositions().ringPositions, focus) }
    val snackbar = remember { SnackbarHostState() }
    val label = rememberSummonSlotLabel(layout, installed, summon.collections)
    var editingCollection by remember { mutableStateOf<String?>(null) }
    var editingShortcut by remember { mutableStateOf<Int?>(null) }
    val newName = stringResource(R.string.settings_summon_collection_new_name, summon.collections.size + 1)
    val pickedName = state.slotOf(state.picked)?.let(label)
    val hint =
        if (pickedName == null) {
            stringResource(R.string.summon_editor_hint)
        } else {
            stringResource(R.string.summon_editor_hint_picked, pickedName)
        }
    SummonRingEditorSaver(state, summon, snackbar, label, onAction)
    BackHandler { if (state.picked != null) state.picked = null else onClose() }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EditorStage(
            state = state,
            label = label,
            appIconLoader = appIconLoader,
            snackbar = snackbar,
            actions =
                EditorItemActions(
                    onEditCollection = { editingCollection = it.value },
                    onChangeIcon = { onAction(LauncherShellAction.OpenChangeIcon(it.identity, label(it))) },
                    onEditShortcut = { editingShortcut = it },
                ),
        )
        EditorBar(
            hint = hint,
            canUndo = state.draft.canUndo,
            onUndo = state::undo,
            onNewCollection = {
                val id = SummonCollectionId(UUID.randomUUID().toString())
                state.pendingCollection = id to newName
                state.added(SummonSlot.Collection(id))
            },
            onDone = onClose,
        )
    }
    if (state.adding != null) {
        SummonAddDialog(
            title = stringResource(R.string.summon_editor_add),
            choices = summonAddChoices(summon, layout, installed, appShortcuts),
            label = label,
            onAdd = state::added,
        ) { state.adding = null }
    }
    editingShortcut?.let { index ->
        ShortcutEditor(
            slot = state.draft.positions.positions.getOrNull(index) as? SummonSlot.Shortcut,
            onSave = { state.replaced(index, SummonSlot.Shortcut(it)) },
            onDismiss = { editingShortcut = null },
        )
    }
    val collection = editingCollection?.let { summon.collection(SummonCollectionId(it)) }
    if (collection != null) {
        SummonCollectionEditor(
            collection = collection,
            summon = summon,
            installed = installed,
            appShortcuts = appShortcuts,
            label = label,
            set = { onAction(LauncherShellAction.SetSummonSettings(it)) },
            onDismiss = { editingCollection = null },
        )
    }
}

/** The ring, the shelf and, in the band between them, the picked item's buttons or the Undo snackbar. */
@Composable
private fun EditorStage(
    state: SummonRingEditorState,
    label: (SummonSlot) -> String,
    appIconLoader: AppIconLoader,
    snackbar: SnackbarHostState,
    actions: EditorItemActions,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val shelfCount = state.draft.positions.shelf.size
        val geometry =
            remember(density, constraints.maxWidth, constraints.maxHeight, shelfCount) {
                EditorGeometry(density, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), shelfCount)
            }
        EditorCanvas(geometry, state, label, appIconLoader)
        Box(
            Modifier
                .offset(y = with(density) { geometry.bandTop.toDp() })
                .fillMaxWidth()
                .height(56.dp),
            contentAlignment = Alignment.Center,
        ) {
            state.slotOf(state.picked)?.let { EditorActions(state, label(it), actions) }
            SnackbarHost(snackbar)
        }
    }
}
