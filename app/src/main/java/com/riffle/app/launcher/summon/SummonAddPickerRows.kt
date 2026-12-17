package com.riffle.app.launcher.summon

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.LauncherAppIcon
import com.riffle.app.launcher.icons.LocalAppIconLoader
import com.riffle.core.domain.launcher.glance.GlanceWidgetKind
import com.riffle.core.domain.launcher.summon.SummonAddCandidate
import com.riffle.core.domain.launcher.summon.SummonAddSection
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.addSection

private val PICKER_ROW_HEIGHT = 48.dp
private val PICKER_ICON_SIZE = 32.dp

/** The shortcuts the add picker makes with a form rather than picks from its list. */
internal enum class SummonShortcutKind { DIRECTIONS, LINK, PAIR }

/** Everything the picker can add, as [SummonAddCandidate]s in the order of their sections. */
internal fun summonAddCandidates(
    choices: SummonAddChoices,
    label: (SummonSlot) -> String,
): List<SummonAddCandidate> {
    val slots =
        choices.apps.map { SummonSlot.App(it.identity) } +
            choices.places +
            choices.glances +
            choices.shortcuts +
            choices.appShortcuts
    return slots
        .map { SummonAddCandidate(it, label(it), it.addSection()) }
        .sortedBy { it.section }
}

@Composable
internal fun SummonAddSection.heading(): String =
    stringResource(
        when (this) {
            SummonAddSection.APPS -> R.string.summon_picker_section_apps
            SummonAddSection.RIFFLE -> R.string.summon_picker_section_riffle
            SummonAddSection.GLANCES -> R.string.summon_picker_section_glances
            SummonAddSection.COLLECTIONS -> R.string.summon_picker_section_collections
            SummonAddSection.SHORTCUTS -> R.string.summon_picker_section_shortcuts
        },
    )

/** One pickable row: the item's icon, its name, and at least 48 dp to tap. */
@Composable
internal fun SummonAddRow(
    candidate: SummonAddCandidate,
    onPick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = PICKER_ROW_HEIGHT)
                .clickable(
                    onClickLabel = stringResource(R.string.summon_picker_add_label, candidate.label),
                    role = Role.Button,
                    onClick = onPick,
                )
                .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PickerGlyph(candidate.slot, candidate.label)
        Text(
            text = candidate.label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
private fun PickerGlyph(
    slot: SummonSlot,
    label: String,
) {
    val loader = LocalAppIconLoader.current
    val app =
        when (slot) {
            is SummonSlot.App -> slot.identity
            is SummonSlot.Shortcut -> slot.shortcut.iconApp()
            else -> null
        }
    if (app != null) {
        LauncherAppIcon(app, label, loader, Modifier.size(PICKER_ICON_SIZE))
    } else {
        Icon(slot.pickerVector(), contentDescription = null, modifier = Modifier.size(PICKER_ICON_SIZE))
    }
}

private fun SummonSlot.pickerVector(): ImageVector =
    when (this) {
        is SummonSlot.Glance -> kind.pickerVector()
        is SummonSlot.Shortcut -> shortcut.glyph()
        SummonSlot.Favourites -> Icons.Filled.Star
        SummonSlot.MostUsed -> Icons.Filled.KeyboardArrowUp
        is SummonSlot.Folder -> Icons.Filled.Home
        is SummonSlot.App, is SummonSlot.Collection, SummonSlot.AllApps -> Icons.Filled.Menu
    }

private fun GlanceWidgetKind.pickerVector(): ImageVector =
    when (this) {
        GlanceWidgetKind.NOW_PLAYING -> Icons.Filled.PlayArrow
        GlanceWidgetKind.NEXT_EVENT -> Icons.Filled.DateRange
        GlanceWidgetKind.TOP_STORY -> Icons.AutoMirrored.Filled.List
    }
