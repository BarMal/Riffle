package com.riffle.app.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.summon.SummonAddStatus
import com.riffle.app.launcher.summon.SummonAddTarget
import com.riffle.core.domain.launcher.apps.AppShortcut
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.cards.AppStageId
import com.riffle.core.domain.launcher.home.LauncherItemId

@Composable
fun AppList(
    apps: List<InstalledApp>,
    emptyText: String,
    context: AppListContext,
    modifier: Modifier = Modifier,
    showSections: Boolean = false,
    showInlineActions: Boolean = true,
) {
    if (apps.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showSections) {
                AppDrawerSections.from(apps).forEach { section ->
                    item(key = "section:${section.title}") {
                        AppDrawerSectionHeader(title = section.displayTitle)
                    }
                    appRows(
                        apps = section.apps,
                        context = context,
                        showInlineActions = showInlineActions,
                    )
                }
            } else {
                appRows(
                    apps = apps,
                    context = context,
                    showInlineActions = showInlineActions,
                )
            }
        }
    }
}

private fun LazyListScope.appRows(
    apps: List<InstalledApp>,
    context: AppListContext,
    showInlineActions: Boolean,
) {
    items(
        items = apps,
        key = { app -> app.drawerKey },
    ) { app ->
        AppDrawerRow(
            state = app.drawerRowState(context, showInlineActions),
            appIconLoader = context.appIconLoader,
            onAction = context.onAction,
        )
    }
}

@Composable
private fun AppDrawerSectionHeader(title: String) {
    Text(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 2.dp),
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun AppDrawerRow(
    state: AppDrawerRowState,
    appIconLoader: AppIconLoader,
    onAction: (LauncherShellAction) -> Unit,
) {
    val app = state.app
    val isMenuExpanded = remember(app.identity) { mutableStateOf(false) }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .libraryHomeDrag(app, state.homeDrag) { isMenuExpanded.value = false }
                .combinedClickable(
                    onClick = { onAction(LauncherShellAction.LaunchApp(app.identity)) },
                    onLongClick = {
                        state.haptics.longPress()
                        isMenuExpanded.value = true
                    },
                    onLongClickLabel = "Show ${app.label} actions",
                )
                .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LauncherAppIcon(
            identity = app.identity,
            label = app.label,
            iconLoader = appIconLoader,
            modifier = Modifier.launcherIconSize(),
            shape = CircleShape,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
            Text(
                text = app.drawerSubtitle(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }
        if (state.notificationCount > 0) {
            Text(
                text = state.notificationCount.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (state.showInlineActions) {
            AppDrawerRowActions(
                state = state,
                isMenuExpanded = isMenuExpanded.value,
                onMenuExpandedChange = { isExpanded -> isMenuExpanded.value = isExpanded },
                onAction = onAction,
            )
        } else {
            AppDrawerRowOverflowMenu(
                state = state,
                isExpanded = isMenuExpanded.value,
                onExpandedChange = { isExpanded -> isMenuExpanded.value = isExpanded },
                showButton = false,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun AppDrawerRowActions(
    state: AppDrawerRowState,
    isMenuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onAction: (LauncherShellAction) -> Unit,
) {
    TextButton(
        enabled = !state.isOnHome,
        onClick = { onAction(LauncherShellAction.AddAppToHome(state.app)) },
    ) {
        Text(text = if (state.isOnHome) "Added" else "Add")
    }
    TextButton(
        onClick = {
            when (state.dockItemId) {
                null -> onAction(LauncherShellAction.AddAppToDock(state.app))
                else -> onAction(LauncherShellAction.RemoveDockShortcut(state.dockItemId))
            }
        },
    ) {
        Text(text = if (state.dockItemId == null) "Dock" else "Undock")
    }
    TextButton(
        onClick = {
            when (state.floatingDockItemId) {
                null -> onAction(LauncherShellAction.AddAppToFloatingDock(state.app))
                else -> onAction(LauncherShellAction.RemoveFloatingDockShortcut(state.floatingDockItemId))
            }
        },
    ) {
        Text(text = if (state.floatingDockItemId == null) "Float" else "Unfloat")
    }
    AppDrawerRowOverflowMenu(
        state = state,
        isExpanded = isMenuExpanded,
        onExpandedChange = onMenuExpandedChange,
        showButton = true,
        onAction = onAction,
    )
}

@Composable
internal fun AppDrawerRowOverflowMenu(
    state: AppDrawerRowState,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    showButton: Boolean,
    onAction: (LauncherShellAction) -> Unit,
) {
    val page = remember(state.app.identity) { mutableStateOf(AppDrawerMenuPage.MAIN) }

    Box {
        if (showButton) {
            IconButton(onClick = { onExpandedChange(true) }) {
                Text(text = "...")
            }
        }
        RiffleContextMenu(
            expanded = isExpanded,
            onDismissRequest = {
                page.value = AppDrawerMenuPage.MAIN
                onExpandedChange(false)
            },
        ) {
            val closeTo: (Boolean) -> Unit = { expanded ->
                if (!expanded) page.value = AppDrawerMenuPage.MAIN
                onExpandedChange(expanded)
            }
            when (page.value) {
                AppDrawerMenuPage.SHORTCUTS ->
                    AppDrawerShortcutMenuItems(
                        items = state.shortcutItems,
                        onAction = onAction,
                        onBack = { page.value = AppDrawerMenuPage.MAIN },
                        onExpandedChange = closeTo,
                    )
                AppDrawerMenuPage.SUMMON ->
                    SummonAddMenuItems(
                        targets = state.summonTargets,
                        onAction = onAction,
                        onBack = { page.value = AppDrawerMenuPage.MAIN },
                        onExpandedChange = closeTo,
                    )
                AppDrawerMenuPage.MAIN ->
                    AppDrawerMainMenuItems(
                        state = state,
                        onAction = onAction,
                        onOpenShortcuts = { page.value = AppDrawerMenuPage.SHORTCUTS },
                        onOpenSummon = { page.value = AppDrawerMenuPage.SUMMON },
                        onExpandedChange = onExpandedChange,
                    )
            }
        }
    }
}

@Composable
private fun AppDrawerMainMenuItems(
    state: AppDrawerRowState,
    onAction: (LauncherShellAction) -> Unit,
    onOpenShortcuts: () -> Unit,
    onOpenSummon: () -> Unit,
    onExpandedChange: (Boolean) -> Unit,
) {
    // The app's own shortcuts lead the menu, up to four of them as rows of their own. The row after them holds the
    // rest and what each shortcut can be added to (Home, the floating Dock), so no action is lost.
    state.shortcutItems.take(INLINE_APP_SHORTCUT_LIMIT).forEach { item ->
        AppDrawerRowMenuItem(
            text = item.shortcut.menuLabel,
            enabled = item.shortcut.enabled,
            onClick = { onAction(LauncherShellAction.LaunchAppShortcut(item.shortcut)) },
            onExpandedChange = onExpandedChange,
        )
    }
    if (state.shortcutItems.isNotEmpty()) {
        DropdownMenuItem(
            text = { Text(text = stringResource(R.string.menu_more_shortcut_actions)) },
            trailingIcon = { Text(text = "›") },
            onClick = onOpenShortcuts,
        )
    }
    if (state.summonTargets.isNotEmpty()) {
        DropdownMenuItem(
            text = { Text(text = stringResource(R.string.menu_add_to_summon)) },
            trailingIcon = { Text(text = "›") },
            onClick = onOpenSummon,
        )
    }
    AppDrawerRowMenuItem(
        text =
            stringResource(if (state.isOnHome) R.string.menu_added_to_home else R.string.menu_add_to_home),
        enabled = !state.isOnHome,
        onClick = { onAction(LauncherShellAction.AddAppToHome(state.app)) },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text =
            stringResource(
                if (state.dockItemId == null) R.string.menu_add_to_dock else R.string.menu_remove_from_dock,
            ),
        onClick = {
            when (state.dockItemId) {
                null -> onAction(LauncherShellAction.AddAppToDock(state.app))
                else -> onAction(LauncherShellAction.RemoveDockShortcut(state.dockItemId))
            }
        },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text =
            stringResource(
                if (state.floatingDockItemId == null) {
                    R.string.menu_add_to_floating_dock
                } else {
                    R.string.menu_remove_from_floating_dock
                },
            ),
        onClick = {
            when (state.floatingDockItemId) {
                null -> onAction(LauncherShellAction.AddAppToFloatingDock(state.app))
                else -> onAction(LauncherShellAction.RemoveFloatingDockShortcut(state.floatingDockItemId))
            }
        },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text = stringResource(R.string.menu_app_info),
        onClick = { onAction(LauncherShellAction.OpenAppInfo(state.app.identity)) },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text = stringResource(R.string.menu_change_icon),
        onClick = { onAction(LauncherShellAction.OpenChangeIcon(state.app.identity, state.app.label)) },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text = stringResource(R.string.menu_hide_app),
        onClick = { onAction(LauncherShellAction.HideApp(state.app.identity)) },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text = stringResource(R.string.menu_uninstall),
        onClick = { onAction(LauncherShellAction.UninstallApp(state.app.identity)) },
        onExpandedChange = onExpandedChange,
    )
}

@Composable
private fun AppDrawerShortcutMenuItems(
    items: List<AppDrawerShortcutMenuItem>,
    onAction: (LauncherShellAction) -> Unit,
    onBack: () -> Unit,
    onExpandedChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = stringResource(R.string.menu_back)) },
        onClick = onBack,
    )
    items.forEach { item ->
        AppDrawerShortcutMenuItemActions(item, onAction, onExpandedChange)
    }
}

@Composable
private fun AppDrawerShortcutMenuItemActions(
    item: AppDrawerShortcutMenuItem,
    onAction: (LauncherShellAction) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
) {
    AppDrawerRowMenuItem(
        text = item.shortcut.menuLabel,
        enabled = item.shortcut.enabled,
        onClick = { onAction(LauncherShellAction.LaunchAppShortcut(item.shortcut)) },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text = item.addLabel,
        enabled = item.shortcut.enabled && !item.isOnHome,
        onClick = { onAction(LauncherShellAction.AddAppShortcutToHome(item.shortcut)) },
        onExpandedChange = onExpandedChange,
    )
    AppDrawerRowMenuItem(
        text = item.floatingDockLabel,
        enabled = item.shortcut.enabled,
        onClick = {
            when (item.floatingDockItemId) {
                null -> onAction(LauncherShellAction.AddAppShortcutToFloatingDock(item.shortcut))
                else -> onAction(LauncherShellAction.RemoveFloatingDockShortcut(item.floatingDockItemId))
            }
        },
        onExpandedChange = onExpandedChange,
    )
}

@Composable
private fun AppDrawerRowMenuItem(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onExpandedChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = text) },
        enabled = enabled,
        onClick = {
            onExpandedChange(false)
            onClick()
        },
    )
}

internal val InstalledApp.drawerKey: String
    get() = "${identity.profile.id.value}:${identity.packageName.value}/${identity.activityName.value}"

internal val InstalledApp.stageId: AppStageId
    get() = AppStageId(identity.packageName, identity.profile.id)

private val AppShortcut.menuLabel: String
    get() = longLabel ?: shortLabel

internal data class AppDrawerShortcutMenuItem(
    val shortcut: AppShortcut,
    val isOnHome: Boolean,
    val floatingDockItemId: LauncherItemId?,
) {
    val addLabel: String
        get() = if (isOnHome) "Added ${shortcut.menuLabel}" else "Add ${shortcut.menuLabel}"

    val floatingDockLabel: String
        get() =
            if (floatingDockItemId == null) {
                "Float ${shortcut.menuLabel}"
            } else {
                "Unfloat ${shortcut.menuLabel}"
            }
}

internal data class AppDrawerRowState(
    val app: InstalledApp,
    val isOnHome: Boolean,
    val dockItemId: LauncherItemId?,
    val floatingDockItemId: LauncherItemId?,
    val notificationCount: Int,
    val shortcutItems: List<AppDrawerShortcutMenuItem>,
    val showInlineActions: Boolean,
    val haptics: LauncherHaptics,
    /** The Library's drag to Home for this app: null when it is not offered or the app is on Home already. */
    val homeDrag: LibraryHomeDrag? = null,
    /** Where the app could go on Summon's ring, while Summon is on; empty otherwise. */
    val summonTargets: List<SummonAddTarget> = emptyList(),
)

private enum class AppDrawerMenuPage { MAIN, SHORTCUTS, SUMMON }

/** The "Add to the ring" page: the ring and each collection, nested; full or already-holding places are disabled. */
@Composable
private fun SummonAddMenuItems(
    targets: List<SummonAddTarget>,
    onAction: (LauncherShellAction) -> Unit,
    onBack: () -> Unit,
    onExpandedChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = stringResource(R.string.menu_back)) },
        leadingIcon = { Text(text = "‹") },
        onClick = onBack,
    )
    val ring = stringResource(R.string.menu_summon_ring)
    targets.forEach { target ->
        val place = if (target.path.isEmpty()) ring else target.path.joinToString(" › ")
        val label =
            when (target.status) {
                SummonAddStatus.AVAILABLE -> place
                SummonAddStatus.ADDED -> stringResource(R.string.menu_summon_added, place)
                SummonAddStatus.FULL -> stringResource(R.string.menu_summon_full, place)
            }
        AppDrawerRowMenuItem(
            text = label,
            enabled = target.action != null,
            onClick = { target.action?.let(onAction) },
            onExpandedChange = onExpandedChange,
        )
    }
}
