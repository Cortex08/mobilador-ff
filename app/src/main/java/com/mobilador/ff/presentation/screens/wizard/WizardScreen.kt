package com.mobilador.ff.presentation.screens.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mobilador.ff.R
import com.mobilador.ff.diagnostics.DiagnosticsReport
import com.mobilador.ff.domain.device.ConnectionTransport
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.permissions.PermissionsHelper
import com.mobilador.ff.presentation.components.PrimaryButton
import com.mobilador.ff.presentation.components.SecondaryButton
import com.mobilador.ff.presentation.components.SectionCard

@Composable
fun WizardScreen(
    onComplete: () -> Unit,
    viewModel: WizardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Reavalia permissões sempre que a tela volta ao primeiro plano
    // (o usuário pode ter acabado de voltar das Configurações do Android).
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { viewModel.refreshPermissions(context) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            LinearProgressIndicator(
                progress = { state.step / WIZARD_TOTAL_STEPS.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.wizard_step_of, state.step, WIZARD_TOTAL_STEPS),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                when (state.step) {
                    1 -> StepPresentation()
                    2 -> StepPeripherals(state.devices)
                    3 -> StepCompatibility(state.devices)
                    4 -> StepPermissions(state.permissions)
                    5 -> StepFirstProfile(state.createdProfile) { viewModel.createFirstProfile() }
                    6 -> StepControls(state.createdProfile)
                    7 -> StepDemoTest(state.tapCount) { viewModel.registerTap() }
                    8 -> StepFinalDiagnostics()
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.step > 1) {
                    SecondaryButton(
                        text = stringResource(R.string.action_back),
                        onClick = viewModel::goBack,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.step < WIZARD_TOTAL_STEPS) {
                    PrimaryButton(
                        text = stringResource(R.string.action_next),
                        onClick = viewModel::goNext,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PrimaryButton(
                        text = stringResource(R.string.action_finish),
                        onClick = { viewModel.completeWizard(onComplete) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StepTitle(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))
    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun StepPresentation() {
    StepTitle(stringResource(R.string.wizard_step1_title), stringResource(R.string.wizard_step1_body))
}

@Composable
private fun DeviceRow(device: PeripheralInfo) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (device.isKeyboard) Icons.Default.Keyboard else Icons.Default.Mouse,
            contentDescription = null,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = device.state.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Icon(
            imageVector = if (device.transport == ConnectionTransport.USB) Icons.Default.Usb else Icons.Default.Bluetooth,
            contentDescription = null,
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (device.isUsable) Icons.Default.CheckCircle else Icons.Default.Error,
            contentDescription = null,
            tint = if (device.isUsable) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun StepPeripherals(devices: List<PeripheralInfo>) {
    StepTitle(stringResource(R.string.wizard_step2_title), stringResource(R.string.wizard_step2_body))
    if (devices.isEmpty()) {
        Text(stringResource(R.string.wizard_no_devices), color = MaterialTheme.colorScheme.secondary)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            devices.forEach { device -> SectionCard { DeviceRow(device) } }
        }
    }
}

@Composable
private fun StepCompatibility(devices: List<PeripheralInfo>) {
    StepTitle(stringResource(R.string.wizard_step3_title), stringResource(R.string.wizard_step3_body))
    if (devices.isEmpty()) {
        Text(stringResource(R.string.wizard_no_devices), color = MaterialTheme.colorScheme.secondary)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            devices.forEach { device -> SectionCard { DeviceRow(device) } }
        }
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onRequest: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Error,
            contentDescription = null,
            tint = if (granted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.width(12.dp))
        Text(label, modifier = Modifier.weight(1f))
        if (!granted) {
            SecondaryButton(text = stringResource(R.string.action_settings), onClick = onRequest, modifier = Modifier.width(140.dp))
        }
    }
}

@Composable
private fun StepPermissions(status: PermissionsHelper.PermissionStatus?) {
    val context = LocalContext.current
    StepTitle(stringResource(R.string.wizard_step4_title), stringResource(R.string.wizard_step4_body))
    val s = status ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionCard {
            PermissionRow(stringResource(R.string.accessibility_service_row_title), s.accessibilityEnabled) {
                PermissionsHelper.openAccessibilitySettings(context)
            }
        }
        SectionCard {
            PermissionRow(stringResource(R.string.overlay_permission_row_title), s.overlayGranted) {
                PermissionsHelper.openOverlaySettings(context)
            }
        }
    }
}

@Composable
private fun StepFirstProfile(created: com.mobilador.ff.domain.model.MappingProfile?, onCreate: () -> Unit) {
    StepTitle(stringResource(R.string.wizard_step5_title), stringResource(R.string.wizard_step5_body))
    LaunchedEffect(Unit) { if (created == null) onCreate() }
    if (created != null) {
        SectionCard {
            Text(
                text = stringResource(R.string.wizard_profile_created, created.name, created.controls.size),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun StepControls(profile: com.mobilador.ff.domain.model.MappingProfile?) {
    StepTitle(stringResource(R.string.wizard_step6_title), stringResource(R.string.wizard_step6_body))
    if (profile != null) {
        SectionCard {
            Column(Modifier.padding(16.dp)) {
                profile.controls.forEach { control ->
                    Text("• ${control.label}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun StepDemoTest(tapCount: Int, onTap: () -> Unit) {
    StepTitle(stringResource(R.string.wizard_step7_title), stringResource(R.string.wizard_step7_body))
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .background(
                color = if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable {
                pressed = !pressed
                onTap()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.TouchApp, contentDescription = null)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.wizard_tap_test_area))
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(stringResource(R.string.wizard_tap_count, tapCount), color = MaterialTheme.colorScheme.secondary)
}

@Composable
private fun StepFinalDiagnostics() {
    val context = LocalContext.current
    var report by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { report = DiagnosticsReport.generate(context) }
    StepTitle(stringResource(R.string.wizard_step8_title), stringResource(R.string.wizard_step8_body))
    Text(
        text = report,
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
    )
}
