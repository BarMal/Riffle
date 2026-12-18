package com.riffle.app.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.summon.SummonAllAppsLayout
import com.riffle.core.domain.launcher.summon.SummonCategoryOrder
import com.riffle.core.domain.launcher.summon.SummonSettings

/** A change just made: [message] for the snackbar and [previous] to go back to. */
private class CategoryUndo(
    val message: String,
    val previous: SummonSettings,
)

/**
 * Settings › Summon › All apps: how the All apps ring is laid out (Alphabet or Categories), what orders a category
 * (Title or Most used) and, for Categories, the category editor. Every change can be undone from the Settings snackbar
 * (or from a line here when the page has no snackbar).
 */
@Composable
internal fun SummonAllAppsSettings(
    settings: SummonSettings,
    installed: List<InstalledApp>,
    onChange: (SummonSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pending by remember { mutableStateOf<CategoryUndo?>(null) }
    val latestChange by rememberUpdatedState(onChange)
    val apply = { message: String, next: SummonSettings ->
        pending = CategoryUndo(message, settings)
        latestChange(next)
    }
    UndoEffect(pending, onUndo = { latestChange(it.previous) }, onShown = { pending = null })
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(RiffleSpacing.l)) {
        SettingsSection(title = stringResource(R.string.summon_allapps_title)) {
            LayoutAndOrder(settings, apply)
        }
        if (settings.allAppsLayout == SummonAllAppsLayout.CATEGORIES) {
            SettingsSection(title = stringResource(R.string.summon_cat_heading)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.summon_cat_symbols),
                    subtitle = stringResource(R.string.summon_cat_symbols_subtitle),
                    checked = settings.categorySymbols,
                    onCheckedChange = { on -> latestChange(settings.copy(categorySymbols = on)) },
                )
                CategoryEditor(settings, installed, apply)
            }
        }
        if (LocalSettingsSnackbarHostState.current == null) {
            pending?.let { entry -> InlineUndo(entry) { latestChange(entry.previous) } }
        }
    }
}

@Composable
private fun LayoutAndOrder(
    settings: SummonSettings,
    apply: (String, SummonSettings) -> Unit,
) {
    val res = LocalContext.current.resources
    val alphabet = stringResource(R.string.summon_allapps_layout_alphabet)
    val categories = stringResource(R.string.summon_allapps_layout_categories)
    val title = stringResource(R.string.summon_allapps_order_title)
    val mostUsed = stringResource(R.string.summon_allapps_order_most_used)
    val layouts = listOf(SummonAllAppsLayout.ALPHABET to alphabet, SummonAllAppsLayout.CATEGORIES to categories)
    val orders = listOf(SummonCategoryOrder.TITLE to title, SummonCategoryOrder.MOST_USED to mostUsed)
    Column(
        modifier = Modifier.selectableGroup().padding(horizontal = RiffleSpacing.m),
        verticalArrangement = Arrangement.spacedBy(RiffleSpacing.xs),
    ) {
        layouts.forEach { (layout, name) ->
            SettingsRadioOptionRow(name, settings.allAppsLayout == layout, {
                apply(res.getString(R.string.summon_cat_layout_changed, name), settings.withAllAppsLayout(layout))
            })
        }
        if (settings.allAppsLayout == SummonAllAppsLayout.CATEGORIES) {
            SettingsSecondaryText(text = stringResource(R.string.summon_allapps_order_heading))
            orders.forEach { (order, name) ->
                SettingsRadioOptionRow(name, settings.categoryOrder == order, {
                    apply(res.getString(R.string.summon_cat_order_changed, name), settings.withCategoryOrder(order))
                })
            }
            SettingsSecondaryText(text = stringResource(R.string.summon_allapps_order_note))
        }
    }
}

/** Shows [entry] in the Settings snackbar with Undo, when the page has one. */
@Composable
private fun UndoEffect(
    entry: CategoryUndo?,
    onUndo: (CategoryUndo) -> Unit,
    onShown: () -> Unit,
) {
    val snackbar = LocalSettingsSnackbarHostState.current
    val undoLabel = stringResource(R.string.summon_cat_undo)
    LaunchedEffect(entry) {
        if (entry != null && snackbar != null) {
            val result =
                snackbar.showSnackbar(
                    message = entry.message,
                    actionLabel = undoLabel,
                    withDismissAction = true,
                    duration = SnackbarDuration.Long,
                )
            if (result == SnackbarResult.ActionPerformed) onUndo(entry)
            onShown()
        }
    }
}

@Composable
private fun InlineUndo(
    entry: CategoryUndo,
    onUndo: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiffleSpacing.m),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(entry.message, Modifier.weight(1f))
        TextButton(onClick = onUndo) { Text(stringResource(R.string.summon_cat_undo)) }
    }
}
