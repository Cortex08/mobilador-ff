package com.mobilador.ff.presentation.screens.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSource
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.profile.ProfileOperations
import com.mobilador.ff.domain.profile.ProfileValidator
import com.mobilador.ff.domain.profile.ValidationIssue
import com.mobilador.ff.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Qual entrada está sendo vinculada no momento (ver ControlEditorScreen).
 * CURSOR_TOGGLE é especial: não pertence a um [ControlMapping], mas ao perfil
 * inteiro (tecla que suspende a mira, Seção 10.1 / MappingProfile.cursorToggleKey).
 */
enum class BindSlot { PRIMARY, MODIFIER, UP, DOWN, LEFT, RIGHT, CURSOR_TOGGLE }

/** Controle removido recentemente, guardado só para o "Desfazer" (ver removeControl/undoRemoval). */
data class PendingRemoval(val control: ControlMapping, val index: Int)

data class EditorUiState(
    val profile: MappingProfile? = null,
    val selectedControlIndex: Int = -1,
    val showAddDialog: Boolean = false,
    val gridDivisions: Int = 20,
    val bindingSlot: BindSlot? = null,
    /** Problemas do perfil atual (ProfileValidator), recalculado a cada mudança — usado para
     *  avisar na hora (ex.: mesma tecla vinculada em dois controles), não só na importação. */
    val profileIssues: List<ValidationIssue> = emptyList(),
    /** Índice do controle selecionado aguardando confirmação de remoção. */
    val confirmRemoveIndex: Int = -1,
    /** Último controle removido: enquanto não-nulo, a tela mostra "Desfazer". */
    val pendingRemoval: PendingRemoval? = null,
)

@HiltViewModel
class ControlEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val profileId: String = savedStateHandle["profileId"] ?: ""

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            profileRepository.getById(profileId)?.let { profile ->
                _uiState.value = _uiState.value.copy(profile = profile, profileIssues = ProfileValidator.validate(profile))
            }
        }
    }

    fun selectControl(index: Int) {
        _uiState.value = _uiState.value.copy(selectedControlIndex = index)
    }

    fun showAddDialog() {
        _uiState.value = _uiState.value.copy(showAddDialog = true)
    }

    fun dismissAddDialog() {
        _uiState.value = _uiState.value.copy(showAddDialog = false)
    }

    fun addControl(type: ControlType, label: String) {
        val profile = _uiState.value.profile ?: return
        viewModelScope.launch {
            val updated = ProfileOperations.addControl(
                profile = profile,
                type = type,
                label = label,
                now = System.currentTimeMillis(),
            )
            profileRepository.save(updated)
            _uiState.value = _uiState.value.copy(
                profile = updated,
                showAddDialog = false,
                selectedControlIndex = updated.controls.size - 1,
                profileIssues = ProfileValidator.validate(updated),
            )
        }
    }

    fun moveControl(index: Int, newPosition: NormalizedPoint) {
        val profile = _uiState.value.profile ?: return
        if (index !in profile.controls.indices) return
        val snapped = ProfileOperations.snapToGrid(newPosition, _uiState.value.gridDivisions)
        val control = profile.controls[index]
        val updatedControl = control.copy(position = snapped)
        viewModelScope.launch {
            val updated = ProfileOperations.updateControl(
                profile = profile,
                control = updatedControl,
                now = System.currentTimeMillis(),
            )
            profileRepository.save(updated)
            _uiState.value = _uiState.value.copy(profile = updated, profileIssues = ProfileValidator.validate(updated))
        }
    }

    /** Pede confirmação antes de remover (ver confirmRemove/dismissRemoveConfirm). */
    fun requestRemoveSelected() {
        val index = _uiState.value.selectedControlIndex
        if (index < 0) return
        _uiState.value = _uiState.value.copy(confirmRemoveIndex = index)
    }

    fun dismissRemoveConfirm() {
        _uiState.value = _uiState.value.copy(confirmRemoveIndex = -1)
    }

    /** Remove de fato, depois da confirmação do diálogo, guardando o controle para "Desfazer". */
    fun confirmRemove() {
        val profile = _uiState.value.profile ?: return
        val index = _uiState.value.confirmRemoveIndex
        if (index !in profile.controls.indices) {
            _uiState.value = _uiState.value.copy(confirmRemoveIndex = -1)
            return
        }
        val removed = profile.controls[index]
        viewModelScope.launch {
            val updated = ProfileOperations.removeControl(
                profile = profile,
                controlId = removed.id,
                now = System.currentTimeMillis(),
            )
            profileRepository.save(updated)
            _uiState.value = _uiState.value.copy(
                profile = updated,
                selectedControlIndex = -1,
                confirmRemoveIndex = -1,
                pendingRemoval = PendingRemoval(removed, index),
                profileIssues = ProfileValidator.validate(updated),
            )
        }
    }

    /** Desiste do "Desfazer" (timeout na tela, ou outra ação começou). */
    fun dismissUndo() {
        _uiState.value = _uiState.value.copy(pendingRemoval = null)
    }

    fun undoRemoval() {
        val profile = _uiState.value.profile ?: return
        val pending = _uiState.value.pendingRemoval ?: return
        viewModelScope.launch {
            val updated = ProfileOperations.restoreControl(
                profile = profile,
                control = pending.control,
                index = pending.index,
                now = System.currentTimeMillis(),
            )
            profileRepository.save(updated)
            _uiState.value = _uiState.value.copy(
                profile = updated,
                pendingRemoval = null,
                selectedControlIndex = updated.controls.indexOfFirst { it.id == pending.control.id },
                profileIssues = ProfileValidator.validate(updated),
            )
        }
    }

    fun setGridDivisions(divisions: Int) {
        _uiState.value = _uiState.value.copy(gridDivisions = divisions.coerceIn(5, 50))
    }

    /**
     * Abre o diálogo que escuta a próxima tecla/clique físico. CURSOR_TOGGLE não
     * depende de haver um controle selecionado (é uma tecla global do perfil).
     */
    fun startBinding(slot: BindSlot) {
        if (slot != BindSlot.CURSOR_TOGGLE && _uiState.value.selectedControlIndex < 0) return
        _uiState.value = _uiState.value.copy(bindingSlot = slot)
    }

    fun cancelBinding() {
        _uiState.value = _uiState.value.copy(bindingSlot = null)
    }

    /** Chamado pelo diálogo de captura assim que uma tecla ou botão do mouse é pressionado. */
    fun applyBinding(source: InputSource) {
        val slot = _uiState.value.bindingSlot ?: return
        applyToSlot(slot, source)
        _uiState.value = _uiState.value.copy(bindingSlot = null)
    }

    fun clearBinding(slot: BindSlot) {
        applyToSlot(slot, null)
    }

    private fun applyToSlot(slot: BindSlot, source: InputSource?) {
        val profile = _uiState.value.profile ?: return

        if (slot == BindSlot.CURSOR_TOGGLE) {
            viewModelScope.launch {
                val updated = ProfileOperations.updateCursorToggleKey(profile, source, System.currentTimeMillis())
                profileRepository.save(updated)
                _uiState.value = _uiState.value.copy(profile = updated, profileIssues = ProfileValidator.validate(updated))
            }
            return
        }

        val index = _uiState.value.selectedControlIndex
        if (index !in profile.controls.indices) return
        val control = profile.controls[index]
        val updatedControl = when (slot) {
            BindSlot.PRIMARY -> control.copy(primary = source)
            BindSlot.MODIFIER -> control.copy(modifier = source)
            BindSlot.UP -> control.copy(up = source)
            BindSlot.DOWN -> control.copy(down = source)
            BindSlot.LEFT -> control.copy(left = source)
            BindSlot.RIGHT -> control.copy(right = source)
            BindSlot.CURSOR_TOGGLE -> return // tratado acima
        }
        viewModelScope.launch {
            val updated = ProfileOperations.updateControl(profile, updatedControl, System.currentTimeMillis())
            profileRepository.save(updated)
            _uiState.value = _uiState.value.copy(profile = updated, profileIssues = ProfileValidator.validate(updated))
        }
    }
}
