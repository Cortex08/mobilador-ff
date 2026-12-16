package com.mobilador.ff.data.di

import com.mobilador.ff.data.repository.DeviceRepositoryImpl
import com.mobilador.ff.data.repository.ProfileRepositoryImpl
import com.mobilador.ff.data.repository.SessionRepositoryImpl
import com.mobilador.ff.domain.repository.DeviceRepository
import com.mobilador.ff.domain.repository.ProfileRepository
import com.mobilador.ff.domain.repository.SessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindDeviceRepository(impl: DeviceRepositoryImpl): DeviceRepository

    @Binds
    @Singleton
    abstract fun bindSessionRepository(impl: SessionRepositoryImpl): SessionRepository
}
