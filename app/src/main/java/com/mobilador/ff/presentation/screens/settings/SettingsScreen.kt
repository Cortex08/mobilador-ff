package com.mobilador.ff.presentation.screens.settings

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.mobilador.ff.R
import com.mobilador.ff.presentation.components.MobiladorTopBar
import com.mobilador.ff.presentation.components.SectionCard

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateDiagnostics: () -> Unit,
    onNavigatePrivacy: () -> Unit,
    onNavigateTerms: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var showUpdateDialog by remember { mutableStateOf(false) }

    // Atualiza permissões ao voltar para esta tela
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshPermissions()
        }
    }

    Scaffold(
        topBar = { MobiladorTopBar(title = stringResource(R.string.settings_title), onBack = onBack) },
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

            // --- Permissões ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.permissions_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SettingsRow(
                        title = stringResource(R.string.accessibility_service_row_title),
                        subtitle = stringResource(
                            if (state.accessibilityEnabled) R.string.status_enabled else R.string.status_disabled_tap_to_configure,
                        ),
                        onClick = viewModel::openAccessibilitySettings,
                    )
                    SettingsRow(
                        title = stringResource(R.string.overlay_permission_row_title),
                        subtitle = stringResource(
                            if (state.overlayPermissionGranted) R.string.status_allowed else R.string.status_disabled_tap_configure,
                        ),
                        onClick = viewModel::openOverlaySettings,
                    )
                }
            }

            // --- Tema ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.theme_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "SYSTEM" to stringResource(R.string.theme_system),
                            "LIGHT" to stringResource(R.string.theme_light),
                            "DARK" to stringResource(R.string.theme_dark),
                        ).forEach { (code, label) ->
                            FilterChip(
                                selected = state.theme == code,
                                onClick = { viewModel.setTheme(code) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            // --- Idioma ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.language_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "pt-BR" to stringResource(R.string.lang_pt_br),
                            "en" to stringResource(R.string.lang_en),
                            "es" to stringResource(R.string.lang_es),
                        ).forEach { (code, label) ->
                            FilterChip(
                                selected = state.language == code,
                                onClick = { viewModel.setLanguage(code) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            // --- Preferências de conexão ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.connection_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(
                        title = stringResource(R.string.autoconnect_usb_title),
                        subtitle = stringResource(R.string.autoconnect_usb_subtitle),
                        checked = state.autoConnectUsb,
                        onToggle = viewModel::toggleAutoConnectUsb,
                    )
                    SwitchRow(
                        title = stringResource(R.string.autoconnect_bt_title),
                        subtitle = stringResource(R.string.autoconnect_bt_subtitle),
                        checked = state.autoConnectBt,
                        onToggle = viewModel::toggleAutoConnectBt,
                    )
                    SwitchRow(
                        title = stringResource(R.string.vibrate_on_connect_title),
                        subtitle = stringResource(R.string.vibrate_on_connect_subtitle),
                        checked = state.vibrateOnConnect,
                        onToggle = viewModel::toggleVibrateOnConnect,
                    )
                }
            }

            // --- Overlay / HUD ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.overlay_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(
                        title = stringResource(R.string.aim_suspend_title),
                        subtitle = stringResource(R.string.aim_suspend_subtitle),
                        checked = state.aimSuspended,
                        onToggle = viewModel::toggleAimSuspended,
                    )
                    SwitchRow(
                        title = stringResource(R.string.show_hud_title),
                        subtitle = stringResource(R.string.show_hud_subtitle),
                        checked = state.overlayEnabled,
                        onToggle = viewModel::toggleOverlayEnabled,
                    )
                    SwitchRow(
                        title = stringResource(R.string.mapping_guide_title),
                        checked = state.mappingGuideEnabled,
                        onToggle = viewModel::toggleMappingGuideEnabled,
                    )
                    SwitchRow(
                        title = stringResource(R.string.fps_counter_title),
                        checked = state.fpsCounterEnabled,
                        onToggle = viewModel::toggleFpsCounterEnabled,
                    )
                    if (state.overlayEnabled) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.overlay_opacity_label),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Slider(
                            value = state.overlayOpacity.toFloat(),
                            onValueChange = { viewModel.setOverlayOpacity(it.toInt()) },
                            valueRange = 10f..100f,
                        )
                    }
                }
            }

            // --- Diagnóstico ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.diagnostics_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(
                        title = stringResource(R.string.diagnostics_enabled_title),
                        subtitle = stringResource(R.string.diagnostics_enabled_subtitle),
                        checked = state.diagnosticsEnabled,
                        onToggle = viewModel::toggleDiagnosticsEnabled,
                    )
                    SettingsRow(title = stringResource(R.string.diagnostics_row_title), onClick = onNavigateDiagnostics)
                }
            }

            // --- Links ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.about_section_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SettingsRow(title = stringResource(R.string.privacy_policy_row_title), onClick = onNavigatePrivacy)
                    SettingsRow(title = stringResource(R.string.terms_row_title), onClick = onNavigateTerms)
                    SettingsRow(
                        title = stringResource(R.string.check_updates_row_title),
                        onClick = { showUpdateDialog = true },
                    )
                    SettingsRow(title = stringResource(R.string.version_row_title), subtitle = state.versionName)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text(stringResource(R.string.update_check_dialog_title)) },
            text = { Text(stringResource(R.string.update_check_dialog_message, state.versionName)) },
            confirmButton = {
                TextButton(onClick = { showUpdateDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.NavigateNext,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
