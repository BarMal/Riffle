package com.riffle.app.launcher

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.riffle.app.R
import com.riffle.core.domain.launcher.summon.SummonDockMode
import com.riffle.core.domain.launcher.summon.SummonSettings

/** Settings › Summon › Dock: the Dock's apps by the thumb, or the Dock itself at its edge (and whether it shows). */
@Composable
internal fun SummonDockSettings(
    summon: SummonSettings,
    set: (SummonSettings) -> Unit,
) {
    val floating = stringResource(R.string.setting_summon_dock_floating)
    val docked = stringResource(R.string.setting_summon_dock_docked)
    SettingsChoiceRow(
        modifier = Modifier.settingAnchor(SettingKey.SUMMON_DOCK),
        title = SettingKey.SUMMON_DOCK.label(),
        subtitle =
            stringResource(
                when (summon.dockMode) {
                    SummonDockMode.FLOATING -> R.string.setting_summon_dock_floating_subtitle
                    SummonDockMode.DOCKED -> R.string.setting_summon_dock_docked_subtitle
                },
            ),
        options = SummonDockMode.entries,
        selected = summon.dockMode,
        onSelect = { mode -> set(summon.copy(dockMode = mode)) },
        label = { mode ->
            when (mode) {
                SummonDockMode.FLOATING -> floating
                SummonDockMode.DOCKED -> docked
            }
        },
    )
    if (summon.dockMode == SummonDockMode.DOCKED) {
        SettingsSwitchRow(
            modifier = Modifier.settingAnchor(SettingKey.SUMMON_DOCK_SHOWN),
            title = SettingKey.SUMMON_DOCK_SHOWN.label(),
            subtitle = stringResource(R.string.setting_summon_dock_shown_subtitle),
            checked = summon.dockShown,
            onCheckedChange = { on -> set(summon.copy(dockShown = on)) },
        )
    }
}
