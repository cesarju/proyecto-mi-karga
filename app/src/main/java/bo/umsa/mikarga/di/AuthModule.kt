package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.auth.EncryptedSessionStore
import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.auth.SessionTokenProvider
import bo.umsa.mikarga.data.auth.TokenProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Enlaces de autenticacion y almacenamiento seguro de sesion. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    @Singleton
    abstract fun enlazarSessionStore(impl: EncryptedSessionStore): SessionStore

    @Binds
    @Singleton
    abstract fun enlazarTokenProvider(impl: SessionTokenProvider): TokenProvider
}
