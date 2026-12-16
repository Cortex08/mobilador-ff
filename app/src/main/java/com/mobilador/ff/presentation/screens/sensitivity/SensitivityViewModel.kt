package com.mobilador.ff.presentation.screens.sensitivity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobilador.ff.domain.engine.SensitivityManager
import com.mobilador.ff.domain.model.SensitivityPreset
import com.mobilador.ff.domain.model.SensitivitySettings
import com.mobilador.ff.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SensitivityViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val profileId: String = savedStateHandle["profileId"] ?: ""

    private val _settings = MutableStateFlow(SensitivitySettings())
    val settings: StateFlow<SensitivitySettings> = _settings.asStateFlow()

    init {
        viewModelScope.launch {
            _settings.value = profileRepository.getSensitivity(profileId)
        }
    }

    fun applyPreset(preset: SensitivityPreset) {
        _settings.value = SensitivityManager.applyPreset(_settings.value, preset)
        save()
    }

    fun updateHorizontal(value: Float) {
        _settings.value = SensitivityManager.edit(_settings.value) { it.copy(horizontal = value) }
        save()
    }

    fun updateVertical(value: Float) {
        _settings.value = SensitivityManager.edit(_settings.value) { it.copy(vertical = value) }
        save()
    }

    fun updateMovementMultiplier(value: Float) {
        _settings.value = SensitivityManager.edit(_settings.value) { it.copy(movementMultiplier = value) }
        save()
    }

    fun updateCursorSpeed(value: Float) {
        _settings.value = SensitivityManager.edit(_settings.value) { it.copy(cursorSpeed = value) }
        save()
    }

    fun toggleInvertX() {
        _settings.value = _settings.value.copy(invertX = !_settings.value.invertX)
        save()
    }

    fun toggleInvertY() {
        _settings.value = _settings.value.copy(invertY = !_settings.value.invertY)
        save()
    }

    fun toggleAcceleration() {
        _settings.value = _settings.value.copy(accelerationEnabled = !_settings.value.accelerationEnabled)
        save()
    }

    fun updateAcceleration(value: Float) {
        _settings.value = SensitivityManager.edit(_settings.value) { it.copy(acceleration = value) }
        save()
    }

    private fun save() {
        viewModelScope.launch {
            profileRepository.saveSensitivity(profileId, _settings.value)
        }
    }
}
