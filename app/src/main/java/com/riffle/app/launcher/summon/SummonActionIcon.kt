package com.riffle.app.launcher.summon

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.app.launcher.expressions.ExpressionImageLoader
import com.riffle.app.launcher.expressions.NoExpressionImageLoader
import com.riffle.app.launcher.icons.IconRenderer
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.icons.IconShape
import com.riffle.core.domain.launcher.icons.IconShapeGeometry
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
        ShortcutIcon(image, modifier)
    } else {
        LauncherAppIcon(app, entry.label, appIconLoader, modifier)
    }
}

/**
 * A shortcut's own icon. With the system's icon shape it is drawn as its app published it; with a chosen shape it is
 * cut to that shape like the app icons beside it, on a plate when it came already drawn to a shape of its own.
 */
@Composable
private fun ShortcutIcon(
    image: ImageBitmap,
    modifier: Modifier,
) {
    val shape = LocalSummonIconShape.current
    if (shape == IconShape.SYSTEM) {
        Image(bitmap = image, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    } else {
        val plated = remember(image) { image.hasClearCorner() }
        val plate = if (plated) Modifier.background(Color(IconRenderer.LEGACY_PLATE_ARGB)) else Modifier
        Box(modifier.clip(rememberSummonDiscShape()).then(plate), contentAlignment = Alignment.Center) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(if (plated) IconShapeGeometry.legacyContentFraction(shape) else 1f),
                contentScale = ContentScale.Fit,
            )
        }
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
