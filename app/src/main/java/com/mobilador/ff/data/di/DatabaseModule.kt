package com.mobilador.ff.data.di

import android.content.Context
import androidx.room.Room
import com.mobilador.ff.data.dao.DeviceDao
import com.mobilador.ff.data.dao.ProfileDao
import com.mobilador.ff.data.dao.SessionDao
import com.mobilador.ff.data.db.MobiladorDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MobiladorDatabase =
        Room.databaseBuilder(
            context,
            MobiladorDatabase::class.java,
            MobiladorDatabase.NAME,
        )
            // Sem isso, o dia que um campo do banco mudar (version bump) o app
            // crasha ao abrir pra quem já tinha perfil salvo, sem nenhuma saída
            // a não ser desinstalar. Enquanto não há migrações reais escritas,
            // isso faz o Room recriar o banco do zero numa mudança de schema em
            // vez de crashar. Em fase de testes (como agora) o custo é só perder
            // perfis salvos localmente; antes de uma versão "de verdade" para
            // usuários finais, isso deveria virar migrações reais (Migration).
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideDeviceDao(db: MobiladorDatabase): DeviceDao = db.deviceDao()

    @Provides
    fun provideProfileDao(db: MobiladorDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideSessionDao(db: MobiladorDatabase): SessionDao = db.sessionDao()
}
