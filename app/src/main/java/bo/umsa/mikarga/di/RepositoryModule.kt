package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.repository.PosicionRepositoryImpl
import bo.umsa.mikarga.domain.repository.PosicionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Modulo Hilt que enlaza las interfaces de dominio con sus implementaciones. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun enlazarPosicionRepository(impl: PosicionRepositoryImpl): PosicionRepository
}
