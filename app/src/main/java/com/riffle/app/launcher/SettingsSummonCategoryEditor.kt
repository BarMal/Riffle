package com.riffle.app.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.summon.SummonAppEntry
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonSettings
import com.riffle.core.domain.launcher.summon.categoriesIn
import com.riffle.core.domain.launcher.summon.categoryPathTo
import com.riffle.core.domain.launcher.summon.collection
import com.riffle.core.domain.launcher.summon.withAppInCategory
import com.riffle.core.domain.launcher.summon.withoutCategory

private const val RING_ROOTS = 7
private const val RING_PLACES = 8

/**
 * The arrangement of the collections All apps shows: its top collections as one list, each opening in place to its
 * items as chips; tap an app, then pick where it goes on a small ring. [onEdit] opens the collection editor on
 * one. Every change goes through [apply] with a sentence for the Undo.
 */
@Composable
internal fun CategoryEditor(
    settings: SummonSettings,
    installed: List<InstalledApp>,
    apply: (String, SummonSettings) -> Unit,
    onEdit: ((SummonCollectionId) -> Unit)? = null,
) {
    val state = rememberCategoryEditorState()
    val entries = remember(installed) { installed.filter { it.enabled }.map { SummonAppEntry(it.identity, it.label) } }
    val selected = entries.firstOrNull { it.identity.toString() == state.selected }?.identity
    val actions = rememberCategoryActions(state, settings, apply, onEdit)
    val env = CategoryEditorEnv(settings, entries, state.path, selected, actions)
    val tints = categoryTints()
    val roots = settings.categoriesIn(null)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiffleSpacing.m),
        verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
    ) {
        SettingsSecondaryText(text = stringResource(R.string.summon_cat_hint))
        roots.forEachIndexed { index, id -> RootCategory(id, tints[index % tints.size], env, state) }
        if (roots.isEmpty()) SettingsSecondaryText(text = stringResource(R.string.summon_cat_empty))
        OtherCategory(env, state)
        EditorButtons(env, installed, state, apply)
        MoveArea(env, state, roots, tints, apply)
    }
    CategoryDialogs(settings, state, apply)
}

@Composable
private fun rememberCategoryActions(
    state: CategoryEditorState,
    settings: SummonSettings,
    apply: (String, SummonSettings) -> Unit,
    onEdit: ((SummonCollectionId) -> Unit)?,
): CategoryEditorActions {
    val res = LocalContext.current.resources
    return CategoryEditorActions(
        open = { path ->
            state.path = path
            state.selected = null
        },
        select = { app ->
            state.selected = app?.toString()
            state.into = null
        },
        add = { state.addingTo = it.value },
        // The collection editor, where there is one: name, icon, contents and where it shows, all in one place.
        rename = { id -> if (onEdit != null) onEdit(id) else state.renaming = id.value },
        delete = { id ->
            val name = settings.collection(id)?.name.orEmpty()
            state.path = state.path.takeWhile { it != id }
            apply(res.getString(R.string.summon_cat_deleted, name), settings.withoutCategory(id))
        },
    )
}

@Composable
private fun categoryTints(): List<Color> {
    val colors = MaterialTheme.colorScheme
    return listOf(
        colors.primaryContainer,
        colors.secondaryContainer,
        colors.tertiaryContainer,
        colors.errorContainer,
        colors.surfaceVariant,
        colors.surfaceContainerHighest,
    )
}

/** The places the move ring offers: the roots (and Other) first, then, once one is asked about, it and its insides. */
private fun moveTargets(
    env: CategoryEditorEnv,
    roots: List<SummonCollectionId>,
    into: SummonCollectionId?,
    tints: List<Color>,
    other: String,
    describe: (String) -> String,
): List<CategoryMoveTarget> {
    val settings = env.settings

    fun target(
        id: SummonCollectionId?,
        tint: Color,
    ): CategoryMoveTarget {
        val name = id?.let { settings.collection(it)?.name } ?: other
        return CategoryMoveTarget(id, name, tint, describe(name))
    }
    return if (into == null) {
        roots.take(RING_ROOTS).mapIndexed { index, id -> target(id, tints[index % tints.size]) } +
            target(null, tints.last())
    } else {
        val root = settings.categoryPathTo(into).firstOrNull()
        val tint = tints[roots.indexOf(root).coerceAtLeast(0) % tints.size]
        (listOf(into) + settings.categoriesIn(into)).take(RING_PLACES).map { target(it, tint) }
    }
}

/** With an app selected, the move ring, scrolled into view; otherwise a line saying how to start. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoveArea(
    env: CategoryEditorEnv,
    state: CategoryEditorState,
    roots: List<SummonCollectionId>,
    tints: List<Color>,
    apply: (String, SummonSettings) -> Unit,
) {
    val app = env.selected
    if (app == null) {
        SettingsSecondaryText(text = stringResource(R.string.summon_cat_idle))
        return
    }
    val res = LocalContext.current.resources
    val label = env.labels[app].orEmpty()
    val into = state.into
    val other = stringResource(R.string.summon_cat_other)
    val settings = env.settings
    val targets = moveTargets(env, roots, into, tints, other) { res.getString(R.string.summon_cat_move_target, it) }
    val move = { id: SummonCollectionId? ->
        val next = settings.withAppInCategory(app, id)
        val name = id?.let { settings.collection(it)?.name } ?: other
        apply(res.getString(R.string.summon_cat_moved, label, name), next)
        state.selected = null
        state.into = null
        state.path = id?.let(next::categoryPathTo).orEmpty()
    }
    val title =
        into?.let { res.getString(R.string.summon_cat_move_where, label, settings.collection(it)?.name.orEmpty()) }
            ?: res.getString(R.string.summon_cat_move_to, label)
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(app, into) { requester.bringIntoView() }
    CategoryMoveRing(
        modifier = Modifier.bringIntoViewRequester(requester),
        title = title,
        targets = targets,
        cancelLabel = stringResource(R.string.summon_cat_move_cancel_short),
        cancelDescription = stringResource(R.string.summon_cat_move_cancel),
        onPick = { target ->
            val id = target.id
            if (id != null && id != into && settings.categoriesIn(id).isNotEmpty()) state.into = id else move(id)
        },
        onCancel = {
            state.selected = null
            state.into = null
        },
    )
}
