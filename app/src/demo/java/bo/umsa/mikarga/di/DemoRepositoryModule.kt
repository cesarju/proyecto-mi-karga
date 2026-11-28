package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.fake.FakeAuthRepository
import bo.umsa.mikarga.data.fake.FakeCargaRepository
import bo.umsa.mikarga.data.fake.FakeEstablecimientoRepository
import bo.umsa.mikarga.data.fake.FakePedidoRepository
import bo.umsa.mikarga.data.fake.FakeProductoRepository
import bo.umsa.mikarga.data.fake.FakeUserRepository
import bo.umsa.mikarga.data.fake.FakeVehiculoRepository
import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Enlaces del flavor demo: todas las implementaciones son Fake en memoria. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DemoRepositoryModule {
    @Binds
    @Singleton
    abstract fun enlazarAuthRepository(impl: FakeAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun enlazarUserRepository(impl: FakeUserRepository): UserRepository

    @Binds
    @Singleton
    abstract fun enlazarProductoRepository(impl: FakeProductoRepository): ProductoRepository

    @Binds
    @Singleton
    abstract fun enlazarEstablecimientoRepository(impl: FakeEstablecimientoRepository): EstablecimientoRepository

    @Binds
    @Singleton
    abstract fun enlazarVehiculoRepository(impl: FakeVehiculoRepository): VehiculoRepository

    @Binds
    @Singleton
    abstract fun enlazarPedidoRepository(impl: FakePedidoRepository): PedidoRepository

    @Binds
    @Singleton
    abstract fun enlazarCargaRepository(impl: FakeCargaRepository): CargaRepository
}
