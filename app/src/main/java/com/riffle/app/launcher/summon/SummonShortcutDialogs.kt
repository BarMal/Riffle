package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.designsystem.RiffleSpacing
import com.riffle.core.domain.launcher.summon.DirectionsApp
import com.riffle.core.domain.launcher.summon.SummonShortcut
import com.riffle.core.domain.launcher.summon.TravelMode
import kotlinx.coroutines.launch

private val FORM_MAX_HEIGHT = 480.dp

/**
 * Directions for the ring: a name, an address and the maps app. Saving looks the address up (Citymapper only takes
 * coordinates); when it cannot be found, typed coordinates are asked for. Nothing leaves the phone but the lookup.
 */
@Composable
internal fun SummonDirectionsDialog(
    initial: SummonDirectionsDraft,
    onSave: (SummonShortcut.Directions) -> Unit,
    onDismiss: () -> Unit,
) {
    ShortcutDialog(R.string.summon_directions_title, onDismiss) {
        SummonDirectionsForm(initial, onSave = {
            onSave(it)
            onDismiss()
        })
    }
}

/** A link or app URI for the ring, with the name it shows. */
@Composable
internal fun SummonLinkDialog(
    initial: SummonShortcut.Link,
    onSave: (SummonShortcut.Link) -> Unit,
    onDismiss: () -> Unit,
) {
    ShortcutDialog(R.string.summon_link_title, onDismiss) {
        SummonLinkForm(initial, onSave = {
            onSave(it)
            onDismiss()
        })
    }
}

// The form carries its own Save so it can be shown (and tested) outside the dialog window.
@Composable
private fun ShortcutDialog(
    title: Int,
    onDismiss: () -> Unit,
    form: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Box(Modifier.heightIn(max = FORM_MAX_HEIGHT).verticalScroll(rememberScrollState())) { form() } },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SummonDirectionsForm(
    initial: SummonDirectionsDraft,
    onSave: (SummonShortcut.Directions) -> Unit,
    geocoder: SummonGeocoder = rememberSummonGeocoder(),
) {
    var draft by remember { mutableStateOf(initial) }
    var problem by rememberSaveable { mutableStateOf<Int?>(null) }
    var looking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save() {
        scope.launch {
            looking = true
            val found = if (draft.needsLookup()) geocoder.locate(draft.address.trim()) else null
            looking = false
            when (val outcome = draft.finish(found)) {
                is SummonDirectionsOutcome.Ready -> onSave(outcome.shortcut)
                SummonDirectionsOutcome.NeedsAddress -> problem = R.string.summon_directions_needs_address
                SummonDirectionsOutcome.BadCoordinates -> problem = R.string.summon_directions_bad_coordinates
                SummonDirectionsOutcome.NeedsCoordinates -> problem = R.string.summon_directions_needs_coordinates
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
        FormField(draft.name, R.string.summon_shortcut_name) { draft = draft.copy(name = it) }
        FormField(draft.address, R.string.summon_directions_address) { draft = draft.copy(address = it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
            DirectionsApp.entries.forEach { app ->
                FilterChip(
                    selected = draft.app == app,
                    onClick = { draft = draft.copy(app = app) },
                    label = { Text(stringResource(app.labelRes)) },
                )
            }
        }
        if (draft.app == DirectionsApp.GOOGLE_MAPS) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
                TravelMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draft.mode == mode,
                        onClick = { draft = draft.copy(mode = mode) },
                        label = { Text(stringResource(mode.labelRes)) },
                    )
                }
            }
        }
        FormField(draft.coordinates, R.string.summon_directions_coordinates) { draft = draft.copy(coordinates = it) }
        Text(
            stringResource(problem ?: R.string.summon_directions_coordinates_hint),
            style = MaterialTheme.typography.bodySmall,
            color = problem?.let { MaterialTheme.colorScheme.error } ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = ::save, enabled = !looking) { Text(stringResource(R.string.summon_shortcut_save)) }
    }
}

@Composable
internal fun SummonLinkForm(
    initial: SummonShortcut.Link,
    onSave: (SummonShortcut.Link) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var uri by rememberSaveable { mutableStateOf(initial.uri) }
    Column(verticalArrangement = Arrangement.spacedBy(RiffleSpacing.s)) {
        FormField(name, R.string.summon_shortcut_name) { name = it }
        FormField(uri, R.string.summon_link_uri) { uri = it }
        Text(
            stringResource(R.string.summon_link_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { onSave(SummonShortcut.Link(name.trim(), uri.trim())) }, enabled = uri.isNotBlank()) {
            Text(stringResource(R.string.summon_shortcut_save))
        }
    }
}

@Composable
private fun FormField(
    value: String,
    label: Int,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun rememberSummonGeocoder(): SummonGeocoder {
    val context = LocalContext.current
    return remember(context) { AndroidSummonGeocoder(context) }
}

private val DirectionsApp.labelRes: Int
    get() =
        when (this) {
            DirectionsApp.GOOGLE_MAPS -> R.string.summon_directions_google_maps
            DirectionsApp.CITYMAPPER -> R.string.summon_directions_citymapper
        }

private val TravelMode.labelRes: Int
    get() =
        when (this) {
            TravelMode.DRIVE -> R.string.summon_travel_drive
            TravelMode.TRANSIT -> R.string.summon_travel_transit
            TravelMode.WALK -> R.string.summon_travel_walk
            TravelMode.CYCLE -> R.string.summon_travel_cycle
        }
