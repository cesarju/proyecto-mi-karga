package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.fake.FakeAuthRepository
import bo.umsa.mikarga.data.fake.FakeCargaRepository
import bo.umsa.mikarga.data.fake.FakeEntregaRepository
import bo.umsa.mikarga.data.fake.FakeEstablecimientoRepository
import bo.umsa.mikarga.data.fake.FakeIncidenciaRepository
import bo.umsa.mikarga.data.fake.FakeNotificacionRepository
import bo.umsa.mikarga.data.fake.FakePedidoRepository
import bo.umsa.mikarga.data.fake.FakeProductoRepository
import bo.umsa.mikarga.data.fake.FakeRutaRepository
import bo.umsa.mikarga.data.fake.FakeSimulacionRepository
import bo.umsa.mikarga.data.fake.FakeUserRepository
import bo.umsa.mikarga.data.fake.FakeVehiculoRepository
import bo.umsa.mikarga.data.fake.MotorRutasLocal
import bo.umsa.mikarga.data.fake.NavegacionLocal
import bo.umsa.mikarga.data.fake.NotificacionLocalService
import bo.umsa.mikarga.data.fake.RastreoGpsDemo
import bo.umsa.mikarga.data.fake.SincronizadorPosicionesDemo
import bo.umsa.mikarga.data.fake.UbicacionDemo
import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.EntregaRepository
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import bo.umsa.mikarga.domain.repository.IncidenciaRepository
import bo.umsa.mikarga.domain.repository.NotificacionRepository
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.repository.SimulacionRepository
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import bo.umsa.mikarga.domain.service.AnaliticaEventos
import bo.umsa.mikarga.domain.service.AnaliticaEventosVacio
import bo.umsa.mikarga.domain.service.NavegacionService
import bo.umsa.mikarga.domain.service.NotificationService
import bo.umsa.mikarga.domain.service.RastreoGps
import bo.umsa.mikarga.domain.service.Reloj
import bo.umsa.mikarga.domain.service.RelojSistema
import bo.umsa.mikarga.domain.service.RemoteRoutingService
import bo.umsa.mikarga.domain.service.RemoteRoutingServiceLocal
import bo.umsa.mikarga.domain.service.RoutingService
import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
import bo.umsa.mikarga.domain.service.TemporizadorCorrutinas
import bo.umsa.mikarga.domain.service.TemporizadorSimulacion
import bo.umsa.mikarga.domain.service.UbicacionDispositivo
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

    @Binds
    @Singleton
    abstract fun enlazarRutaRepository(impl: FakeRutaRepository): RutaRepository

    @Binds
    @Singleton
    abstract fun enlazarSimulacionRepository(impl: FakeSimulacionRepository): SimulacionRepository

    @Binds
    @Singleton
    abstract fun enlazarEntregaRepository(impl: FakeEntregaRepository): EntregaRepository

    @Binds
    @Singleton
    abstract fun enlazarIncidenciaRepository(impl: FakeIncidenciaRepository): IncidenciaRepository

    @Binds
    @Singleton
    abstract fun enlazarNotificacionRepository(impl: FakeNotificacionRepository): NotificacionRepository

    @Binds
    @Singleton
    abstract fun enlazarNotificacionService(impl: NotificacionLocalService): NotificationService

    @Binds
    @Singleton
    abstract fun enlazarRastreoGps(impl: RastreoGpsDemo): RastreoGps

    @Binds
    @Singleton
    abstract fun enlazarUbicacionDispositivo(impl: UbicacionDemo): UbicacionDispositivo

    @Binds
    @Singleton
    abstract fun enlazarSincronizadorPosiciones(impl: SincronizadorPosicionesDemo): SincronizadorPosiciones

    @Binds
    @Singleton
    abstract fun enlazarRoutingService(impl: MotorRutasLocal): RoutingService

    @Binds
    @Singleton
    abstract fun enlazarRemoteRoutingService(impl: RemoteRoutingServiceLocal): RemoteRoutingService

    @Binds
    @Singleton
    abstract fun enlazarNavegacionService(impl: NavegacionLocal): NavegacionService

    @Binds
    @Singleton
    abstract fun enlazarReloj(impl: RelojSistema): Reloj

    @Binds
    @Singleton
    abstract fun enlazarTemporizador(impl: TemporizadorCorrutinas): TemporizadorSimulacion

    @Binds
    @Singleton
    abstract fun enlazarAnalitica(impl: AnaliticaEventosVacio): AnaliticaEventos
}
