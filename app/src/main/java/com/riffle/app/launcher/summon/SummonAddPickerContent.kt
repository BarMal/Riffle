package com.riffle.app.launcher.summon

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.core.domain.launcher.summon.SummonAddCandidate
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.filterAddCandidates

private val PICKER_MAX_HEIGHT = 480.dp

/**
 * The add picker's body: a search field, the forms that make a shortcut, then the matching [candidates] under their
 * section headings. It is stateless so it can be shown outside a dialog window.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("LongParameterList") // The picker's whole state and its three outcomes.
internal fun SummonAddPickerContent(
    candidates: List<SummonAddCandidate>,
    query: String,
    canPair: Boolean,
    onQueryChange: (String) -> Unit,
    onMake: (SummonShortcutKind) -> Unit,
    onPick: (SummonSlot) -> Unit,
) {
    val shown = remember(candidates, query) { filterAddCandidates(candidates, query) }
    val sections = remember(shown) { shown.groupBy { it.section } }
    LazyColumn(Modifier.heightIn(max = PICKER_MAX_HEIGHT)) {
        item { PickerSearchField(query, onQueryChange) }
        if (query.isBlank()) {
            item {
                FlowRow {
                    TextButton(onClick = { onMake(SummonShortcutKind.DIRECTIONS) }) {
                        Text(stringResource(R.string.summon_add_directions))
                    }
                    TextButton(onClick = { onMake(SummonShortcutKind.LINK) }) {
                        Text(stringResource(R.string.summon_add_link))
                    }
                    if (canPair) {
                        TextButton(onClick = { onMake(SummonShortcutKind.PAIR) }) {
                            Text(stringResource(R.string.summon_add_pair))
                        }
                    }
                }
            }
        }
        if (shown.isEmpty()) item { PickerEmpty(query, candidates.isEmpty()) }
        sections.forEach { (section, rows) ->
            item(key = section.name) {
                Text(
                    text = section.heading(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
                )
            }
            items(rows, key = { "${section.name}:${it.slot}" }) { row -> SummonAddRow(row) { onPick(row.slot) } }
        }
    }
}

@Composable
private fun PickerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        label = { Text(stringResource(R.string.summon_picker_search)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, stringResource(R.string.summon_picker_clear))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PickerEmpty(
    query: String,
    nothingToAdd: Boolean,
) {
    Text(
        text =
            if (nothingToAdd) {
                stringResource(R.string.settings_summon_nothing_to_add)
            } else {
                stringResource(R.string.summon_picker_no_matches, query)
            },
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}
