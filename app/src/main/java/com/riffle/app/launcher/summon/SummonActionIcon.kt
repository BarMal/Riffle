package com.riffle.app.launcher.summon

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.expressions.ExpressionImageLoader
import com.riffle.app.launcher.expressions.NoExpressionImageLoader
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.workspace.ItemImageHandle
import com.riffle.core.domain.launcher.workspace.sources.ItemImageKeys

/** Where the ring reads a shortcut's own icon from: the loader the Stream draws its shortcuts with. */
internal val LocalSummonImages = staticCompositionLocalOf<ExpressionImageLoader> { NoExpressionImageLoader }

/** The handle of this entry's own icon when it is one app's shortcut (a conversation, a place); null otherwise. */
internal fun SummonEntry.shortcutImage(): ItemImageHandle? {
    val shortcut = ((this as? SummonEntry.Action)?.action as? LauncherShellAction.LaunchAppShortcut)?.shortcut
    return shortcut?.let { ItemImageKeys.shortcutIcon(it.appIdentity, it.id.value) }
}

/**
 * The icon that stands for [entry], which belongs to [app]: a shortcut's own icon, so each of an app's actions looks
 * like what it does; the app's icon for the app itself, and for a shortcut until its icon has loaded or when it has
 * none.
 */
@Composable
internal fun SummonActionIcon(
    entry: SummonEntry,
    app: AppIdentity,
    appIconLoader: AppIconLoader,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val image = rememberShortcutImage(entry.shortcutImage(), size)
    if (image != null) {
        Image(bitmap = image, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    } else {
        LauncherAppIcon(app, entry.label, appIconLoader, modifier)
    }
}

@Composable
private fun rememberShortcutImage(
    handle: ItemImageHandle?,
    size: Dp,
): ImageBitmap? {
    val loader = LocalSummonImages.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    var image by remember(handle, loader, sizePx) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(handle, loader, sizePx) { image = handle?.let { loader.load(it, sizePx) } }
    return image
}
