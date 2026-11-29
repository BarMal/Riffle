package com.riffle.app.launcher.summon

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.GlassSurface
import com.riffle.app.launcher.LABEL_TEXT_SHADOW
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.SummonAddDialog
import com.riffle.app.launcher.SummonCollectionEditor
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.app.launcher.rememberSummonSlotLabel
import com.riffle.core.domain.launcher.apps.AppShortcutsByApp
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.home.HomeLayout
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonDestination
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.collection
import com.riffle.core.domain.launcher.summon.itemsIn
import com.riffle.core.domain.launcher.summon.withItemReplacedIn
import com.riffle.core.domain.launcher.summon.withNewCollection
import com.riffle.core.domain.launcher.summon.withSlotIn
import com.riffle.core.domain.launcher.summon.withoutItemIn
import java.util.UUID
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val EDIT_ITEM_SIZE: Dp = 76.dp
private val EDIT_ICON_SIZE: Dp = 44.dp
private const val EDIT_RING_FRACTION = 0.34f
private const val EDIT_RING_CENTRE_Y = 0.55f
private const val FULL_TURN_DEGREES = 360f
private const val TOP_DEGREES = -90f

/**
 * Summon's ring laid out for editing: the level showing (the ring, or a collection opened from it) with each item's
 * remove badge, a "+" to add to it, and a path back up. Tapping a collection opens it; tapping an app opens its Change
 * icon sheet (its icon and name). Edits are saved as they are made.
 */
@Composable
internal fun SummonRingEditor(
    summon: SummonSettings,
    layout: HomeLayout,
    installed: List<InstalledApp>,
    appShortcuts: AppShortcutsByApp,
    appIconLoader: AppIconLoader,
    onAction: (LauncherShellAction) -> Unit,
    onClose: () -> Unit,
) {
    var path by rememberSaveable { mutableStateOf(listOf<String>()) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingCollection by rememberSaveable { mutableStateOf(false) }
    var editingShortcut by rememberSaveable { mutableStateOf<Int?>(null) }
    val open = path.lastOrNull()?.let(::SummonCollectionId)?.takeIf { summon.collection(it) != null }
    val destination = open?.let(SummonDestination::InCollection) ?: SummonDestination.Ring
    val set: (SummonSettings) -> Unit = { onAction(LauncherShellAction.SetSummonSettings(it)) }
    val label = rememberSummonSlotLabel(layout, installed, summon.collections)
    val newName = stringResource(R.string.settings_summon_collection_new_name, summon.collections.size + 1)
    BackHandler { if (path.isEmpty()) onClose() else path = path.dropLast(1) }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EditorBar(
            title =
                listOf(stringResource(R.string.summon_editor_ring)) +
                    path.mapNotNull { id ->
                        summon.collection(SummonCollectionId(id))?.name
                    },
            inCollection = open != null,
            onBack = { path = path.dropLast(1) },
            onEditCollection = { editingCollection = true },
            onNewCollection = {
                val id = SummonCollectionId(UUID.randomUUID().toString())
                set(summon.withNewCollection(id, newName).withSlotIn(destination, SummonSlot.Collection(id)))
            },
            onDone = onClose,
        )
        EditorRing(
            items = summon.itemsIn(destination),
            label = label,
            appIconLoader = appIconLoader,
            onOpen = { index, slot ->
                when (slot) {
                    is SummonSlot.Collection -> path = path + slot.id.value
                    is SummonSlot.App -> onAction(LauncherShellAction.OpenChangeIcon(slot.identity, label(slot)))
                    is SummonSlot.Shortcut -> if (slot.shortcut !is SummonShortcut.Launcher) editingShortcut = index
                    else -> Unit
                }
            },
            onRemove = { index -> set(summon.withoutItemIn(destination, index)) },
            onAdd = { adding = true },
        )
    }
    if (adding) {
        SummonAddDialog(
            title = stringResource(R.string.summon_editor_add),
            choices = levelChoices(summon, open, layout, installed, appShortcuts),
            label = label,
            onAdd = { slot -> set(summon.withSlotIn(destination, slot)) },
        ) { adding = false }
    }
    editingShortcut?.let { index ->
        ShortcutEditor(
            slot = summon.itemsIn(destination).getOrNull(index) as? SummonSlot.Shortcut,
            onSave = { set(summon.withItemReplacedIn(destination, index, SummonSlot.Shortcut(it))) },
            onDismiss = { editingShortcut = null },
        )
    }
    val editing = open?.let(summon::collection)
    if (editingCollection && editing != null) {
        SummonCollectionEditor(
            collection = editing,
            summon = summon,
            installed = installed,
            appShortcuts = appShortcuts,
            label = label,
            set = set,
            onDismiss = { editingCollection = false },
        )
    }
}

private const val SCRIM_ALPHA = 0.55f

/** What can be added to the level showing: the ring's choices, or the open collection's. */
private fun levelChoices(
    summon: SummonSettings,
    open: SummonCollectionId?,
    layout: HomeLayout,
    installed: List<InstalledApp>,
    appShortcuts: AppShortcutsByApp,
): SummonAddChoices =
    if (open == null) {
        summonAddChoices(summon, layout, installed, appShortcuts)
    } else {
        summonCollectionAddChoices(summon, open, installed, appShortcuts)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorBar(
    title: List<String>,
    inCollection: Boolean,
    onBack: () -> Unit,
    onEditCollection: () -> Unit,
    onNewCollection: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(RiffleSpacing.l),
        verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
    ) {
        Text(
            title.joinToString(" › "),
            style = MaterialTheme.typography.titleLarge.copy(shadow = LABEL_TEXT_SHADOW),
            color = Color.White,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
            verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
        ) {
            if (inCollection) {
                FilledTonalButton(onClick = onBack) { Text(stringResource(R.string.menu_back)) }
                FilledTonalButton(onClick = onEditCollection) {
                    Text(stringResource(R.string.settings_summon_collection_edit))
                }
            }
            FilledTonalButton(
                onClick = onNewCollection,
            ) { Text(stringResource(R.string.settings_summon_collection_new)) }
            FilledTonalButton(onClick = onDone) { Text(stringResource(R.string.action_done)) }
        }
    }
}

/** The level's items around a ring, then a "+" to add one; each item can be opened or removed. */
@Composable
private fun EditorRing(
    items: List<SummonSlot>,
    label: (SummonSlot) -> String,
    appIconLoader: AppIconLoader,
    onOpen: (Int, SummonSlot) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val radius = min(widthPx, heightPx) * EDIT_RING_FRACTION
        val half = with(density) { (EDIT_ITEM_SIZE / 2).toPx() }
        val count = items.size + 1

        fun place(index: Int): IntOffset {
            val angle = Math.toRadians((TOP_DEGREES + FULL_TURN_DEGREES * index / count).toDouble())
            return IntOffset(
                (widthPx / 2 + radius * cos(angle) - half).roundToInt(),
                (heightPx * EDIT_RING_CENTRE_Y + radius * sin(angle) - half).roundToInt(),
            )
        }
        items.forEachIndexed { index, slot ->
            EditorItem(
                slot = slot,
                name = label(slot),
                appIconLoader = appIconLoader,
                onOpen = { onOpen(index, slot) },
                onRemove = { onRemove(index) },
                modifier = Modifier.offset { place(index) },
            )
        }
        val addLabel = stringResource(R.string.summon_editor_add)
        GlassSurface(
            modifier =
                Modifier
                    .offset { place(items.size) }
                    .size(EDIT_ITEM_SIZE)
                    .clickable(onClick = onAdd)
                    .semantics { contentDescription = addLabel },
            weight = GlassWeight.Regular,
            shape = CircleShape,
        ) {
            Box(Modifier.size(EDIT_ITEM_SIZE), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, contentDescription = null)
            }
        }
    }
}

@Composable
private fun EditorItem(
    slot: SummonSlot,
    name: String,
    appIconLoader: AppIconLoader,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier,
) {
    Box(modifier.width(EDIT_ITEM_SIZE)) {
        Column(
            Modifier.fillMaxWidth().clickable(onClick = onOpen),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(EDIT_ITEM_SIZE), contentAlignment = Alignment.Center) {
                val shortcutApp = (slot as? SummonSlot.Shortcut)?.shortcut?.iconApp()
                if (slot is SummonSlot.App) {
                    LauncherAppIcon(slot.identity, name, appIconLoader, Modifier.size(EDIT_ICON_SIZE))
                } else if (shortcutApp != null) {
                    LauncherAppIcon(shortcutApp, name, appIconLoader, Modifier.size(EDIT_ICON_SIZE))
                } else if (slot is SummonSlot.Shortcut) {
                    GlassSurface(weight = GlassWeight.Thin, shape = CircleShape) {
                        Box(Modifier.size(EDIT_ICON_SIZE), contentAlignment = Alignment.Center) {
                            Icon(slot.shortcut.glyph(), contentDescription = null)
                        }
                    }
                } else {
                    GlassSurface(weight = GlassWeight.Thin, shape = CircleShape) {
                        Box(Modifier.size(EDIT_ICON_SIZE), contentAlignment = Alignment.Center) {
                            Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Text(
                name,
                style = MaterialTheme.typography.labelMedium.copy(shadow = LABEL_TEXT_SHADOW),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-12).dp)) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.summon_editor_remove, name),
                tint = Color.White,
            )
        }
    }
}

/** The form for the directions or link being edited, saving it back where it stands. */
@Composable
private fun ShortcutEditor(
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
