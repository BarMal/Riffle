package com.riffle.app.launcher.summon

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.riffle.core.domain.launcher.summon.SUMMON_POSITION_COUNT
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

internal val EDITOR_SLOT_SIZE: Dp = 64.dp
internal val EDITOR_ICON_SIZE: Dp = 44.dp
private val EDITOR_BAR_HEIGHT: Dp = 112.dp
private val EDITOR_BAND_HEIGHT: Dp = 56.dp
private val EDITOR_SHELF_TITLE: Dp = 36.dp
private val EDITOR_SHELF_ROW: Dp = 88.dp
internal val EDITOR_SHELF_MARGIN: Dp = 16.dp
private val EDITOR_HIT_RADIUS: Dp = 40.dp
private val EDITOR_MIN_RADIUS: Dp = 60.dp
private const val EDITOR_RING_WIDTH_FRACTION = 0.3f
private const val EDITOR_SHELF_MAX_ROWS = 2
private const val FULL_TURN_RADIANS = (2 * Math.PI).toFloat()
private const val QUARTER_TURN_RADIANS = (Math.PI / 2).toFloat()

/** Where a touch landed in the editor: a ring position, a shelf item, or the shelf's own area. */
internal sealed interface EditorTarget {
    data class Ring(val index: Int) : EditorTarget

    data class ShelfItem(val index: Int) : EditorTarget

    data object Shelf : EditorTarget
}

/**
 * Where everything in the editor sits for a screen of [width] by [height] pixels: the eight ring positions clockwise
 * from the top, the shelf's items in rows beneath, and what a touch at a point lands on. Drawing, spoken nodes and
 * hit-testing all read this, so they never disagree.
 */
internal class EditorGeometry(
    private val density: Density,
    private val width: Float,
    private val height: Float,
    private val shelfCount: Int,
) {
    private fun px(dp: Dp): Float = with(density) { dp.toPx() }

    private val margin = px(EDITOR_SHELF_MARGIN)
    private val columns = ((width - 2 * margin) / px(EDITOR_SHELF_ROW)).toInt().coerceAtLeast(1)

    /** How many shelf items are drawn; the rest wait until room is made. */
    val shelfCapacity: Int = columns * EDITOR_SHELF_MAX_ROWS
    private val rows = if (shelfCount > columns) EDITOR_SHELF_MAX_ROWS else 1
    private val shelfHeight = px(EDITOR_SHELF_TITLE) + rows * px(EDITOR_SHELF_ROW)
    val shelfTop: Float = height - shelfHeight
    val bandTop: Float = shelfTop - px(EDITOR_BAND_HEIGHT)
    val shelfLeft: Float = margin
    val shelfWidth: Float = width - 2 * margin
    val shelfHeightPx: Float = shelfHeight

    private val centre =
        Offset(width / 2, (px(EDITOR_BAR_HEIGHT) + bandTop) / 2)
    private val radius =
        min(
            width * EDITOR_RING_WIDTH_FRACTION,
            (bandTop - px(EDITOR_BAR_HEIGHT) - px(EDITOR_SLOT_SIZE) - px(EDITOR_SHELF_TITLE) / 2) / 2,
        ).coerceAtLeast(px(EDITOR_MIN_RADIUS))

    /** The centre of ring position [index]. */
    fun ringCentre(index: Int): Offset {
        val angle = FULL_TURN_RADIANS * index / SUMMON_POSITION_COUNT - QUARTER_TURN_RADIANS
        return Offset(centre.x + radius * cos(angle), centre.y + radius * sin(angle))
    }

    /** The centre of shelf item [index]. */
    fun shelfCentre(index: Int): Offset {
        val cell = shelfWidth / columns
        return Offset(
            shelfLeft + cell * (index % columns + 0.5f),
            shelfTop + px(EDITOR_SHELF_TITLE) + px(EDITOR_SHELF_ROW) * (index / columns + 0.5f) -
                px(EDITOR_SLOT_SIZE) / 4,
        )
    }

    /** What [at] lands on, or null for empty space. */
    fun hit(at: Offset): EditorTarget? {
        val reach = px(EDITOR_HIT_RADIUS)
        val ring = (0 until SUMMON_POSITION_COUNT).firstOrNull { near(ringCentre(it), at, reach) }
        val shelfItem = (0 until min(shelfCount, shelfCapacity)).firstOrNull { near(shelfCentre(it), at, reach) }
        return when {
            ring != null -> EditorTarget.Ring(ring)
            shelfItem != null -> EditorTarget.ShelfItem(shelfItem)
            at.y >= shelfTop -> EditorTarget.Shelf
            else -> null
        }
    }

    private fun near(
        a: Offset,
        b: Offset,
        reach: Float,
    ): Boolean = hypot(a.x - b.x, a.y - b.y) <= reach
}
