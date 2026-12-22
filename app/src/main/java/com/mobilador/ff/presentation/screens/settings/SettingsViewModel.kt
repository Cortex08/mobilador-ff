package com.mobilador.ff.presentation.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobilador.ff.BuildConfig
import com.mobilador.ff.accessibility.MobiladorAccessibilityService
import com.mobilador.ff.data.datastore.AppPreferences
import com.mobilador.ff.permissions.PermissionsHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val theme: String = "SYSTEM",
    val language: String = "pt-BR",
    val autoConnectUsb: Boolean = true,
    val autoConnectBt: Boolean = true,
    val overlayEnabled: Boolean = true,
    val overlayOpacity: Int = 80,
    val mappingGuideEnabled: Boolean = false,
    val fpsCounterEnabled: Boolean = false,
    val aimSuspended: Boolean = false,
    val vibrateOnConnect: Boolean = true,
    val diagnosticsEnabled: Boolean = true,
    val accessibilityEnabled: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val versionName: String = BuildConfig.VERSION_NAME,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: AppPreferences,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                theme = prefs.theme.first(),
                language = prefs.language.first(),
                autoConnectUsb = prefs.autoConnectUsb.first(),
                autoConnectBt = prefs.autoConnectBt.first(),
                overlayEnabled = prefs.overlayEnabled.first(),
                overlayOpacity = prefs.overlayOpacity.first(),
                mappingGuideEnabled = prefs.mappingGuideEnabled.first(),
                fpsCounterEnabled = prefs.fpsCounterEnabled.first(),
                aimSuspended = MobiladorAccessibilityService.instance?.aimSuspended ?: false,
                vibrateOnConnect = prefs.vibrateOnConnect.first(),
                diagnosticsEnabled = prefs.diagnosticsEnabled.first(),
                accessibilityEnabled = PermissionsHelper.isAccessibilityServiceEnabled(context),
                overlayPermissionGranted = PermissionsHelper.canDrawOverlays(context),
            )
        }
    }

    fun setTheme(value: String) {
        viewModelScope.launch {
            prefs.setTheme(value)
            _uiState.value = _uiState.value.copy(theme = value)
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            prefs.setLanguage(lang)
            _uiState.value = _uiState.value.copy(language = lang)
        }
    }

    fun toggleAutoConnectUsb() {
        viewModelScope.launch {
            val newValue = !_uiState.value.autoConnectUsb
            prefs.setAutoConnectUsb(newValue)
            _uiState.value = _uiState.value.copy(autoConnectUsb = newValue)
        }
    }

    fun toggleAutoConnectBt() {
        viewModelScope.launch {
            val newValue = !_uiState.value.autoConnectBt
            prefs.setAutoConnectBt(newValue)
            _uiState.value = _uiState.value.copy(autoConnectBt = newValue)
        }
    }

    fun toggleOverlayEnabled() {
        viewModelScope.launch {
            val newValue = !_uiState.value.overlayEnabled
            prefs.setOverlayEnabled(newValue)
            _uiState.value = _uiState.value.copy(overlayEnabled = newValue)
        }
    }

    fun setOverlayOpacity(value: Int) {
        viewModelScope.launch {
            prefs.setOverlayOpacity(value)
            _uiState.value = _uiState.value.copy(overlayOpacity = value)
        }
    }

    fun toggleMappingGuideEnabled() {
        viewModelScope.launch {
            val newValue = !_uiState.value.mappingGuideEnabled
            prefs.setMappingGuideEnabled(newValue)
            _uiState.value = _uiState.value.copy(mappingGuideEnabled = newValue)
        }
    }

    fun toggleFpsCounterEnabled() {
        viewModelScope.launch {
            val newValue = !_uiState.value.fpsCounterEnabled
            prefs.setFpsCounterEnabled(newValue)
            _uiState.value = _uiState.value.copy(fpsCounterEnabled = newValue)
        }
    }

    /**
     * "Suspender mira": ao contrário das outras opções de Overlay/HUD, não é
     * uma preferência persistida — é o modo atual (AIM/CURSOR) do serviço de
     * acessibilidade em execução, igual ao que o painel rápido já fazia.
     */
    fun toggleAimSuspended() {
        val newValue = !_uiState.value.aimSuspended
        MobiladorAccessibilityService.instance?.setAimSuspended(newValue)
        _uiState.value = _uiState.value.copy(aimSuspended = newValue)
    }

    fun toggleVibrateOnConnect() {
        viewModelScope.launch {
            val newValue = !_uiState.value.vibrateOnConnect
            prefs.setVibrateOnConnect(newValue)
            _uiState.value = _uiState.value.copy(vibrateOnConnect = newValue)
        }
    }

    fun toggleDiagnosticsEnabled() {
        viewModelScope.launch {
            val newValue = !_uiState.value.diagnosticsEnabled
            prefs.setDiagnosticsEnabled(newValue)
            _uiState.value = _uiState.value.copy(diagnosticsEnabled = newValue)
        }
    }

    fun openAccessibilitySettings() {
        PermissionsHelper.openAccessibilitySettings(context)
    }

    fun openOverlaySettings() {
        PermissionsHelper.openOverlaySettings(context)
    }

    fun refreshPermissions() {
        _uiState.value = _uiState.value.copy(
            accessibilityEnabled = PermissionsHelper.isAccessibilityServiceEnabled(context),
            overlayPermissionGranted = PermissionsHelper.canDrawOverlays(context),
            aimSuspended = MobiladorAccessibilityService.instance?.aimSuspended ?: _uiState.value.aimSuspended,
        )
    }
}
