package com.mobilador.ff.data.db

import com.mobilador.ff.domain.device.ConnectionTransport
import com.mobilador.ff.domain.device.PeripheralClassifier
import com.mobilador.ff.domain.device.PeripheralConnectionState
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.domain.engine.SessionEndReason
import com.mobilador.ff.domain.model.*

/**
 * Funções de conversão entidade ↔ domínio.
 * Mapeamento puro, sem dependências de framework.
 */
object EntityMappers {

    // ---- Device ----

    fun DeviceEntity.toDomain(): PeripheralInfo {
        val isKeyboard = sources and PeripheralClassifier.SOURCE_KEYBOARD != 0
        val isMouse = (sources and PeripheralClassifier.SOURCE_MOUSE != 0) ||
            (sources and PeripheralClassifier.SOURCE_MOUSE_RELATIVE != 0)
        return PeripheralInfo(
            descriptor = descriptor,
            inputDeviceId = null, // id físico não persistido — recalculado ao reconectar
            name = name,
            isKeyboard = isKeyboard,
            isMouse = isMouse,
            transport = ConnectionTransport.valueOf(transport),
            state = PeripheralConnectionState.valueOf(compatibility),
            vendorId = vendorId.takeIf { it != 0 },
            productId = productId.takeIf { it != 0 },
        )
    }

    fun PeripheralInfo.toEntity(now: Long, firstSeen: Long? = null): DeviceEntity = DeviceEntity(
        descriptor = descriptor,
        name = name,
        vendorId = vendorId ?: 0,
        productId = productId ?: 0,
        sources = (if (isKeyboard) PeripheralClassifier.SOURCE_KEYBOARD else 0) or
            (if (isMouse) PeripheralClassifier.SOURCE_MOUSE else 0),
        keyboardType = if (isKeyboard) PeripheralClassifier.KEYBOARD_TYPE_ALPHABETIC else 0,
        transport = transport.name,
        compatibility = state.name,
        lastSeenMs = now,
        firstSeenMs = firstSeen ?: now,
    )

    // ---- Profile + Mappings + Sensitivity ----

    fun ProfileEntity.toDomain(
        mappings: List<MappingEntity>,
        sensitivity: SensitivityEntity?,
    ): MappingProfile = MappingProfile(
        id = id,
        name = name,
        referenceWidth = referenceWidth,
        referenceHeight = referenceHeight,
        referenceArea = ReferenceArea.valueOf(referenceArea),
        cursorToggleKey = cursorToggleKeyCode?.let { InputSource.Key(it) },
        controls = mappings.sortedBy { it.sortOrder }.map { it.toDomain() },
        sensitivity = sensitivity?.toDomain() ?: SensitivitySettings(),
        createdAt = createdAt,
        updatedAt = updatedAt,
        isDefault = isDefault,
        backgroundImagePath = backgroundImagePath,
    )

    fun MappingProfile.toEntity(isActive: Boolean = false): ProfileEntity = ProfileEntity(
        id = id,
        name = name,
        referenceWidth = referenceWidth,
        referenceHeight = referenceHeight,
        referenceArea = referenceArea.name,
        cursorToggleKeyCode = (cursorToggleKey as? InputSource.Key)?.keyCode,
        createdAt = createdAt,
        updatedAt = updatedAt,
        isDefault = isDefault,
        isActive = isActive,
        backgroundImagePath = backgroundImagePath,
    )

    fun ControlMapping.toEntity(profileId: String, order: Int): MappingEntity = MappingEntity(
        id = id,
        profileId = profileId,
        label = label,
        type = type.name,
        positionX = position.x,
        positionY = position.y,
        size = size,
        primaryEncoded = primary?.let { InputSourceCodec.encode(it) },
        modifierEncoded = modifier?.let { InputSourceCodec.encode(it) },
        upEncoded = up?.let { InputSourceCodec.encode(it) },
        downEncoded = down?.let { InputSourceCodec.encode(it) },
        leftEncoded = left?.let { InputSourceCodec.encode(it) },
        rightEncoded = right?.let { InputSourceCodec.encode(it) },
        sortOrder = order,
    )

    fun MappingEntity.toDomain(): ControlMapping = ControlMapping(
        id = id,
        label = label,
        type = ControlType.valueOf(type),
        position = NormalizedPoint.clamped(positionX, positionY),
        size = size,
        primary = primaryEncoded?.let { InputSourceCodec.decode(it) },
        modifier = modifierEncoded?.let { InputSourceCodec.decode(it) },
        up = upEncoded?.let { InputSourceCodec.decode(it) },
        down = downEncoded?.let { InputSourceCodec.decode(it) },
        left = leftEncoded?.let { InputSourceCodec.decode(it) },
        right = rightEncoded?.let { InputSourceCodec.decode(it) },
    )

    // ---- Sensitivity ----

    fun SensitivityEntity.toDomain(): SensitivitySettings = SensitivitySettings(
        horizontal = horizontal,
        vertical = vertical,
        movementMultiplier = movementMultiplier,
        cursorSpeed = cursorSpeed,
        invertX = invertX,
        invertY = invertY,
        accelerationEnabled = accelerationEnabled,
        acceleration = acceleration,
        preset = SensitivityPreset.valueOf(preset),
    )

    fun SensitivitySettings.toEntity(profileId: String): SensitivityEntity = SensitivityEntity(
        profileId = profileId,
        horizontal = horizontal,
        vertical = vertical,
        movementMultiplier = movementMultiplier,
        cursorSpeed = cursorSpeed,
        invertX = invertX,
        invertY = invertY,
        accelerationEnabled = accelerationEnabled,
        acceleration = acceleration,
        preset = preset.name,
    )

    // ---- Session ----

    fun SessionEndReason.toStorageString(): String = name
}
