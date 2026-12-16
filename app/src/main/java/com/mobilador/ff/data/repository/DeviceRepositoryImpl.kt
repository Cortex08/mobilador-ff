package com.mobilador.ff.data.repository

import com.mobilador.ff.data.dao.DeviceDao
import com.mobilador.ff.data.db.EntityMappers.toDomain
import com.mobilador.ff.data.db.EntityMappers.toEntity
import com.mobilador.ff.device.DeviceConnectionMonitor
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.domain.repository.DeviceRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import android.content.Context
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceRepositoryImpl @Inject constructor(
    private val dao: DeviceDao,
    @ApplicationContext context: Context,
) : DeviceRepository {

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val connectedDevices = MutableStateFlow<List<PeripheralInfo>>(emptyList())

    private val monitor = DeviceConnectionMonitor(context).apply {
        listener = object : DeviceConnectionMonitor.Listener {
            override fun onDevicesChanged(devices: List<PeripheralInfo>) {
                connectedDevices.value = devices
                // Mantém o histórico (Seção 13) atualizado para diagnóstico/compatibilidade.
                repositoryScope.launch {
                    val now = System.currentTimeMillis()
                    dao.upsertAll(devices.map { it.toEntity(now = now) })
                }
            }
        }
        start()
    }

    override fun observeAll(): Flow<List<PeripheralInfo>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun getConnectedDevices(): Flow<List<PeripheralInfo>> = connectedDevices.asStateFlow()

    override suspend fun getAll(): List<PeripheralInfo> =
        dao.getAll().map { it.toDomain() }

    override suspend fun getByDescriptor(descriptor: String): PeripheralInfo? =
        dao.getByDescriptor(descriptor)?.toDomain()

    override suspend fun save(device: PeripheralInfo) {
        dao.upsert(device.toEntity(now = System.currentTimeMillis()))
    }

    override suspend fun saveAll(devices: List<PeripheralInfo>) {
        val now = System.currentTimeMillis()
        dao.upsertAll(devices.map { it.toEntity(now = now) })
    }

    override suspend fun delete(descriptor: String) {
        dao.delete(descriptor)
    }
}
