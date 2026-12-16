package com.mobilador.ff.presentation.screens.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.mobilador.ff.domain.device.ConnectionTransport
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.presentation.components.MobiladorTopBar
import com.mobilador.ff.presentation.components.SectionCard

@Composable
fun DevicesScreen(
    onBack: () -> Unit,
    viewModel: DevicesViewModel = hiltViewModel(),
) {
    val devices by viewModel.devices.collectAsState()

    Scaffold(
        topBar = { MobiladorTopBar(title = stringResource(R.string.devices_title), onBack = onBack) },
    ) { padding ->
        if (devices.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.no_devices_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.no_devices_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Spacer(Modifier.height(8.dp)) }
                items(devices) { device ->
                    DeviceCard(device)
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun DeviceCard(device: PeripheralInfo) {
    SectionCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = if (device.hasMouse) Icons.Default.Mouse else Icons.Default.Keyboard
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (device.isUsable) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(device.name, style = MaterialTheme.typography.bodyLarge)
                val transportLabel = stringResource(
                    when (device.transport) {
                        ConnectionTransport.USB -> R.string.transport_usb
                        ConnectionTransport.BLUETOOTH -> R.string.transport_bluetooth
                        else -> R.string.transport_unknown
                    },
                )
                val keyboardSuffix = stringResource(R.string.suffix_keyboard)
                val mouseSuffix = stringResource(R.string.suffix_mouse)
                Text(
                    text = buildString {
                        append(transportLabel)
                        if (device.hasKeyboard) append(keyboardSuffix)
                        if (device.hasMouse) append(mouseSuffix)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            val transportIcon = when (device.transport) {
                ConnectionTransport.USB -> Icons.Default.Usb
                ConnectionTransport.BLUETOOTH -> Icons.Default.Bluetooth
                else -> null
            }
            if (transportIcon != null) {
                androidx.compose.material3.Icon(
                    imageVector = transportIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}
