package com.riffle.app.launcher.summon

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.GlassSurface
import com.riffle.app.launcher.LABEL_TEXT_SHADOW
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.summon.SUMMON_POSITION_COUNT
import com.riffle.core.domain.launcher.summon.SummonSlot
import kotlin.math.roundToInt

private val EDITOR_LABEL_WIDTH = 72.dp
private val PICK_BORDER = 3.dp
private const val LIFTED_ALPHA = 0.35f
private const val EMPTY_ALPHA = 0.5f

/** An item being dragged: what it is and where the finger is. */
private data class EditorDrag(
    val pick: EditorPick,
    val at: Offset,
)

/**
 * The ring with its eight positions and the shelf beneath it, as one touch surface: a tap picks up or puts down, a
 * drag moves an item, and each item is also a spoken node whose click does what its tap does.
 */
@Composable
internal fun EditorCanvas(
    geometry: EditorGeometry,
    state: SummonRingEditorState,
    label: (SummonSlot) -> String,
    appIconLoader: AppIconLoader,
) {
    var drag by remember { mutableStateOf<EditorDrag?>(null) }
    val geo by rememberUpdatedState(geometry)
    val over = drag?.let { geometry.hit(it.at) }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { geo.hit(it)?.let(state::tap) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { at -> drag = state.pickAt(geo.hit(at))?.let { EditorDrag(it, at) } },
                    onDrag = { change, amount ->
                        change.consume()
                        drag = drag?.let { it.copy(at = it.at + amount) }
                    },
                    onDragEnd = {
                        drag?.let { state.dropOn(it.pick, geo.hit(it.at)) }
                        drag = null
                    },
                    onDragCancel = { drag = null },
                )
            },
    ) {
        ShelfPanel(geometry, state.draft.positions.shelf.size, over.isShelf() && drag?.pick is EditorPick.OnRing)
        RingItems(geometry, state, label, appIconLoader, drag, over)
        ShelfItems(geometry, state, label, appIconLoader, drag)
        drag?.let { Ghost(it, state, label, appIconLoader) }
    }
}

private fun EditorTarget?.isShelf(): Boolean = this is EditorTarget.Shelf || this is EditorTarget.ShelfItem

@Composable
private fun ShelfPanel(
    geometry: EditorGeometry,
    count: Int,
    receiving: Boolean,
) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(28.dp)
    val border = if (receiving) Modifier.border(PICK_BORDER, MaterialTheme.colorScheme.primary, shape) else Modifier
    val left = with(density) { geometry.shelfLeft.toDp() }
    val top = with(density) { geometry.shelfTop.toDp() }
    val width = with(density) { geometry.shelfWidth.toDp() }
    val height = with(density) { geometry.shelfHeightPx.toDp() }
    GlassSurface(
        modifier = Modifier.offset(left, top).size(width, height).then(border),
        weight = GlassWeight.Thin,
        shape = shape,
    ) {
        val overflow = count - geometry.shelfCapacity
        val title = stringResource(R.string.summon_editor_shelf)
        val more = if (overflow > 0) stringResource(R.string.summon_editor_shelf_more, overflow) else ""
        Text(
            "$title$more",
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            modifier = Modifier.padding(16.dp, 8.dp),
        )
    }
}

@Composable
private fun RingItems(
    geometry: EditorGeometry,
    state: SummonRingEditorState,
    label: (SummonSlot) -> String,
    appIconLoader: AppIconLoader,
    drag: EditorDrag?,
    over: EditorTarget?,
) {
    repeat(SUMMON_POSITION_COUNT) { index ->
        val slot = state.draft.positions.positions[index]
        val here = EditorPick.OnRing(index)
        val direction = reachDirectionLabel(index)
        val name = slot?.let(label)
        val spoken =
            if (name == null) {
                stringResource(R.string.summon_editor_empty_at, direction)
            } else {
                stringResource(R.string.summon_editor_item_at, name, direction)
            }
        EditorItem(
            slot = slot,
            name = name,
            spoken = spoken,
            at = geometry.ringCentre(index),
            look = ItemLook(state.picked == here, over == EditorTarget.Ring(index), drag?.pick == here),
            appIconLoader = appIconLoader,
            onTap = { state.tap(EditorTarget.Ring(index)) },
        )
    }
}

@Composable
private fun ShelfItems(
    geometry: EditorGeometry,
    state: SummonRingEditorState,
    label: (SummonSlot) -> String,
    appIconLoader: AppIconLoader,
    drag: EditorDrag?,
) {
    state.draft.positions.shelf.take(geometry.shelfCapacity).forEachIndexed { index, slot ->
        val here = EditorPick.OnShelf(slot)
        val name = label(slot)
        EditorItem(
            slot = slot,
            name = name,
            spoken = stringResource(R.string.summon_editor_shelf_item, name),
            at = geometry.shelfCentre(index),
            look = ItemLook(state.picked == here, hovered = false, lifted = drag?.pick == here),
            appIconLoader = appIconLoader,
            onTap = { state.tap(EditorTarget.ShelfItem(index)) },
        )
    }
}

private data class ItemLook(
    val picked: Boolean,
    val hovered: Boolean,
    val lifted: Boolean,
)

@Composable
@Suppress("LongParameterList") // One item: what it is, how it reads aloud, where it sits and how it looks.
private fun EditorItem(
    slot: SummonSlot?,
    name: String?,
    spoken: String,
    at: Offset,
    look: ItemLook,
    appIconLoader: AppIconLoader,
    onTap: () -> Unit,
) {
    val half = with(LocalDensity.current) { (EDITOR_LABEL_WIDTH / 2).toPx() }
    val circle = with(LocalDensity.current) { (EDITOR_SLOT_SIZE / 2).toPx() }
    val ring = MaterialTheme.colorScheme.primary
    val outline =
        when {
            look.picked -> Modifier.border(PICK_BORDER, ring, CircleShape)
            look.hovered -> Modifier.border(PICK_BORDER, MaterialTheme.colorScheme.tertiary, CircleShape)
            else -> Modifier
        }
    Column(
        Modifier
            .offset { IntOffset((at.x - half).roundToInt(), (at.y - circle).roundToInt()) }
            .width(EDITOR_LABEL_WIDTH)
            .alpha(if (look.lifted) LIFTED_ALPHA else 1f)
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
                selected = look.picked
                role = Role.Button
                onClick {
                    onTap()
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassSurface(
            modifier = Modifier.size(EDITOR_SLOT_SIZE).then(outline),
            weight = if (slot == null) GlassWeight.Thin else GlassWeight.Regular,
            shape = CircleShape,
        ) {
            Box(Modifier.size(EDITOR_SLOT_SIZE), contentAlignment = Alignment.Center) {
                if (slot != null && name != null) {
                    EditorGlyph(slot, name, appIconLoader)
                } else {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.alpha(EMPTY_ALPHA))
                }
            }
        }
        if (name != null) {
            Text(
                name,
                style = MaterialTheme.typography.labelMedium.copy(shadow = LABEL_TEXT_SHADOW),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Ghost(
    drag: EditorDrag,
    state: SummonRingEditorState,
    label: (SummonSlot) -> String,
    appIconLoader: AppIconLoader,
) {
    val slot = state.slotOf(drag.pick) ?: return
    val half = with(LocalDensity.current) { (EDITOR_SLOT_SIZE / 2).toPx() }
    GlassSurface(
        modifier =
            Modifier
                .offset { IntOffset((drag.at.x - half).roundToInt(), (drag.at.y - half).roundToInt()) }
                .size(EDITOR_SLOT_SIZE),
        weight = GlassWeight.Thick,
        shape = CircleShape,
    ) {
        Box(Modifier.size(EDITOR_SLOT_SIZE), contentAlignment = Alignment.Center) {
            EditorGlyph(slot, label(slot), appIconLoader)
        }
    }
}
