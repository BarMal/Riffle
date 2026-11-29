package com.riffle.app.launcher

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.app.launcher.summon.SummonAddStatus
import com.riffle.app.launcher.summon.SummonAddTarget

/** The Library menu's row that opens the "Add to the ring" page. */
@Composable
internal fun AddToSummonMenuItem(onOpen: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text = stringResource(R.string.menu_add_to_summon)) },
        trailingIcon = { Text(text = "›") },
        onClick = onOpen,
    )
}

/** The "Add to the ring" page: the ring and each collection, nested; full or already-holding places are disabled. */
@Composable
internal fun SummonAddMenuItems(
    targets: List<SummonAddTarget>,
    onAction: (LauncherShellAction) -> Unit,
    onBack: () -> Unit,
    onExpandedChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = stringResource(R.string.menu_back)) },
        leadingIcon = { Text(text = "‹") },
        onClick = onBack,
    )
    val ring = stringResource(R.string.menu_summon_ring)
    targets.forEach { target ->
        val place = if (target.path.isEmpty()) ring else target.path.joinToString(" › ")
        val label =
            when (target.status) {
                SummonAddStatus.AVAILABLE -> place
                SummonAddStatus.ADDED -> stringResource(R.string.menu_summon_added, place)
                SummonAddStatus.FULL -> stringResource(R.string.menu_summon_full, place)
            }
        AppDrawerRowMenuItem(
            text = label,
            enabled = target.action != null,
            onClick = { target.action?.let(onAction) },
            onExpandedChange = onExpandedChange,
        )
    }
}
