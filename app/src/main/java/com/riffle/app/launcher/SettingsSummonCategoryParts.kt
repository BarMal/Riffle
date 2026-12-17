package com.riffle.app.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.appsInOther
import com.riffle.core.domain.launcher.summon.categoryAppCount
import com.riffle.core.domain.launcher.summon.categoryFront
import com.riffle.core.domain.launcher.summon.collection
import com.riffle.core.domain.launcher.summon.summonCategorySuggestions
import com.riffle.core.domain.launcher.summon.withCategoriesSuggested

private const val OTHER_SHOWN = 24

/** One root category: its header (name, count, how many fall behind More) and, when open, its panel. */
@Composable
internal fun RootCategory(
    id: SummonCollectionId,
    tint: Color,
    env: CategoryEditorEnv,
    state: CategoryEditorState,
) {
    val name = env.settings.collection(id)?.name ?: return
    val open = env.path.firstOrNull() == id
    val count = env.settings.categoryAppCount(id, env.installed)
    val behind = env.settings.categoryFront(id, env.entries).behind.size
    val apps = pluralStringResource(R.plurals.summon_cat_note_apps, count, count)
    val note = if (behind > 0) stringResource(R.string.summon_cat_note_behind, apps, behind) else apps
    CategoryHeader(name, note, tint, open) {
        state.path = if (open) emptyList() else listOf(id)
        state.selected = null
    }
    if (open) {
        Column(Modifier.padding(start = RiffleSpacing.s, bottom = RiffleSpacing.s)) {
            CategoryPanel(id, 0, tint, env)
        }
    }
}

@Composable
private fun CategoryHeader(
    name: String,
    note: String,
    tint: Color,
    open: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .selectable(selected = open, role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(start = RiffleSpacing.s).size(28.dp).background(tint, CircleShape))
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The apps in no category: where an app starts from before it is moved into one. Hidden when there are none. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OtherCategory(
    env: CategoryEditorEnv,
    state: CategoryEditorState,
) {
    val other = remember(env.settings, env.entries) { env.settings.appsInOther(env.entries) }
    if (other.isEmpty()) return
    var showAll by rememberSaveable { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.outlineVariant
    val note = pluralStringResource(R.plurals.summon_cat_note_apps, other.size, other.size)
    CategoryHeader(stringResource(R.string.summon_cat_other), note, tint, state.otherOpen) {
        state.otherOpen = !state.otherOpen
    }
    if (!state.otherOpen) return
    FlowRow(
        modifier = Modifier.padding(start = RiffleSpacing.s, bottom = RiffleSpacing.s),
        horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
        verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
    ) {
        other.take(if (showAll) other.size else OTHER_SHOWN).forEach { entry ->
            val picked = env.selected == entry.identity
            CategoryChip(
                text = entry.label,
                description = stringResource(R.string.summon_cat_chip_other_desc, entry.label),
                tint = tint,
                solid = false,
                selected = picked,
                onClick = { env.actions.select(if (picked) null else entry.identity) },
            )
        }
        if (!showAll && other.size > OTHER_SHOWN) {
            val more = stringResource(R.string.summon_cat_show_more, other.size - OTHER_SHOWN)
            CategoryChip(more, more, tint, solid = false, selected = false, onClick = { showAll = true })
        }
    }
}

/** "+ Category" among the roots, and, until there are any, "Suggest categories". */
@Composable
internal fun EditorButtons(
    env: CategoryEditorEnv,
    installed: List<InstalledApp>,
    state: CategoryEditorState,
    apply: (String, SummonSettings) -> Unit,
) {
    val res = LocalContext.current.resources
    val groups = remember(installed) { summonCategorySuggestions(installed) }
    val canSuggest = env.settings.categoryRoots.isEmpty() && groups.isNotEmpty()
    Row(horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
        TextButton(onClick = { state.addingTo = "" }) { Text(stringResource(R.string.summon_cat_add)) }
        if (canSuggest) {
            TextButton(
                onClick = {
                    apply(
                        res.getString(R.string.summon_cat_suggested, groups.size),
                        env.settings.withCategoriesSuggested(groups),
                    )
                },
            ) { Text(stringResource(R.string.summon_cat_suggest)) }
        }
    }
}
