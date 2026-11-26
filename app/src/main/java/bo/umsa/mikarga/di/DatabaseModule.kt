package bo.umsa.mikarga.di

import android.content.Context
import androidx.room.Room
import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.data.local.MiKargaDatabase
import bo.umsa.mikarga.data.local.dao.PosicionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Modulo Hilt de persistencia local (Room). */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun proporcionarBaseDatos(
        @ApplicationContext contexto: Context,
    ): MiKargaDatabase =
        Room
            .databaseBuilder(contexto, MiKargaDatabase::class.java, AppConstants.DATABASE_NAME)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun proporcionarPosicionDao(baseDatos: MiKargaDatabase): PosicionDao = baseDatos.posicionDao()
}
