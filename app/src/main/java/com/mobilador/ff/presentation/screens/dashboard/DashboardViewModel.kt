package com.mobilador.ff.presentation.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobilador.ff.accessibility.MobiladorAccessibilityService
import com.mobilador.ff.data.datastore.AppPreferences
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.SessionState
import com.mobilador.ff.domain.repository.DeviceRepository
import com.mobilador.ff.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val sessionState: SessionState = SessionState.IDLE,
    val activeProfile: MappingProfile? = null,
    val connectedDevices: List<PeripheralInfo> = emptyList(),
    val serviceAvailable: Boolean = false,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val deviceRepository: DeviceRepository,
    private val prefs: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                profileRepository.observeActive(),
                deviceRepository.getConnectedDevices(),
            ) { profile, devices ->
                DashboardUiState(
                    sessionState = MobiladorAccessibilityService.instance
                        ?.currentState ?: SessionState.IDLE,
                    activeProfile = profile,
                    connectedDevices = devices,
                    serviceAvailable = MobiladorAccessibilityService.instance != null,
                )
            }.collect { state -> _uiState.value = state }
        }
    }

    fun startSession() {
        MobiladorAccessibilityService.instance?.startSession()
    }

    fun pauseSession() {
        MobiladorAccessibilityService.instance?.pauseSession()
    }

    fun resumeSession() {
        MobiladorAccessibilityService.instance?.resumeSession()
    }

    fun stopSession() {
        MobiladorAccessibilityService.instance?.stopSession()
    }
}
