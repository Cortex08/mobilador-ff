package com.mobilador.ff.presentation.screens.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.domain.repository.DeviceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DevicesViewModel @Inject constructor(
    deviceRepository: DeviceRepository,
) : ViewModel() {

    val devices: StateFlow<List<PeripheralInfo>> = deviceRepository
        .getConnectedDevices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
