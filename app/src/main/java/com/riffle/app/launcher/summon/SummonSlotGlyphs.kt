package com.riffle.app.launcher.summon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.rememberAppIconPipeline
import com.riffle.app.launcher.rememberPackIcon
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind

private val SLOT_ICON_SIZE: Dp = 36.dp
private val FOLDER_PREVIEW_GAP: Dp = 2.dp
private const val ALL_APPS_GRID = 3
private const val ALL_APPS_GLYPH_FRACTION = 0.8f
private const val ALL_APPS_DOT_FRACTION = 0.3f
private const val HALF_STEP = 0.5f
private const val SYMBOL_FRACTION = 0.6f

/** What stands for an entry inside a disc, a hub or a chip, drawn [size] across. */
@Composable
internal fun SlotGlyph(
    entry: SummonEntry,
    appIconLoader: AppIconLoader,
    size: Dp = SLOT_ICON_SIZE,
) {
    when (entry) {
        is SummonEntry.App ->
            LauncherAppIcon(entry.identity, entry.label, appIconLoader, Modifier.size(size))
        is SummonEntry.Folder -> FolderGlyph(entry, appIconLoader, size)
        // App info's own glyph, a shortcut's own icon (its app's when it has none), and a lock for a request (Most
        // used's usage access).
        is SummonEntry.Action -> {
            val app = entry.app
            val second = entry.secondApp
            if (app != null && second != null) {
                PairGlyph(app, second, entry.label, appIconLoader, size)
            } else if (app != null && entry.action !is LauncherShellAction.OpenAppInfo) {
                SummonActionIcon(entry, app, appIconLoader, size, Modifier.size(size))
            } else {
                Icon(entry.action.summonGlyph(), contentDescription = null)
            }
        }
        is SummonEntry.Glance -> Icon(entry.kind.glyph(), contentDescription = null)
        is SummonEntry.Favourites ->
            Icon(
                Icons.Filled.Star,
                contentDescription = null,
                tint = FAVOURITES_STAR,
            )
    }
}

private const val FOLDER_PREVIEW_COUNT = 4
private const val FOLDER_PACK_ICON_PX = 144

/**
 * A collection's icon-pack icon when it has one; else, for one made from a store category, that category's symbol
 * (unless symbols are turned off); else its first apps in a 2×2, or its initial when it holds only collections or
 * glances.
 */
@Composable
private fun FolderGlyph(
    folder: SummonEntry.Folder,
    appIconLoader: AppIconLoader,
    size: Dp,
) {
    val icon = folder.icon?.let { rememberPackIcon(rememberAppIconPipeline(), it, FOLDER_PACK_ICON_PX) }
    val symbol = if (LocalSummonCategorySymbols.current) summonCategorySymbol(folder.id, folder.label) else null
    when {
        folder.id == ALL_APPS_ID -> AllAppsGlyph(size)
        icon != null -> Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(size))
        symbol != null -> Icon(symbol, contentDescription = null, modifier = Modifier.size(size * SYMBOL_FRACTION))
        folder.apps.isEmpty() -> Text(folder.label.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
        else -> FolderPreview(folder, appIconLoader, (size - FOLDER_PREVIEW_GAP) / 2)
    }
}

/** A folder's first apps in a 2×2. */
@Composable
private fun FolderPreview(
    folder: SummonEntry.Folder,
    appIconLoader: AppIconLoader,
    iconSize: Dp,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FOLDER_PREVIEW_GAP)) {
        folder.apps.take(FOLDER_PREVIEW_COUNT).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(FOLDER_PREVIEW_GAP)) {
                row.forEach { app ->
                    LauncherAppIcon(app.identity, app.label, appIconLoader, Modifier.size(iconSize))
                }
            }
        }
    }
}

/** All apps: a three-by-three grid of dots, the mark an app drawer usually wears. */
@Composable
private fun AllAppsGlyph(box: Dp) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(box * ALL_APPS_GLYPH_FRACTION)) {
        val step = size.width / ALL_APPS_GRID
        repeat(ALL_APPS_GRID * ALL_APPS_GRID) { index ->
            val column = index % ALL_APPS_GRID
            val row = index / ALL_APPS_GRID
            drawCircle(
                color = color,
                radius = step * ALL_APPS_DOT_FRACTION,
                center = Offset(step * (column + HALF_STEP), step * (row + HALF_STEP)),
            )
        }
    }
}

private fun GlanceWidgetKind.glyph(): ImageVector =
    when (this) {
        GlanceWidgetKind.NOW_PLAYING -> Icons.Filled.PlayArrow
        GlanceWidgetKind.NEXT_EVENT -> Icons.Filled.DateRange
        GlanceWidgetKind.TOP_STORY -> Icons.AutoMirrored.Filled.List
    }
