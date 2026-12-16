package com.mobilador.ff.presentation.screens.sensitivity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mobilador.ff.R
import com.mobilador.ff.domain.engine.SensitivityManager
import com.mobilador.ff.domain.model.SensitivityPreset
import com.mobilador.ff.presentation.components.MobiladorTopBar
import com.mobilador.ff.presentation.components.SectionCard

@Composable
fun SensitivityScreen(
    profileId: String,
    onBack: () -> Unit,
    viewModel: SensitivityViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()

    Scaffold(
        topBar = { MobiladorTopBar(title = stringResource(R.string.sensitivity_title), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            // Presets
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.presets_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SensitivityPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.preset == preset,
                                onClick = { viewModel.applyPreset(preset) },
                                label = {
                                    Text(
                                        stringResource(
                                            when (preset) {
                                                SensitivityPreset.LOW -> R.string.preset_low
                                                SensitivityPreset.MEDIUM -> R.string.preset_medium
                                                SensitivityPreset.HIGH -> R.string.preset_high
                                                SensitivityPreset.CUSTOM -> R.string.preset_custom
                                            },
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Sliders
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.aim_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SliderRow(
                        label = stringResource(R.string.label_horizontal),
                        value = settings.horizontal,
                        onValueChange = viewModel::updateHorizontal,
                    )
                    SliderRow(
                        label = stringResource(R.string.label_vertical),
                        value = settings.vertical,
                        onValueChange = viewModel::updateVertical,
                    )
                }
            }

            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.movement_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SliderRow(
                        label = stringResource(R.string.label_multiplier),
                        value = settings.movementMultiplier,
                        onValueChange = viewModel::updateMovementMultiplier,
                    )
                    SliderRow(
                        label = stringResource(R.string.label_cursor_speed),
                        value = settings.cursorSpeed,
                        onValueChange = viewModel::updateCursorSpeed,
                    )
                }
            }

            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.options_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(stringResource(R.string.label_invert_x), settings.invertX, viewModel::toggleInvertX)
                    SwitchRow(stringResource(R.string.label_invert_y), settings.invertY, viewModel::toggleInvertY)
                    SwitchRow(stringResource(R.string.label_acceleration), settings.accelerationEnabled, viewModel::toggleAcceleration)
                    if (settings.accelerationEnabled) {
                        SliderRow(
                            label = stringResource(R.string.label_acceleration_curve),
                            value = settings.acceleration,
                            onValueChange = viewModel::updateAcceleration,
                            valueRange = SensitivityManager.MIN_ACCELERATION..SensitivityManager.MAX_ACCELERATION,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = SensitivityManager.MIN_VALUE..SensitivityManager.MAX_VALUE,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("%.1f".format(value), style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
