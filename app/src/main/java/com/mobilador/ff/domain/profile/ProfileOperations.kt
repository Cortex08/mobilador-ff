package com.mobilador.ff.domain.profile

import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSource
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.NormalizedPoint
import java.util.UUID

/**
 * Operações puras sobre perfis (Seção 5.4 / 5.6): criar, renomear, duplicar e editar
 * controles. Não persistem nada — o ProfileManager (camada Android) grava o resultado.
 */
object ProfileOperations {
    const val MAX_NAME_LENGTH = 40

    fun newId(): String = UUID.randomUUID().toString()

    fun newControlId(): String = "c-" + UUID.randomUUID().toString().take(8)

    fun normalizeName(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    /** @return código do problema, ou null se o nome é válido. */
    fun nameProblem(name: String): IssueCode? {
        val n = normalizeName(name)
        return when {
            n.isEmpty() -> IssueCode.EMPTY_NAME
            n.length > MAX_NAME_LENGTH -> IssueCode.NAME_TOO_LONG
            else -> null
        }
    }

    fun create(name: String, now: Long, referenceWidth: Int, referenceHeight: Int, existingNames: Collection<String>): MappingProfile {
        val base = normalizeName(name).ifEmpty { DefaultProfiles.DEFAULT_NAME }
        return DefaultProfiles.freeFire(newId(), now, referenceWidth, referenceHeight, uniqueName(base, existingNames))
            .copy(isDefault = false)
    }

    fun rename(profile: MappingProfile, newName: String, now: Long): Result<MappingProfile> {
        val problem = nameProblem(newName)
        if (problem != null) return Result.failure(IllegalArgumentException(problem.name))
        return Result.success(profile.copy(name = normalizeName(newName), updatedAt = now))
    }

    fun duplicate(profile: MappingProfile, now: Long, existingNames: Collection<String>, copySuffix: String = "cópia"): MappingProfile {
        val base = "${profile.name} ($copySuffix)".take(MAX_NAME_LENGTH)
        return profile.copy(
            id = newId(),
            name = uniqueName(base, existingNames),
            createdAt = now,
            updatedAt = now,
            isDefault = false,
            backgroundImagePath = null, // o arquivo de fundo pertence ao perfil original
        )
    }

    /** Restaura o layout e a sensibilidade padrão, mantendo id, nome e data de criação. */
    fun restoreDefaults(profile: MappingProfile, now: Long): MappingProfile {
        val defaults = DefaultProfiles.freeFire(profile.id, now, profile.referenceWidth, profile.referenceHeight)
        return profile.copy(
            controls = defaults.controls,
            sensitivity = defaults.sensitivity,
            cursorToggleKey = defaults.cursorToggleKey,
            referenceArea = defaults.referenceArea,
            updatedAt = now,
        )
    }

    /** "Nome", "Nome (2)", "Nome (3)"… sem colidir com os existentes (comparação sem caixa). */
    fun uniqueName(base: String, existingNames: Collection<String>): String {
        val taken = existingNames.map { it.lowercase() }.toSet()
        val clean = normalizeName(base).take(MAX_NAME_LENGTH).ifEmpty { "Perfil" }
        if (clean.lowercase() !in taken) return clean
        var n = 2
        while (true) {
            val suffix = " ($n)"
            val candidate = clean.take(MAX_NAME_LENGTH - suffix.length) + suffix
            if (candidate.lowercase() !in taken) return candidate
            n++
        }
    }

    /** Troca (ou remove, passando null) a tecla/botão que suspende a mira (Seção 10.1). */
    fun updateCursorToggleKey(profile: MappingProfile, source: InputSource?, now: Long): MappingProfile =
        profile.copy(cursorToggleKey = source, updatedAt = now)

    fun addControl(profile: MappingProfile, type: ControlType, label: String, now: Long): MappingProfile {
        val size = when (type) {
            ControlType.JOYSTICK -> ControlMapping.DEFAULT_JOYSTICK_SIZE
            ControlType.AIM -> ControlMapping.DEFAULT_AIM_SIZE
            else -> ControlMapping.DEFAULT_TAP_SIZE
        }
        val control = ControlMapping(id = newControlId(), label = label.take(ControlMapping.MAX_LABEL_LENGTH), type = type, position = NormalizedPoint.CENTER, size = size)
        return profile.copy(controls = profile.controls + control, updatedAt = now)
    }

    fun updateControl(profile: MappingProfile, control: ControlMapping, now: Long): MappingProfile =
        profile.copy(controls = profile.controls.map { if (it.id == control.id) control else it }, updatedAt = now)

    fun removeControl(profile: MappingProfile, controlId: String, now: Long): MappingProfile =
        profile.copy(controls = profile.controls.filterNot { it.id == controlId }, updatedAt = now)

    /** Desfaz uma remoção: reinsere [control] na posição [index] (ver "Desfazer" no editor). */
    fun restoreControl(profile: MappingProfile, control: ControlMapping, index: Int, now: Long): MappingProfile {
        if (profile.controls.any { it.id == control.id }) return profile // já está lá, nada a fazer
        val insertAt = index.coerceIn(0, profile.controls.size)
        val controls = profile.controls.toMutableList().apply { add(insertAt, control) }
        return profile.copy(controls = controls, updatedAt = now)
    }

    fun moveControl(profile: MappingProfile, controlId: String, to: NormalizedPoint, now: Long): MappingProfile =
        profile.copy(controls = profile.controls.map { if (it.id == controlId) it.copy(position = to) else it }, updatedAt = now)

    fun resizeControl(profile: MappingProfile, controlId: String, size: Float, now: Long): MappingProfile {
        val clamped = if (size.isNaN()) ControlMapping.DEFAULT_TAP_SIZE else size.coerceIn(ControlMapping.MIN_SIZE, ControlMapping.MAX_SIZE)
        return profile.copy(controls = profile.controls.map { if (it.id == controlId) it.copy(size = clamped) else it }, updatedAt = now)
    }

    /** Aproxima a posição da grade do editor (Seção 5.4). [divisions] = número de colunas/linhas. */
    fun snapToGrid(point: NormalizedPoint, divisions: Int): NormalizedPoint {
        if (divisions <= 0) return point
        val step = 1f / divisions
        return NormalizedPoint.clamped(Math.round(point.x / step) * step, Math.round(point.y / step) * step)
    }
}
