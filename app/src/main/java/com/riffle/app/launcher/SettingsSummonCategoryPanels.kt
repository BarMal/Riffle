package com.riffle.app.launcher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.SummonAppEntry
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.categoryAppCount
import com.riffle.core.domain.launcher.summon.categoryFront
import com.riffle.core.domain.launcher.summon.collection

private val CHIP_MIN_HEIGHT = 48.dp
private val CHIP_BORDER = 2.dp

/** What the editor's panels act with. */
internal class CategoryEditorActions(
    val open: (List<SummonCollectionId>) -> Unit,
    val select: (AppIdentity?) -> Unit,
    val add: (SummonCollectionId) -> Unit,
    val rename: (SummonCollectionId) -> Unit,
    val delete: (SummonCollectionId) -> Unit,
)

/** What the editor's panels draw from. */
internal class CategoryEditorEnv(
    val settings: SummonSettings,
    val entries: List<SummonAppEntry>,
    val path: List<SummonCollectionId>,
    val selected: AppIdentity?,
    val actions: CategoryEditorActions,
) {
    val labels: Map<AppIdentity, String> = entries.associate { it.identity to it.label }
    val installed: Set<AppIdentity> = labels.keys
}

/** A chip: solid when [solid], outlined in [tint] otherwise, and the app picked for a move stands out. */
@Composable
internal fun CategoryChip(
    text: String,
    description: String,
    tint: Color,
    solid: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val fill =
        when {
            selected -> colors.inverseSurface
            solid -> tint
            else -> Color.Transparent
        }
    val ink = if (selected) colors.inverseOnSurface else colors.onSurface
    val selectedLabel = stringResource(R.string.summon_cat_chip_selected)
    Surface(
        modifier =
            modifier
                .heightIn(min = CHIP_MIN_HEIGHT)
                .semantics {
                    contentDescription = description
                    if (selected) stateDescription = selectedLabel
                }
                .selectable(selected = selected, role = Role.Button, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = fill,
        contentColor = ink,
        border = BorderStroke(CHIP_BORDER, if (selected) colors.primary else tint),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = RiffleSpacing.m, vertical = RiffleSpacing.m),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Category [id], open: its items as chips (solid up front, outlined behind More), a "+ Category" chip, rename and
 * delete, and below them the next open category inside it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryPanel(
    id: SummonCollectionId,
    depth: Int,
    tint: Color,
    env: CategoryEditorEnv,
) {
    val name = env.settings.collection(id)?.name ?: return
    val front = env.settings.categoryFront(id, env.entries)
    val inner = env.path.getOrNull(depth + 1)
    Column(verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
            verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
        ) {
            front.front.forEach { SlotChip(it, true, depth, tint, env) }
            front.behind.forEach { SlotChip(it, false, depth, tint, env) }
            CategoryChip(
                text = stringResource(R.string.summon_cat_add),
                description = stringResource(R.string.summon_cat_add),
                tint = tint,
                solid = false,
                selected = false,
                onClick = { env.actions.add(id) },
            )
        }
        Row {
            val renameDescription = stringResource(R.string.summon_cat_rename_desc, name)
            val deleteDescription = stringResource(R.string.summon_cat_delete_desc, name)
            TextButton(
                onClick = { env.actions.rename(id) },
                modifier = Modifier.semantics { contentDescription = renameDescription },
            ) { Text(stringResource(R.string.summon_cat_rename)) }
            TextButton(
                onClick = { env.actions.delete(id) },
                modifier = Modifier.semantics { contentDescription = deleteDescription },
            ) { Text(stringResource(R.string.summon_cat_delete)) }
        }
        if (inner != null) NestedPanel(inner, depth + 1, tint, env)
    }
}

@Composable
private fun NestedPanel(
    id: SummonCollectionId,
    depth: Int,
    tint: Color,
    env: CategoryEditorEnv,
) {
    val name = env.settings.collection(id)?.name ?: return
    val empty = env.settings.categoryAppCount(id, env.installed) == 0
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, tint),
    ) {
        Column(Modifier.padding(RiffleSpacing.s), verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
            val title = if (empty) R.string.summon_cat_inside_empty else R.string.summon_cat_inside
            Text(
                text = stringResource(title, name),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CategoryPanel(id, depth, tint, env)
        }
    }
}

@Composable
private fun SlotChip(
    slot: SummonSlot,
    front: Boolean,
    depth: Int,
    tint: Color,
    env: CategoryEditorEnv,
) {
    when (slot) {
        is SummonSlot.App -> {
            val label = env.labels[slot.identity] ?: return
            val picked = env.selected == slot.identity
            val where = if (front) R.string.summon_cat_chip_front_desc else R.string.summon_cat_chip_behind_desc
            val description = stringResource(where, label)
            CategoryChip(
                text = label,
                description = description,
                tint = tint,
                solid = front,
                selected = picked,
                onClick = { env.actions.select(if (picked) null else slot.identity) },
            )
        }
        is SummonSlot.Collection -> NestedChip(slot.id, depth, tint, env)
        else -> Unit
    }
}

@Composable
private fun NestedChip(
    id: SummonCollectionId,
    depth: Int,
    tint: Color,
    env: CategoryEditorEnv,
) {
    val name = env.settings.collection(id)?.name ?: return
    val count = env.settings.categoryAppCount(id, env.installed)
    val isOpen = env.path.getOrNull(depth + 1) == id
    CategoryChip(
        text = stringResource(R.string.summon_cat_chip_nested, name, count),
        description = stringResource(R.string.summon_cat_chip_nested_desc, name, count),
        tint = tint,
        solid = false,
        selected = isOpen,
        onClick = { env.actions.open(env.path.take(depth + 1) + if (isOpen) emptyList() else listOf(id)) },
    )
}
