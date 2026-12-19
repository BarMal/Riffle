package com.riffle.app.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.app.launcher.summon.summonCollectionAddChoices
import com.riffle.core.domain.launcher.apps.AppShortcutsByApp
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.icons.IconPackDrawableRef
import com.riffle.core.domain.launcher.summon.SummonCollection
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.collection
import com.riffle.core.domain.launcher.summon.isInAllApps
import com.riffle.core.domain.launcher.summon.movedCollectionItem
import com.riffle.core.domain.launcher.summon.renamedCollection
import com.riffle.core.domain.launcher.summon.summonSuggestedGroups
import com.riffle.core.domain.launcher.summon.withCollectionIcon
import com.riffle.core.domain.launcher.summon.withCollectionInAllApps
import com.riffle.core.domain.launcher.summon.withCollectionItem
import com.riffle.core.domain.launcher.summon.withNewCollection
import com.riffle.core.domain.launcher.summon.withSuggestedGroup
import com.riffle.core.domain.launcher.summon.withoutCategory
import com.riffle.core.domain.launcher.summon.withoutCollectionItem
import java.util.UUID

private val EDITOR_MAX_HEIGHT = 420.dp
private val SWITCH_ROW_MIN_HEIGHT = 48.dp
private val ICON_DIALOG_MAX_HEIGHT = 640.dp

/** Which collection the page's one editor is open on ([id], null for none), and how to [open] it on another. */
internal class SummonCollectionEditing(
    val id: String?,
    val open: (String?) -> Unit,
)

/**
 * Settings › Summon › Collections: every collection there is, whether it shows on the ring, under All apps or both.
 * Each opens the one editor ([editing] says which collection is open in it) to rename it, choose its icon, add,
 * reorder and remove what it holds, show it under All apps, and delete it. A collection goes on the ring from "Add to
 * the ring".
 */
@Composable
internal fun SummonCollectionsSection(
    summon: SummonSettings,
    layout: HomeLayout,
    installed: List<InstalledApp>,
    appShortcuts: AppShortcutsByApp,
    label: (SummonSlot) -> String,
    set: (SummonSettings) -> Unit,
    editing: SummonCollectionEditing,
) {
    val newName = stringResource(R.string.settings_summon_collection_new_name, summon.collections.size + 1)
    SettingsSection(title = SettingKey.SUMMON_COLLECTIONS.label()) {
        SettingsClickableRow(
            modifier = Modifier.settingAnchor(SettingKey.SUMMON_COLLECTIONS),
            title = stringResource(R.string.settings_summon_collection_new),
            subtitle = stringResource(R.string.settings_summon_collections_subtitle),
            onClick = {
                val id = SummonCollectionId(UUID.randomUUID().toString())
                set(summon.withNewCollection(id, newName))
                editing.open(id.value)
            },
        )
        SettingsSwitchRow(
            modifier = Modifier.settingAnchor(SettingKey.SUMMON_COLLECTION_SYMBOLS),
            title = SettingKey.SUMMON_COLLECTION_SYMBOLS.label(),
            subtitle = stringResource(R.string.summon_cat_symbols_subtitle),
            checked = summon.categorySymbols,
            onCheckedChange = { on -> set(summon.copy(categorySymbols = on)) },
        )
        summon.collections.forEach { collection ->
            val count = collection.items.size
            val items = pluralStringResource(R.plurals.settings_summon_collection_items, count, count)
            SettingsClickableRow(
                title = collection.name,
                subtitle =
                    if (summon.isInAllApps(collection.id)) {
                        stringResource(R.string.settings_summon_collection_in_all_apps, items)
                    } else {
                        items
                    },
                onClick = { editing.open(collection.id.value) },
            )
        }
        SuggestedGroups(summon, layout, installed, set)
    }
    val open = editing.id?.let { summon.collection(SummonCollectionId(it)) }
    if (open != null) {
        SummonCollectionEditor(
            collection = open,
            summon = summon,
            installed = installed,
            appShortcuts = appShortcuts,
            label = label,
            set = set,
            onDismiss = { editing.open(null) },
        )
    }
}

/** Collections made from Play Store categories, offered until added; tapping one puts it on the ring. */
@Composable
private fun SuggestedGroups(
    summon: SummonSettings,
    layout: HomeLayout,
    installed: List<InstalledApp>,
    set: (SummonSettings) -> Unit,
) {
    val suggestions = remember(summon, layout, installed) { summonSuggestedGroups(summon, layout, installed) }
    if (suggestions.isEmpty()) return
    val labels = remember(installed) { installed.associate { it.identity to it.label } }
    SettingsSecondaryText(text = stringResource(R.string.settings_summon_suggested))
    suggestions.forEach { suggestion ->
        SettingsClickableRow(
            title = suggestion.category,
            subtitle = suggestion.apps.mapNotNull(labels::get).joinToString(),
            onClick = { set(summon.withSuggestedGroup(suggestion)) },
        )
    }
}

@Composable
internal fun SummonCollectionEditor(
    collection: SummonCollection,
    summon: SummonSettings,
    installed: List<InstalledApp>,
    appShortcuts: AppShortcutsByApp,
    label: (SummonSlot) -> String,
    set: (SummonSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val id = collection.id
    var adding by rememberSaveable { mutableStateOf(false) }
    var choosingIcon by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_summon_collection_edit)) },
        text = {
            Column(
                Modifier.heightIn(max = EDITOR_MAX_HEIGHT).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
            ) {
                OutlinedTextField(
                    value = collection.name,
                    onValueChange = { set(summon.renamedCollection(id, it)) },
                    label = { Text(stringResource(R.string.settings_summon_collection_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { choosingIcon = true }) {
                    Text(
                        stringResource(
                            if (collection.icon == null) {
                                R.string.settings_summon_collection_icon_choose
                            } else {
                                R.string.settings_summon_collection_icon_change
                            },
                        ),
                    )
                }
                ShowInAllAppsRow(summon.isInAllApps(id)) { on -> set(summon.withCollectionInAllApps(id, on)) }
                collection.items.forEachIndexed { index, slot ->
                    CollectionItemRow(
                        name = label(slot),
                        canMoveUp = index > 0,
                        canMoveDown = index < collection.items.lastIndex,
                        onMoveUp = { set(summon.movedCollectionItem(id, index, index - 1)) },
                        onMoveDown = { set(summon.movedCollectionItem(id, index, index + 1)) },
                        onRemove = { set(summon.withoutCollectionItem(id, index)) },
                    )
                }
                TextButton(onClick = { adding = true }) {
                    Text(stringResource(R.string.settings_summon_collection_add))
                }
                TextButton(onClick = {
                    onDismiss()
                    // Out of All apps too, when it shows there.
                    set(summon.withoutCategory(id))
                }) { Text(stringResource(R.string.settings_summon_collection_delete)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
    if (choosingIcon) {
        SummonCollectionIconDialog(
            collection = collection,
            onChoose = { set(summon.withCollectionIcon(id, it)) },
            onDismiss = { choosingIcon = false },
        )
    }
    if (adding) {
        SummonAddDialog(
            title = stringResource(R.string.settings_summon_collection_add_to, collection.name),
            choices = summonCollectionAddChoices(summon, id, installed, appShortcuts),
            label = label,
            onAdd = { set(summon.withCollectionItem(id, it)) },
        ) { adding = false }
    }
}

/** Whether the collection is one of those All apps lists; it is the same collection either way. */
@Composable
private fun ShowInAllAppsRow(
    shown: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = SWITCH_ROW_MIN_HEIGHT)
                .toggleable(value = shown, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.m),
    ) {
        Text(stringResource(R.string.settings_summon_collection_show_in_all_apps), Modifier.weight(1f))
        Switch(checked = shown, onCheckedChange = null)
    }
}

/** An icon-pack icon for a collection, or none: then the ring previews its first apps. */
@Composable
private fun SummonCollectionIconDialog(
    collection: SummonCollection,
    onChoose: (IconPackDrawableRef?) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth().padding(RiffleSpacing.l).heightIn(max = ICON_DIALOG_MAX_HEIGHT),
            weight = GlassWeight.Thick,
            shape = LocalLauncherPanelShape.current,
            tint = launcherPanelSurfaceColor(),
            contentColor = launcherPanelContentColor(),
        ) {
            Column(Modifier.padding(RiffleSpacing.l), verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
                Text(
                    stringResource(R.string.settings_summon_collection_icon_title, collection.name),
                    style = MaterialTheme.typography.titleLarge,
                )
                IconPackChooser(
                    pipeline = rememberAppIconPipeline(),
                    preferredPack = collection.icon?.packPackage,
                    selected = collection.icon,
                    onChoose = { ref ->
                        onChoose(ref)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f, fill = false),
                )
                Row {
                    TextButton(
                        enabled = collection.icon != null,
                        onClick = {
                            onChoose(null)
                            onDismiss()
                        },
                    ) { Text(stringResource(R.string.settings_summon_collection_icon_reset)) }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

@Composable
private fun CollectionItemRow(
    name: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(Modifier.fillMaxWidth()) {
        Text(name, Modifier.weight(1f).padding(top = RiffleSpacing.m))
        IconButton(enabled = canMoveUp, onClick = onMoveUp) {
            Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.settings_summon_slot_move_up, name))
        }
        IconButton(enabled = canMoveDown, onClick = onMoveDown) {
            Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.settings_summon_slot_move_down, name))
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, stringResource(R.string.settings_summon_collection_remove, name))
        }
    }
}
