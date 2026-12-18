package com.riffle.app.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riffle.app.R
import com.riffle.app.launcher.summon.summonFeelChoiceOf
import com.riffle.app.launcher.summon.summonFeelChoices
import com.riffle.app.launcher.summon.withFeelPreset
import com.riffle.core.domain.launcher.summon.SUMMON_ACCEPT_MILLIS_RANGE
import com.riffle.core.domain.launcher.summon.SUMMON_ARM_MILLIS_RANGE
import com.riffle.core.domain.launcher.summon.SUMMON_PUSH_THROUGH_DP_RANGE
import com.riffle.core.domain.launcher.summon.SUMMON_SLIDE_MILLIS_RANGE
import com.riffle.core.domain.launcher.summon.SummonSettings

internal const val SUMMON_TIMING_STEP = 25
private const val SLIDE_STEP = 50
private const val PUSH_THROUGH_STEP = 4

/**
 * Settings > Home > Summon > Feel: Quick, Standard or Careful (or Custom, when the two values were set apart in
 * Advanced), the practice ring to try it on, and the two values themselves under Advanced. Every change is one
 * [SummonSettings.withFeel].
 */
@Composable
internal fun SummonFeelSection(
    summon: SummonSettings,
    set: (SummonSettings) -> Unit,
) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    val choice = summonFeelChoiceOf(summon.feel)
    SettingsSection(title = stringResource(R.string.settings_summon_feel_section)) {
        SettingsListRow(
            title = SettingKey.SUMMON_FEEL.label(),
            subtitle = stringResource(R.string.settings_summon_feel_subtitle),
        )
        Column(Modifier.settingAnchor(SettingKey.SUMMON_FEEL)) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                summonFeelChoices().forEach { option ->
                    SettingsRadioOptionRow(
                        title = stringResource(option.label),
                        selected = option == choice,
                        onClick = { set(summon.withFeelPreset(option.preset)) },
                    )
                }
                if (choice == null) {
                    SettingsRadioOptionRow(
                        title = stringResource(R.string.summon_settings_feel_custom),
                        selected = true,
                        onClick = { advanced = true },
                    )
                }
                SettingsSecondaryText(
                    text =
                        stringResource(
                            choice?.description ?: R.string.summon_settings_feel_custom_description,
                        ),
                )
            }
            SummonPracticeCard(summon.feel)
            SettingsClickableRow(
                title = stringResource(R.string.settings_summon_feel_advanced),
                onClick = { advanced = !advanced },
                trailingContent = {
                    Icon(
                        if (advanced) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                    )
                },
            )
        }
        if (advanced) SummonAdvancedFeel(summon, set)
    }
}

@Composable
private fun SummonAdvancedFeel(
    summon: SummonSettings,
    set: (SummonSettings) -> Unit,
) {
    val context = LocalContext.current
    SummonTimingSlider(
        key = SettingKey.SUMMON_ARM_TIME,
        value = summon.feel.armMillis,
        values = SUMMON_ARM_MILLIS_RANGE step SUMMON_TIMING_STEP,
    ) { set(summon.withFeel(summon.feel.copy(armMillis = it))) }
    SettingsSteppedSlider(
        modifier = Modifier.settingAnchor(SettingKey.SUMMON_PUSH_THROUGH),
        title = SettingKey.SUMMON_PUSH_THROUGH.label(),
        value = summon.feel.pushThroughDp,
        values = SUMMON_PUSH_THROUGH_DP_RANGE step PUSH_THROUGH_STEP,
        valueLabel = { context.getString(R.string.settings_summon_dp, it) },
        onValueChange = { set(summon.withFeel(summon.feel.copy(pushThroughDp = it))) },
    )
    SummonTimingSlider(
        key = SettingKey.SUMMON_ACCEPT_TIME,
        value = summon.timings.acceptMillis,
        values = SUMMON_ACCEPT_MILLIS_RANGE step SUMMON_TIMING_STEP,
    ) { set(summon.copy(timings = summon.timings.copy(acceptMillis = it))) }
    SummonSlideSlider(summon, set)
}

/** How fast the ring slides between levels; it belongs to both rings, so it is not part of the feel. */
@Composable
internal fun SummonSlideSlider(
    summon: SummonSettings,
    set: (SummonSettings) -> Unit,
) {
    SummonTimingSlider(
        key = SettingKey.SUMMON_SLIDE_TIME,
        value = summon.timings.slideMillis,
        values = SUMMON_SLIDE_MILLIS_RANGE step SLIDE_STEP,
    ) { set(summon.copy(timings = summon.timings.copy(slideMillis = it))) }
}

@Composable
internal fun SummonTimingSlider(
    key: SettingKey,
    value: Int,
    values: IntProgression,
    onValueChange: (Int) -> Unit,
) {
    val context = LocalContext.current
    SettingsSteppedSlider(
        modifier = Modifier.settingAnchor(key),
        title = key.label(),
        value = value,
        values = values,
        valueLabel = { context.getString(R.string.settings_summon_millis, it) },
        onValueChange = onValueChange,
    )
}
