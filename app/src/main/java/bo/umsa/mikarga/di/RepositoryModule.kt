package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.repository.PosicionRepositoryImpl
import bo.umsa.mikarga.domain.repository.PosicionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Enlaces compartidos. Auth y User se enlazan en el modulo de cada flavor;
 * los repositorios de la fase A1 son Fake en el flavor demo.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun enlazarPosicionRepository(impl: PosicionRepositoryImpl): PosicionRepository
}
