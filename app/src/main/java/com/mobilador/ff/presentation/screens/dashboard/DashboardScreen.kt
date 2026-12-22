package com.mobilador.ff.presentation.screens.dashboard

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mobilador.ff.R
import com.mobilador.ff.domain.model.SessionState
import com.mobilador.ff.integration.FreeFirePackages
import com.mobilador.ff.presentation.components.MobiladorTopBar
import com.mobilador.ff.presentation.components.PrimaryButton
import com.mobilador.ff.presentation.components.SecondaryButton
import com.mobilador.ff.presentation.components.SectionCard
import com.mobilador.ff.presentation.components.StatusIndicator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateDevices: () -> Unit,
    onNavigateProfiles: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateEditor: (String) -> Unit,
    onNavigateTestMapping: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            MobiladorTopBar(
                title = stringResource(R.string.app_name),
                actions = {
                    IconButton(onClick = onNavigateSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.action_settings))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            // --- Abrir Free Fire ---
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                onClick = {
                    val intent = FreeFirePackages.launchIntent(context) ?: FreeFirePackages.playStoreIntent()
                    runCatching { context.startActivity(intent) }
                        .onFailure { if (it is ActivityNotFoundException) { /* sem Play Store disponível; ignora silenciosamente */ } }
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Default.SportsEsports,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.action_open_free_fire),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(
                            text = stringResource(R.string.open_free_fire_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            // --- Estado da sessão ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.session_section_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusIndicator(
                            label = stringResource(R.string.label_state),
                            value = state.sessionState.label(),
                            modifier = Modifier.weight(1f),
                        )
                        StatusIndicator(
                            label = stringResource(R.string.label_service),
                            value = stringResource(
                                if (state.serviceAvailable) R.string.service_active else R.string.service_inactive,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SessionControls(
                        sessionState = state.sessionState,
                        serviceAvailable = state.serviceAvailable,
                        hasProfile = state.activeProfile != null,
                        hasDevices = state.connectedDevices.isNotEmpty(),
                        onStart = viewModel::startSession,
                        onPause = viewModel::pauseSession,
                        onResume = viewModel::resumeSession,
                        onStop = viewModel::stopSession,
                    )
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = onNavigateTestMapping,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Text(stringResource(R.string.action_test_mapping))
                    }
                }
            }

            // --- Perfil ativo ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.active_profile_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (state.activeProfile != null) {
                        Text(
                            text = state.activeProfile!!.name,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(
                                R.string.controls_mapped_count,
                                state.activeProfile!!.controls.size,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row {
                            SecondaryButton(
                                text = stringResource(R.string.action_edit),
                                onClick = { onNavigateEditor(state.activeProfile!!.id) },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            SecondaryButton(
                                text = stringResource(R.string.action_switch),
                                onClick = onNavigateProfiles,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.no_profile_selected),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(text = stringResource(R.string.action_choose_profile), onClick = onNavigateProfiles)
                    }
                }
            }

            // --- Dispositivos ---
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.devices_section_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (state.connectedDevices.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_devices_connected),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else {
                        state.connectedDevices.forEach { device ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Icon(
                                    Icons.Default.Keyboard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(device.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = stringResource(
                                            R.string.device_status_line,
                                            device.transport.name,
                                            stringResource(
                                                if (device.isUsable) R.string.device_status_ready else R.string.device_status_incompatible,
                                            ),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = stringResource(R.string.action_view_all), onClick = onNavigateDevices)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SessionControls(
    sessionState: SessionState,
    serviceAvailable: Boolean,
    hasProfile: Boolean,
    hasDevices: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    when (sessionState) {
        SessionState.IDLE, SessionState.STOPPED -> {
            PrimaryButton(
                text = stringResource(R.string.action_start_session),
                onClick = onStart,
                enabled = serviceAvailable && hasProfile && hasDevices,
            )
            if (!serviceAvailable) {
                Text(
                    text = stringResource(R.string.accessibility_service_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        SessionState.ACTIVE -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = stringResource(R.string.action_pause),
                    onClick = onPause,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = stringResource(R.string.action_stop),
                    onClick = onStop,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        SessionState.PAUSED -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = stringResource(R.string.action_resume),
                    onClick = onResume,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = stringResource(R.string.action_stop),
                    onClick = onStop,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        SessionState.ERROR -> {
            PrimaryButton(text = stringResource(R.string.action_retry), onClick = onStart)
        }
        else -> {
            // DEVICE_CONNECTED, CONFIGURING, READY — aguardando
            Text(
                text = stringResource(R.string.status_preparing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun SessionState.label(): String = when (this) {
    SessionState.IDLE -> stringResource(R.string.session_state_idle)
    SessionState.DEVICE_CONNECTED -> stringResource(R.string.session_state_device_connected)
    SessionState.CONFIGURING -> stringResource(R.string.session_state_configuring)
    SessionState.READY -> stringResource(R.string.session_state_ready)
    SessionState.ACTIVE -> stringResource(R.string.session_state_active)
    SessionState.PAUSED -> stringResource(R.string.session_state_paused)
    SessionState.ERROR -> stringResource(R.string.session_state_error)
    SessionState.STOPPED -> stringResource(R.string.session_state_stopped)
}
