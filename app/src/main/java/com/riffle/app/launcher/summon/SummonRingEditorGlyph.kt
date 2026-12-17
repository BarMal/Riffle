package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.GlassSurface
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.summon.SummonSlot

/** An item in the editor: an app's icon, a shortcut's glyph, All apps' grid, or the name's initial. */
@Composable
internal fun EditorGlyph(
    slot: SummonSlot,
    name: String,
    appIconLoader: AppIconLoader,
) {
    val icon = Modifier.size(EDITOR_ICON_SIZE)
    val shortcutApp = (slot as? SummonSlot.Shortcut)?.shortcut?.iconApp()
    when {
        slot is SummonSlot.App -> LauncherAppIcon(slot.identity, name, appIconLoader, icon)
        shortcutApp != null -> LauncherAppIcon(shortcutApp, name, appIconLoader, icon)
        slot is SummonSlot.Shortcut -> GlyphDisc { Icon(slot.shortcut.glyph(), contentDescription = null) }
        slot == SummonSlot.AllApps -> GlyphDisc { Icon(Icons.Filled.Menu, contentDescription = null) }
        else -> GlyphDisc { Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun GlyphDisc(content: @Composable () -> Unit) {
    GlassSurface(weight = GlassWeight.Thin, shape = CircleShape) {
        Box(Modifier.size(EDITOR_ICON_SIZE), contentAlignment = Alignment.Center) { content() }
    }
}
