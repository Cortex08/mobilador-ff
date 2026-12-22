package com.mobilador.ff.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.mobilador.ff.data.dao.DeviceDao
import com.mobilador.ff.data.dao.ProfileDao
import com.mobilador.ff.data.dao.SessionDao

@Database(
    entities = [
        DeviceEntity::class,
        ProfileEntity::class,
        MappingEntity::class,
        SensitivityEntity::class,
        SessionEntity::class,
    ],
    version = 1,
    // true exigiria configurar room.schemaLocation (não configurado neste projeto)
    // para gerar o histórico de schema usado em migrações reais; sem isso o KSP só
    // emitia um warning a cada build. Como o banco por ora usa
    // fallbackToDestructiveMigration() (ver DatabaseModule), false evita o ruído.
    exportSchema = false,
)
abstract class MobiladorDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun profileDao(): ProfileDao
    abstract fun sessionDao(): SessionDao

    companion object {
        const val NAME = "mobilador_ff.db"
    }
}
