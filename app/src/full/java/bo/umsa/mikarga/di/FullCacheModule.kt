package bo.umsa.mikarga.di

import android.content.Context
import androidx.room.Room
import bo.umsa.mikarga.data.local.B2CacheDatabase
import bo.umsa.mikarga.data.local.dao.B2CacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Persistencia de caché B2 exclusiva del flavor full. */
@Module
@InstallIn(SingletonComponent::class)
object FullCacheModule {
    private const val NOMBRE_BASE_DATOS = "mikarga_b2_cache.db"

    @Provides
    @Singleton
    fun proporcionarB2CacheDatabase(
        @ApplicationContext contexto: Context,
    ): B2CacheDatabase =
        Room
            .databaseBuilder(contexto, B2CacheDatabase::class.java, NOMBRE_BASE_DATOS)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun proporcionarB2CacheDao(baseDatos: B2CacheDatabase): B2CacheDao = baseDatos.b2CacheDao()
}
