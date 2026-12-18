package com.riffle.app.launcher.summon

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.GlassSurface
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.SettingsPage
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.settings.EffectiveFeatures

private val MENU_MAX_WIDTH = 420.dp
private val MENU_ICON_SIZE = 44.dp
private val MIN_TOUCH = 48.dp
private val TILE_SHAPE = RoundedCornerShape(16.dp)
private const val TILES_PER_ROW = 4

/** One thing the menu lists with an icon: what draws it, what it is called, what it says, and what it runs. */
internal class SummonMenuTile(
    val entry: SummonEntry,
    val label: String,
    val spoken: String,
    val action: LauncherShellAction,
)

/** A place the menu goes to, or a thing it sets up. */
private class MenuLink(
    val label: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * Summon's menu: a tap on Home (or a hold released where it started) opens it. It is the non-gesture route to
 * everything the ring holds, and the way to Search, the Library, the Stream, Summon's settings, all of Settings, and
 * out of Summon. It reads in three parts: what is on the ring (icons), where to go, and what to set up. A place the
 * ring already holds is not listed twice. A tap outside closes it.
 */
@Composable
internal fun SummonMenu(
    model: SummonRingModel,
    features: EffectiveFeatures,
    appIconLoader: AppIconLoader,
    onAction: (LauncherShellAction) -> Unit,
    onDismiss: () -> Unit,
    onEditRing: () -> Unit = {},
    /** The reach-through ring's contents, listed by name and direction in place of the earlier ring's apps. */
    reach: SummonReachModel? = null,
) {
    val run: (LauncherShellAction) -> Unit = { action ->
        onDismiss()
        onAction(action)
    }
    val tiles = if (reach == null) ringTiles(model) else reachTiles(reach)
    // A glance opens the Stream but is not called it, so it does not stand in for the Stream's own tile.
    val places = summonMenuPlaces(features, tiles.filterNot { it.entry is SummonEntry.Glance }.map { it.action })
    val closeLabel = stringResource(R.string.summon_menu_close)
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = closeLabel,
                    onClick = onDismiss,
                ).windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(RiffleSpacing.l),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassSurface(
            modifier = Modifier.widthIn(max = MENU_MAX_WIDTH).fillMaxWidth(),
            weight = GlassWeight.Thick,
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(RiffleSpacing.l),
                verticalArrangement = Arrangement.spacedBy(RiffleSpacing.m),
            ) {
                if (tiles.isNotEmpty()) {
                    MenuHeading(R.string.summon_menu_section_ring)
                    MenuTiles(tiles, appIconLoader, run)
                    HorizontalDivider()
                }
                if (places.isNotEmpty()) {
                    MenuHeading(R.string.summon_menu_section_go)
                    Row(horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
                        places.forEach { place ->
                            MenuPlace(place.label, place.icon, Modifier.weight(1f)) { run(place.action) }
                        }
                    }
                    HorizontalDivider()
                }
                MenuHeading(R.string.summon_menu_section_setup)
                Column {
                    setupLinks(run, onDismiss, onEditRing).forEach { MenuRow(it) }
                }
            }
        }
    }
}

/** A place the menu offers: [action] opens it. */
internal class SummonMenuPlace(
    val label: Int,
    val icon: ImageVector,
    val action: LauncherShellAction,
)

/** Search, the Library and the Stream, less what is switched off and what [onRing] already runs. */
internal fun summonMenuPlaces(
    features: EffectiveFeatures,
    onRing: List<LauncherShellAction>,
): List<SummonMenuPlace> =
    listOfNotNull(
        SummonMenuPlace(R.string.summon_menu_search, Icons.Filled.Search, LauncherShellAction.OpenSearch),
        SummonMenuPlace(
            R.string.summon_menu_library,
            Icons.AutoMirrored.Filled.List,
            LauncherShellAction.OpenAppDrawer,
        ).takeIf { features.library },
        SummonMenuPlace(
            R.string.summon_menu_stream,
            Icons.Filled.Notifications,
            LauncherShellAction.OpenStream,
        ).takeIf { features.stream },
    ).filter { it.action !in onRing }

private fun setupLinks(
    run: (LauncherShellAction) -> Unit,
    onDismiss: () -> Unit,
    onEditRing: () -> Unit,
): List<MenuLink> =
    listOf(
        MenuLink(R.string.summon_menu_edit_ring, Icons.Filled.Edit) {
            onDismiss()
            onEditRing()
        },
        MenuLink(R.string.summon_menu_summon_settings, Icons.Filled.Build) {
            run(LauncherShellAction.OpenSettingsPage(SettingsPage.SUMMON))
        },
        MenuLink(R.string.summon_menu_settings, Icons.Filled.Settings) { run(LauncherShellAction.OpenSettings) },
        MenuLink(R.string.summon_menu_leave, Icons.AutoMirrored.Filled.ExitToApp) {
            run(LauncherShellAction.SetSummonMode(false))
        },
    )

@Composable
private fun ringTiles(model: SummonRingModel): List<SummonMenuTile> =
    summonApps(model).map { app ->
        val spoken = stringResource(R.string.summon_open_app, app.label)
        SummonMenuTile(app, app.label, spoken, LauncherShellAction.LaunchApp(app.identity))
    }

/** Each thing the reach-through ring holds, said with its direction; All apps opens the Library. */
@Composable
private fun reachTiles(reach: SummonReachModel): List<SummonMenuTile> {
    val strings = LocalContext.current.reachStrings()
    return summonReachAccessItems(reach).map { item ->
        SummonMenuTile(item.entry, item.label, reachAccessLabel(strings, item), item.action)
    }
}

@Composable
private fun MenuHeading(label: Int) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() },
    )
}

/** The ring's things as a grid of icons with their names, four to a row. */
@Composable
private fun MenuTiles(
    tiles: List<SummonMenuTile>,
    appIconLoader: AppIconLoader,
    run: (LauncherShellAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
        tiles.chunked(TILES_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
                row.forEach { tile ->
                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(TILE_SHAPE)
                                .clickable(role = Role.Button) { run(tile.action) }
                                .clearAndSetSemantics { contentDescription = tile.spoken }
                                .padding(vertical = RiffleSpacing.s),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RiffleSpacing.xs),
                    ) {
                        Box(Modifier.size(MENU_ICON_SIZE), contentAlignment = Alignment.Center) {
                            SlotGlyph(tile.entry, appIconLoader, MENU_ICON_SIZE)
                        }
                        Text(
                            tile.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                repeat(TILES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One place to go to: an icon over its name, on a thin glass tile. */
@Composable
private fun MenuPlace(
    label: Int,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    GlassSurface(modifier = modifier, weight = GlassWeight.Thin, shape = TILE_SHAPE) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onClick)
                    .sizeIn(minHeight = MIN_TOUCH)
                    .padding(RiffleSpacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RiffleSpacing.xs),
        ) {
            Icon(icon, contentDescription = null)
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** One thing to set up: an icon and its name across the menu's width. */
@Composable
private fun MenuRow(link: MenuLink) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(TILE_SHAPE)
                .clickable(role = Role.Button, onClick = link.onClick)
                .sizeIn(minHeight = MIN_TOUCH)
                .padding(horizontal = RiffleSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.m),
    ) {
        Icon(link.icon, contentDescription = null)
        Text(stringResource(link.label), style = MaterialTheme.typography.bodyLarge)
    }
}
