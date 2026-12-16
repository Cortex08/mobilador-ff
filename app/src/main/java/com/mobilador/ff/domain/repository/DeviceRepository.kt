package com.mobilador.ff.domain.repository

import com.mobilador.ff.domain.device.PeripheralInfo
import kotlinx.coroutines.flow.Flow

interface DeviceRepository {
    /** Histórico de dispositivos já vistos (Room), conectados ou não. */
    fun observeAll(): Flow<List<PeripheralInfo>>

    /** Dispositivos reconhecidos pelo Android agora mesmo (fonte ao vivo, Seção 8). */
    fun getConnectedDevices(): Flow<List<PeripheralInfo>>

    suspend fun getAll(): List<PeripheralInfo>
    suspend fun getByDescriptor(descriptor: String): PeripheralInfo?
    suspend fun save(device: PeripheralInfo)
    suspend fun saveAll(devices: List<PeripheralInfo>)
    suspend fun delete(descriptor: String)
}
