package com.riffle.app.launcher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.designsystem.GlassWeight
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RING_RADIUS = 88.dp
private val TARGET_SIZE = 56.dp
private val RING_BOX = 232.dp
private val PANEL_HEIGHT = 300.dp
private const val POSITIONS = 8

/** One place on the move ring: a category, or null for Other. */
internal data class CategoryMoveTarget(
    val id: SummonCollectionId?,
    val label: String,
    val tint: Color,
    val description: String,
)

/**
 * Where to put the app picked for a move: up to eight places round a ring like the launch ring, the centre cancelling.
 * Every place is a tap, so there is no gesture to learn.
 */
@Composable
internal fun CategoryMoveRing(
    title: String,
    targets: List<CategoryMoveTarget>,
    cancelLabel: String,
    cancelDescription: String,
    onPick: (CategoryMoveTarget) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth().height(PANEL_HEIGHT),
        weight = GlassWeight.Regular,
        shape = RoundedCornerShape(28.dp),
        tint = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(Modifier.fillMaxWidth().height(PANEL_HEIGHT)) {
            Text(
                text = title,
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = RiffleSpacing.l, vertical = RiffleSpacing.m),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = RiffleSpacing.m).size(RING_BOX)) {
                targets.take(POSITIONS).forEachIndexed { index, target ->
                    val angle = index * 2 * PI / POSITIONS
                    RingDisc(
                        label = target.label,
                        description = target.description,
                        fill = target.tint,
                        modifier =
                            Modifier.offset(
                                x = RING_RADIUS * sin(angle).toFloat(),
                                y = -RING_RADIUS * cos(angle).toFloat(),
                            ),
                        onClick = { onPick(target) },
                    )
                }
                RingDisc(cancelLabel, cancelDescription, Color.Transparent, Modifier, onCancel)
            }
        }
    }
}

@Composable
private fun BoxScope.RingDisc(
    label: String,
    description: String,
    fill: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier =
            modifier
                .align(Alignment.Center)
                .size(TARGET_SIZE)
                .semantics { contentDescription = description }
                .selectable(selected = false, role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = fill,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
