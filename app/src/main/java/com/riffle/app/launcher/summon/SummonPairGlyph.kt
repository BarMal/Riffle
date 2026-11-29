package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.core.domain.launcher.apps.AppIdentity

/** A pair's two apps, the first above and to the start of the second, as they open side by side. */
@Composable
internal fun PairGlyph(
    first: AppIdentity,
    second: AppIdentity,
    label: String,
    appIconLoader: AppIconLoader,
    size: Dp,
) {
    val half = size * PAIR_ICON_FRACTION
    Box(Modifier.size(size)) {
        LauncherAppIcon(first, label, appIconLoader, Modifier.size(half).align(Alignment.TopStart))
        LauncherAppIcon(second, label, appIconLoader, Modifier.size(half).align(Alignment.BottomEnd))
    }
}

private const val PAIR_ICON_FRACTION = 0.68f
