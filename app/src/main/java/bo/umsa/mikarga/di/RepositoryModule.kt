package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.repository.AuthRepositoryImpl
import bo.umsa.mikarga.data.repository.PosicionRepositoryImpl
import bo.umsa.mikarga.data.repository.UserRepositoryImpl
import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.repository.PosicionRepository
import bo.umsa.mikarga.domain.repository.UserRepository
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

    @Binds
    @Singleton
    abstract fun enlazarAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun enlazarUserRepository(impl: UserRepositoryImpl): UserRepository
}
