package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.AppIconLoader
import com.riffle.app.launcher.GlassSurface
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.app.launcher.LocalGlassSpotlight
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.app.launcher.glance.GlanceWidget
import com.riffle.app.launcher.glassSpotlightSourceFor
import com.riffle.app.launcher.rememberAppIconColor
import com.riffle.core.domain.launcher.designsystem.GlassWeight

private val READOUT_MAX_WIDTH: Dp = 420.dp
private val READOUT_ICON_SIZE: Dp = 40.dp
private val FOLDER_APP_ICON_SIZE: Dp = 28.dp
private val GLANCE_HEIGHT: Dp = 168.dp

// Nominal distances from the lit rim (beside the icon, top left) to each part of the card, for its glow.
private const val TITLE_DISTANCE_DP = 40f
private const val FIRST_ROW_DISTANCE_DP = 96f
private const val ROW_STEP_DP = 52f
private const val HINT_DISTANCE_DP = 280f
private const val MIN_GLOW_BLUR = 4f
private const val GLOW_BLUR_RANGE = 14f
private const val FOLDER_APPS_SHOWN = 8

/**
 * The readout: a card that says what the thumb is on, out of the thumb's way at the top (or bottom when the ring is
 * high). The icon lights the rim beside it (the local spotlight), and everything in the card glows in the same colour,
 * fading the further it sits from that lit rim.
 */
@Composable
internal fun SummonReadoutCard(
    readout: SummonReadout,
    area: SummonReadoutArea,
    live: Boolean,
    showHint: Boolean,
    appIconLoader: AppIconLoader,
    insets: PaddingValues,
    /** Where the card is, so the gesture can tell when the finger is on it. */
    onPlaced: (LayoutCoordinates) -> Unit = {},
) {
    val entry = readout.entry
    val appIdentity = (entry as? SummonEntry.App)?.identity ?: (entry as? SummonEntry.Action)?.app
    val light = readoutLight(entry, appIdentity?.let { rememberAppIconColor(it, appIconLoader) })
    Box(Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .align(area.placement.areaAlignment())
                    .then(area.placement.areaSize())
                    .padding(insets)
                    .padding(RiffleSpacing.l),
            contentAlignment = area.placement.cardAlignment(),
        ) {
            GlassSurface(
                modifier = Modifier.widthIn(max = READOUT_MAX_WIDTH).fillMaxWidth().onGloballyPositioned(onPlaced),
                weight = GlassWeight.Thick,
                shape = RoundedCornerShape(28.dp),
                spotlight = true,
                spotlightLocal = true,
                edgeTint = if (live) light else Color.Unspecified,
            ) {
                Column(Modifier.padding(RiffleSpacing.l), verticalArrangement = Arrangement.spacedBy(RiffleSpacing.m)) {
                    ReadoutHeader(readout, light, appIconLoader)
                    readout.notifications.forEachIndexed { index, note ->
                        val glow = summonReadoutGlow(FIRST_ROW_DISTANCE_DP + index * ROW_STEP_DP)
                        Column {
                            if (note.title.isNotBlank()) {
                                GlowText(note.title, MaterialTheme.typography.titleSmall, light, glow)
                            }
                            if (note.text.isNotBlank()) {
                                GlowText(note.text, MaterialTheme.typography.bodyMedium, light, glow * 0.8f)
                            }
                        }
                    }
                    when (entry) {
                        is SummonEntry.Glance ->
                            Box(Modifier.fillMaxWidth().height(GLANCE_HEIGHT)) {
                                GlanceWidget(kind = entry.kind, span = entry.kind.defaultSpan, interactive = { false })
                            }
                        is SummonEntry.Folder -> FolderApps(entry, appIconLoader)
                        is SummonEntry.App, is SummonEntry.Favourites, is SummonEntry.Action -> Unit
                    }
                    if (showHint) {
                        GlowText(
                            stringResource(readout.hint.label()),
                            MaterialTheme.typography.labelMedium,
                            light,
                            summonReadoutGlow(HINT_DISTANCE_DP),
                        )
                    }
                }
            }
        }
    }
}

/** The part of the screen the readout may use: all of it, or one half. */
private fun SummonReadoutPlacement.areaAlignment(): Alignment =
    when (this) {
        SummonReadoutPlacement.RIGHT_HALF -> AbsoluteAlignment.TopRight
        SummonReadoutPlacement.LEFT_HALF -> AbsoluteAlignment.TopLeft
        SummonReadoutPlacement.TOP, SummonReadoutPlacement.BOTTOM -> Alignment.TopStart
    }

private fun SummonReadoutPlacement.areaSize(): Modifier =
    when (this) {
        SummonReadoutPlacement.LEFT_HALF, SummonReadoutPlacement.RIGHT_HALF ->
            Modifier.fillMaxHeight().fillMaxWidth(HALF)
        SummonReadoutPlacement.TOP, SummonReadoutPlacement.BOTTOM -> Modifier.fillMaxSize()
    }

/** Where the card sits in its area: away from the thumb on one screen, centred in a half. */
private fun SummonReadoutPlacement.cardAlignment(): Alignment =
    when (this) {
        SummonReadoutPlacement.TOP, SummonReadoutPlacement.LEFT_HALF, SummonReadoutPlacement.RIGHT_HALF ->
            Alignment.TopCenter
        SummonReadoutPlacement.BOTTOM -> Alignment.BottomCenter
    }

private const val HALF = 0.5f

@Composable
private fun ReadoutHeader(
    readout: SummonReadout,
    light: Color,
    appIconLoader: AppIconLoader,
) {
    val entry = readout.entry
    val spotlight = LocalGlassSpotlight.current
    Row(horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.m), verticalAlignment = Alignment.CenterVertically) {
        val iconModifier = Modifier.glassSpotlightSourceFor(spotlight, "summon-readout", light)
        when (entry) {
            is SummonEntry.App ->
                LauncherAppIcon(
                    entry.identity,
                    entry.label,
                    appIconLoader,
                    iconModifier.size(READOUT_ICON_SIZE),
                )
            else ->
                Box(iconModifier.size(READOUT_ICON_SIZE), Alignment.Center) {
                    val glyph = summonReachGlyph(entry)
                    if (glyph != null) Icon(glyph, contentDescription = null) else SlotGlyph(entry, appIconLoader)
                }
        }
        Column {
            GlowText(entry.label, MaterialTheme.typography.titleLarge, light, summonReadoutGlow(TITLE_DISTANCE_DP))
            if (readout.notificationCount > 0) {
                GlowText(
                    stringResource(R.string.summon_card_count, readout.notificationCount),
                    MaterialTheme.typography.labelMedium,
                    light,
                    summonReadoutGlow(TITLE_DISTANCE_DP),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderApps(
    folder: SummonEntry.Folder,
    appIconLoader: AppIconLoader,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
        verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s),
    ) {
        folder.apps.take(FOLDER_APPS_SHOWN).forEach { app ->
            LauncherAppIcon(app.identity, app.label, appIconLoader, Modifier.size(FOLDER_APP_ICON_SIZE))
        }
    }
}

/** Text that glows in [light] with [glow] strength (0..1) under its own colour. */
@Composable
private fun GlowText(
    text: String,
    style: TextStyle,
    light: Color,
    glow: Float,
) {
    Text(
        text,
        style =
            style.copy(
                shadow =
                    Shadow(
                        color = light.copy(alpha = glow.coerceIn(0f, 1f)),
                        offset = Offset.Zero,
                        blurRadius = MIN_GLOW_BLUR + GLOW_BLUR_RANGE * glow,
                    ),
            ),
        color = LocalContentColor.current,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The colour the readout lights with: the app's own, gold for Favourites, else neutral. */
private fun readoutLight(
    entry: SummonEntry,
    appColor: Color?,
): Color =
    when (entry) {
        is SummonEntry.App, is SummonEntry.Action -> summonGlowColor(appColor)
        is SummonEntry.Favourites -> FAVOURITES_STAR
        is SummonEntry.Folder, is SummonEntry.Glance -> Color.White
    }

/** The line each hint draws; a map so that adding a hint adds no branch. */
private val HINT_LABELS: Map<SummonReadoutHint, Int> =
    mapOf(
        SummonReadoutHint.RELEASE_TO_OPEN to R.string.summon_hint_release_to_open,
        SummonReadoutHint.OPEN_OR_ACTIONS to R.string.summon_hint_open_or_actions,
        SummonReadoutHint.OPEN_OR_KEEP to R.string.summon_card_hint_preview,
        SummonReadoutHint.RELEASE_TO_KEEP to R.string.summon_card_hint_live,
        SummonReadoutHint.REST_TO_KEEP to R.string.summon_hint_rest_to_keep,
        SummonReadoutHint.SLIDE_TO_KEEP to R.string.summon_hint_slide_to_keep,
        SummonReadoutHint.OPEN_FOLDER to R.string.summon_hint_folder,
        SummonReadoutHint.SHOW_FAVOURITES to R.string.summon_hint_favourites,
        SummonReadoutHint.OPEN_OR_SLIDE to R.string.summon_reach_hint_open_or_slide,
        SummonReadoutHint.RELEASE_TO_RUN to R.string.summon_reach_hint_release_to_run,
        SummonReadoutHint.RUN_OR_PUSH to R.string.summon_reach_hint_run_or_push,
        SummonReadoutHint.PUSH_TO_OPEN to R.string.summon_reach_hint_push_to_open,
        SummonReadoutHint.PUSH_TO_GO_BACK to R.string.summon_reach_hint_push_to_go_back,
        SummonReadoutHint.RELEASE_TO_EDIT to R.string.summon_reach_hint_release_to_edit,
        SummonReadoutHint.PUSH_FOR_ALL to R.string.summon_reach_hint_push_for_all,
        SummonReadoutHint.IN_LEVEL to R.string.summon_reach_hint_in_level,
    )

private fun SummonReadoutHint.label(): Int = HINT_LABELS.getValue(this)
