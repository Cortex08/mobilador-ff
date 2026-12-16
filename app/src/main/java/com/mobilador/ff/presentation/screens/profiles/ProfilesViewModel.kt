package com.mobilador.ff.presentation.screens.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.profile.ProfileCodec
import com.mobilador.ff.domain.profile.ProfileOperations
import com.mobilador.ff.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed class ProfileMessage {
    data object ImportSuccess : ProfileMessage()
    data class ImportError(val reason: String) : ProfileMessage()
    data object ExportSuccess : ProfileMessage()
    data class ExportError(val reason: String) : ProfileMessage()
    data class RenameError(val reason: String) : ProfileMessage()
}

data class ProfilesUiState(
    val profiles: List<MappingProfile> = emptyList(),
    val activeProfileId: String? = null,
    val showRenameDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val selectedProfile: MappingProfile? = null,
    val profileToExport: MappingProfile? = null,
    val message: ProfileMessage? = null,
)

@HiltViewModel
class ProfilesViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfilesUiState())
    val uiState: StateFlow<ProfilesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            profileRepository.observeAll().collect { profiles ->
                _uiState.value = _uiState.value.copy(profiles = profiles)
            }
        }
        viewModelScope.launch {
            profileRepository.observeActive().map { it?.id }.collect { id ->
                _uiState.value = _uiState.value.copy(activeProfileId = id)
            }
        }
    }

    fun createProfile(name: String) {
        viewModelScope.launch {
            val existingNames = _uiState.value.profiles.map { it.name }
            val profile = ProfileOperations.create(
                name = name,
                now = System.currentTimeMillis(),
                referenceWidth = 1920,
                referenceHeight = 1080,
                existingNames = existingNames,
            )
            profileRepository.save(profile)
        }
    }

    fun setActive(profileId: String) {
        viewModelScope.launch {
            profileRepository.setActive(profileId)
        }
    }

    fun duplicateProfile(profile: MappingProfile) {
        viewModelScope.launch {
            val existingNames = _uiState.value.profiles.map { it.name }
            val copy = ProfileOperations.duplicate(
                profile = profile,
                now = System.currentTimeMillis(),
                existingNames = existingNames,
            )
            profileRepository.save(copy)
        }
    }

    fun renameProfile(profile: MappingProfile, newName: String) {
        viewModelScope.launch {
            ProfileOperations.rename(profile, newName, System.currentTimeMillis()).fold(
                onSuccess = { renamed ->
                    profileRepository.save(renamed)
                    dismissDialogs()
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        message = ProfileMessage.RenameError(error.message ?: ""),
                    )
                    dismissDialogs()
                },
            )
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            profileRepository.delete(profileId)
            dismissDialogs()
        }
    }

    fun restoreDefaults(profile: MappingProfile) {
        viewModelScope.launch {
            val restored = ProfileOperations.restoreDefaults(profile, System.currentTimeMillis())
            profileRepository.save(restored)
        }
    }

    fun showRenameDialog(profile: MappingProfile) {
        _uiState.value = _uiState.value.copy(
            showRenameDialog = true,
            selectedProfile = profile,
        )
    }

    fun showDeleteDialog(profile: MappingProfile) {
        _uiState.value = _uiState.value.copy(
            showDeleteDialog = true,
            selectedProfile = profile,
        )
    }

    fun dismissDialogs() {
        _uiState.value = _uiState.value.copy(
            showRenameDialog = false,
            showDeleteDialog = false,
            selectedProfile = null,
        )
    }

    fun exportProfile(profile: MappingProfile): String {
        return ProfileCodec.encode(profile)
    }

    fun requestExport(profile: MappingProfile) {
        _uiState.value = _uiState.value.copy(profileToExport = profile)
    }

    fun clearExportRequest() {
        _uiState.value = _uiState.value.copy(profileToExport = null)
    }

    fun onExportFinished(success: Boolean, reason: String? = null) {
        _uiState.value = _uiState.value.copy(
            message = if (success) ProfileMessage.ExportSuccess else ProfileMessage.ExportError(reason ?: ""),
        )
    }

    fun importProfile(text: String) {
        viewModelScope.launch {
            ProfileCodec.decode(
                text = text,
                newId = UUID.randomUUID().toString(),
                now = System.currentTimeMillis(),
            ).fold(
                onSuccess = { profile ->
                    profileRepository.save(profile)
                    _uiState.value = _uiState.value.copy(message = ProfileMessage.ImportSuccess)
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        message = ProfileMessage.ImportError(error.message ?: ""),
                    )
                },
            )
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }
}
