package com.mobilador.ff.domain.profile

import com.mobilador.ff.domain.engine.SensitivityManager
import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSourceCodec
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.ReferenceArea
import com.mobilador.ff.domain.model.SensitivityPreset
import com.mobilador.ff.domain.model.SensitivitySettings

class ProfileImportException(message: String, val issues: List<ValidationIssue> = emptyList()) : Exception(message)

/**
 * Formato de arquivo de perfil (Seção 5.6 exportar/importar e Seção 20 perfis
 * compartilháveis). Versionado para permitir evolução. O caminho da imagem de fundo
 * do editor não é exportado: é um arquivo local do aparelho.
 */
object ProfileCodec {
    const val FORMAT = "mobilador-ff-profile"
    const val VERSION = 1
    const val FILE_EXTENSION = "mffprofile.json"

    fun encode(profile: MappingProfile): String = MiniJson.stringify(
        linkedMapOf(
            "format" to FORMAT,
            "version" to VERSION,
            "name" to profile.name,
            "referenceWidth" to profile.referenceWidth,
            "referenceHeight" to profile.referenceHeight,
            "landscape" to profile.landscape,
            "referenceArea" to profile.referenceArea.name,
            "cursorToggleKey" to InputSourceCodec.encode(profile.cursorToggleKey),
            "createdAt" to profile.createdAt,
            "updatedAt" to profile.updatedAt,
            "sensitivity" to with(profile.sensitivity) {
                linkedMapOf(
                    "horizontal" to horizontal,
                    "vertical" to vertical,
                    "movementMultiplier" to movementMultiplier,
                    "cursorSpeed" to cursorSpeed,
                    "invertX" to invertX,
                    "invertY" to invertY,
                    "accelerationEnabled" to accelerationEnabled,
                    "acceleration" to acceleration,
                    "preset" to preset.name,
                )
            },
            "controls" to profile.controls.map { c ->
                linkedMapOf(
                    "id" to c.id,
                    "label" to c.label,
                    "type" to c.type.name,
                    "x" to c.position.x,
                    "y" to c.position.y,
                    "size" to c.size,
                    "primary" to InputSourceCodec.encode(c.primary),
                    "modifier" to InputSourceCodec.encode(c.modifier),
                    "up" to InputSourceCodec.encode(c.up),
                    "down" to InputSourceCodec.encode(c.down),
                    "left" to InputSourceCodec.encode(c.left),
                    "right" to InputSourceCodec.encode(c.right),
                )
            },
        ),
    )

    /**
     * Lê um arquivo de perfil. Sempre gera um id novo (importar nunca sobrescreve um
     * perfil existente) e recusa o arquivo se houver erro de validação.
     */
    fun decode(text: String, newId: String, now: Long): Result<MappingProfile> = runCatching {
        val parsed: Any? = try {
            MiniJson.parse(text)
        } catch (e: IllegalArgumentException) {
            throw ProfileImportException("JSON inválido: ${e.message}")
        }
        val root = parsed as? Map<*, *> ?: throw ProfileImportException("o arquivo não contém um objeto JSON")

        if (root["format"] != FORMAT) throw ProfileImportException("este arquivo não é um perfil do MOBILADOR FF")
        val version = (root["version"] as? Double)?.toInt() ?: throw ProfileImportException("versão ausente")
        if (version > VERSION) throw ProfileImportException("perfil criado por uma versão mais nova do app (v$version)")

        val sensitivityMap = root["sensitivity"] as? Map<*, *> ?: emptyMap<String, Any?>()
        val defaults = SensitivitySettings()
        val sensitivity = SensitivityManager.sanitize(
            SensitivitySettings(
                horizontal = sensitivityMap.float("horizontal") ?: defaults.horizontal,
                vertical = sensitivityMap.float("vertical") ?: defaults.vertical,
                movementMultiplier = sensitivityMap.float("movementMultiplier") ?: defaults.movementMultiplier,
                cursorSpeed = sensitivityMap.float("cursorSpeed") ?: defaults.cursorSpeed,
                invertX = sensitivityMap["invertX"] as? Boolean ?: false,
                invertY = sensitivityMap["invertY"] as? Boolean ?: false,
                accelerationEnabled = sensitivityMap["accelerationEnabled"] as? Boolean ?: false,
                acceleration = sensitivityMap.float("acceleration") ?: defaults.acceleration,
                preset = enumOrNull<SensitivityPreset>(sensitivityMap["preset"]) ?: SensitivityPreset.CUSTOM,
            ),
        )

        val rawControls = root["controls"] as? List<*> ?: throw ProfileImportException("lista de controles ausente")
        if (rawControls.size > ProfileValidator.MAX_CONTROLS) throw ProfileImportException("controles demais (${rawControls.size})")
        val controls = rawControls.mapIndexed { index, raw ->
            val m = raw as? Map<*, *> ?: throw ProfileImportException("controle #$index inválido")
            val type = enumOrNull<ControlType>(m["type"]) ?: throw ProfileImportException("tipo inválido no controle #$index")
            val x = m.float("x") ?: throw ProfileImportException("posição x ausente no controle #$index")
            val y = m.float("y") ?: throw ProfileImportException("posição y ausente no controle #$index")
            if (x !in 0f..1f || y !in 0f..1f) throw ProfileImportException("posição fora da tela no controle #$index")
            ControlMapping(
                id = (m["id"] as? String)?.takeIf { it.isNotBlank() }?.take(64) ?: "c-$index",
                label = ((m["label"] as? String) ?: "").take(ControlMapping.MAX_LABEL_LENGTH),
                type = type,
                position = NormalizedPoint(x, y),
                size = m.float("size") ?: ControlMapping.DEFAULT_TAP_SIZE,
                primary = InputSourceCodec.decode(m["primary"] as? String),
                modifier = InputSourceCodec.decode(m["modifier"] as? String),
                up = InputSourceCodec.decode(m["up"] as? String),
                down = InputSourceCodec.decode(m["down"] as? String),
                left = InputSourceCodec.decode(m["left"] as? String),
                right = InputSourceCodec.decode(m["right"] as? String),
            )
        }

        val profile = MappingProfile(
            id = newId,
            name = ProfileOperations.normalizeName((root["name"] as? String).orEmpty()).take(ProfileOperations.MAX_NAME_LENGTH),
            controls = controls,
            sensitivity = sensitivity,
            referenceWidth = (root["referenceWidth"] as? Double)?.toInt() ?: 1920,
            referenceHeight = (root["referenceHeight"] as? Double)?.toInt() ?: 1080,
            landscape = root["landscape"] as? Boolean ?: true,
            referenceArea = enumOrNull<ReferenceArea>(root["referenceArea"]) ?: ReferenceArea.FULL_SCREEN,
            cursorToggleKey = InputSourceCodec.decode(root["cursorToggleKey"] as? String),
            createdAt = now,
            updatedAt = now,
            isDefault = false,
            backgroundImagePath = null,
        )

        val issues = ProfileValidator.validate(profile)
        if (ProfileValidator.hasErrors(issues)) {
            throw ProfileImportException("o perfil tem erros: " + issues.filter { it.severity == IssueSeverity.ERROR }.joinToString { it.code.name }, issues)
        }
        profile
    }

    private fun Map<*, *>.float(key: String): Float? = (this[key] as? Double)?.toFloat()?.takeIf { it.isFinite() }

    private inline fun <reified E : Enum<E>> enumOrNull(value: Any?): E? =
        (value as? String)?.let { v -> enumValues<E>().firstOrNull { it.name == v } }
}
