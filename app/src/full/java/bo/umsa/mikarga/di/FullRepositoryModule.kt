package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.fake.FakeEntregaRepository
import bo.umsa.mikarga.data.fake.FakeIncidenciaRepository
import bo.umsa.mikarga.data.fake.FakeNotificacionRepository
import bo.umsa.mikarga.data.fake.FakeRutaRepository
import bo.umsa.mikarga.data.fake.MotorRutasLocal
import bo.umsa.mikarga.data.fake.NavegacionLocal
import bo.umsa.mikarga.data.fake.NotificacionLocalService
import bo.umsa.mikarga.data.remote.RemoteRoutingServiceImpl
import bo.umsa.mikarga.data.repository.AuthRepositoryImpl
import bo.umsa.mikarga.data.repository.CargaRepositoryImpl
import bo.umsa.mikarga.data.repository.EstablecimientoRepositoryImpl
import bo.umsa.mikarga.data.repository.PedidoRepositoryImpl
import bo.umsa.mikarga.data.repository.ProductoRepositoryImpl
import bo.umsa.mikarga.data.repository.UserRepositoryImpl
import bo.umsa.mikarga.data.repository.VehiculoRepositoryImpl
import bo.umsa.mikarga.data.sync.SimulacionRepositoryReal
import bo.umsa.mikarga.data.sync.SincronizadorPosicionesImpl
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
import bo.umsa.mikarga.domain.service.NavegacionService
import bo.umsa.mikarga.domain.service.NotificationService
import bo.umsa.mikarga.domain.service.RastreoGps
import bo.umsa.mikarga.domain.service.Reloj
import bo.umsa.mikarga.domain.service.RelojSistema
import bo.umsa.mikarga.domain.service.RemoteRoutingService
import bo.umsa.mikarga.domain.service.RoutingService
import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
import bo.umsa.mikarga.domain.service.TemporizadorCorrutinas
import bo.umsa.mikarga.domain.service.TemporizadorSimulacion
import bo.umsa.mikarga.location.RastreoGpsImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Enlaces del flavor full.
 *
 * Auth, usuarios, catalogos, pedidos y cargas usan repositorios remotos contra
 * Supabase. El resto del dominio mantiene las implementaciones simuladas del
 * prototipo (rutas, entregas, incidencias, notificaciones y simulacion).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class FullRepositoryModule {
    @Binds
    @Singleton
    abstract fun enlazarAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun enlazarUserRepository(impl: UserRepositoryImpl): UserRepository

    @Binds
    @Singleton
    abstract fun enlazarProductoRepository(impl: ProductoRepositoryImpl): ProductoRepository

    @Binds
    @Singleton
    abstract fun enlazarEstablecimientoRepository(impl: EstablecimientoRepositoryImpl): EstablecimientoRepository

    @Binds
    @Singleton
    abstract fun enlazarVehiculoRepository(impl: VehiculoRepositoryImpl): VehiculoRepository

    @Binds
    @Singleton
    abstract fun enlazarPedidoRepository(impl: PedidoRepositoryImpl): PedidoRepository

    @Binds
    @Singleton
    abstract fun enlazarCargaRepository(impl: CargaRepositoryImpl): CargaRepository

    @Binds
    @Singleton
    abstract fun enlazarRutaRepository(impl: FakeRutaRepository): RutaRepository

    @Binds
    @Singleton
    abstract fun enlazarSimulacionRepository(impl: SimulacionRepositoryReal): SimulacionRepository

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
    abstract fun enlazarRastreoGps(impl: RastreoGpsImpl): RastreoGps

    @Binds
    @Singleton
    abstract fun enlazarSincronizadorPosiciones(impl: SincronizadorPosicionesImpl): SincronizadorPosiciones

    @Binds
    @Singleton
    abstract fun enlazarRoutingService(impl: MotorRutasLocal): RoutingService

    @Binds
    @Singleton
    abstract fun enlazarRemoteRoutingService(impl: RemoteRoutingServiceImpl): RemoteRoutingService

    @Binds
    @Singleton
    abstract fun enlazarNavegacionService(impl: NavegacionLocal): NavegacionService

    @Binds
    @Singleton
    abstract fun enlazarReloj(impl: RelojSistema): Reloj

    @Binds
    @Singleton
    abstract fun enlazarTemporizador(impl: TemporizadorCorrutinas): TemporizadorSimulacion
}
