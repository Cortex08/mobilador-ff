package com.mobilador.ff.presentation.screens.wizard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobilador.ff.data.datastore.AppPreferences
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.profile.ProfileOperations
import com.mobilador.ff.domain.repository.DeviceRepository
import com.mobilador.ff.domain.repository.ProfileRepository
import com.mobilador.ff.permissions.PermissionsHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Total de etapas do assistente de primeira execução (Seção 11). */
const val WIZARD_TOTAL_STEPS = 8

data class WizardUiState(
    val step: Int = 1,
    val devices: List<PeripheralInfo> = emptyList(),
    val permissions: PermissionsHelper.PermissionStatus? = null,
    val createdProfile: MappingProfile? = null,
    val tapCount: Int = 0,
)

@HiltViewModel
class WizardViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val deviceRepository: DeviceRepository,
    private val appPreferences: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WizardUiState())
    val uiState: StateFlow<WizardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            deviceRepository.getConnectedDevices().collect { devices ->
                _uiState.value = _uiState.value.copy(devices = devices)
            }
        }
    }

    fun goNext() {
        _uiState.value = _uiState.value.copy(step = (_uiState.value.step + 1).coerceAtMost(WIZARD_TOTAL_STEPS))
    }

    fun goBack() {
        _uiState.value = _uiState.value.copy(step = (_uiState.value.step - 1).coerceAtLeast(1))
    }

    fun refreshPermissions(context: Context) {
        _uiState.value = _uiState.value.copy(permissions = PermissionsHelper.checkAll(context))
    }

    fun createFirstProfile() {
        if (_uiState.value.createdProfile != null) return
        viewModelScope.launch {
            val existing = _uiState.value.createdProfile?.let { listOf(it.name) } ?: emptyList()
            val profile = ProfileOperations.create(
                name = "Free Fire",
                now = System.currentTimeMillis(),
                referenceWidth = 1920,
                referenceHeight = 1080,
                existingNames = existing,
            )
            profileRepository.save(profile)
            profileRepository.setActive(profile.id)
            _uiState.value = _uiState.value.copy(createdProfile = profile)
        }
    }

    fun registerTap() {
        _uiState.value = _uiState.value.copy(tapCount = _uiState.value.tapCount + 1)
    }

    fun completeWizard(onComplete: () -> Unit) {
        viewModelScope.launch {
            appPreferences.setWizardCompleted(true)
            onComplete()
        }
    }
}
