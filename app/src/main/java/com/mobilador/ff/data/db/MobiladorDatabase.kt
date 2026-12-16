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
    exportSchema = true,
)
abstract class MobiladorDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun profileDao(): ProfileDao
    abstract fun sessionDao(): SessionDao

    companion object {
        const val NAME = "mobilador_ff.db"
    }
}
