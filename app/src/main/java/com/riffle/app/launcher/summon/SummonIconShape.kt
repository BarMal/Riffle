package com.riffle.app.launcher.summon

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toPixelMap
import com.riffle.core.domain.launcher.icons.IconShape
import com.riffle.core.domain.launcher.icons.IconShapeGeometry
import com.riffle.core.domain.launcher.icons.MaskCommand

/** The icon shape chosen in Settings > Appearance > Icons, which the ring's discs and shortcut icons follow. */
internal val LocalSummonIconShape = staticCompositionLocalOf { IconShape.SYSTEM }

private const val CLEAR_ALPHA = 0.5f

/**
 * [shape] as the outline of a glass disc or the mask of a shortcut's icon: the same outline app icons are cut to, and
 * a circle for the system default, whose mask is the platform's own.
 */
internal fun summonDiscShape(shape: IconShape): Shape {
    val outline = IconShapeGeometry.outline(shape) ?: return CircleShape
    return GenericShape { size, _ ->
        val sx = size.width / IconShapeGeometry.VIEWPORT
        val sy = size.height / IconShapeGeometry.VIEWPORT
        outline.forEach { command ->
            when (command) {
                is MaskCommand.MoveTo -> moveTo(command.x * sx, command.y * sy)
                is MaskCommand.LineTo -> lineTo(command.x * sx, command.y * sy)
                is MaskCommand.CubicTo ->
                    cubicTo(
                        command.x1 * sx,
                        command.y1 * sy,
                        command.x2 * sx,
                        command.y2 * sy,
                        command.x * sx,
                        command.y * sy,
                    )
                MaskCommand.Close -> close()
            }
        }
    }
}

/** [summonDiscShape] of the chosen icon shape. */
@Composable
internal fun rememberSummonDiscShape(): Shape {
    val shape = LocalSummonIconShape.current
    return remember(shape) { summonDiscShape(shape) }
}

/**
 * Whether this image leaves its corner clear, as an icon already drawn to a shape of its own does: such an icon is
 * put on a plate inside the chosen shape, where one that fills its square is cut to it. An image whose pixels cannot
 * be read counts as filling its square.
 */
internal fun ImageBitmap.hasClearCorner(): Boolean =
    runCatching { toPixelMap(startX = 0, startY = 0, width = 1, height = 1)[0, 0].alpha < CLEAR_ALPHA }
        .getOrDefault(false)
