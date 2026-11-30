package bo.umsa.mikarga.di

import bo.umsa.mikarga.data.analytics.FirebaseAnaliticaEventos
import bo.umsa.mikarga.data.fake.FakeNotificacionRepository
import bo.umsa.mikarga.data.fake.MotorRutasLocal
import bo.umsa.mikarga.data.fake.NavegacionLocal
import bo.umsa.mikarga.data.media.CompresorEvidenciasImpl
import bo.umsa.mikarga.data.push.GestorTokensPushImpl
import bo.umsa.mikarga.data.push.InicializadorServiciosImpl
import bo.umsa.mikarga.data.push.NotificacionRemotaService
import bo.umsa.mikarga.data.remote.HistorialEntregasRemotoImpl
import bo.umsa.mikarga.data.remote.RemoteRoutingServiceImpl
import bo.umsa.mikarga.data.remote.SupervisionRemotaImpl
import bo.umsa.mikarga.data.repository.AuthRepositoryImpl
import bo.umsa.mikarga.data.repository.CargaRepositoryImpl
import bo.umsa.mikarga.data.repository.EntregaRepositoryImpl
import bo.umsa.mikarga.data.repository.EstablecimientoRepositoryImpl
import bo.umsa.mikarga.data.repository.IncidenciaRepositoryImpl
import bo.umsa.mikarga.data.repository.PedidoRepositoryImpl
import bo.umsa.mikarga.data.repository.ProductoRepositoryImpl
import bo.umsa.mikarga.data.repository.RutaRepositoryImpl
import bo.umsa.mikarga.data.repository.UserRepositoryImpl
import bo.umsa.mikarga.data.repository.VehiculoRepositoryImpl
import bo.umsa.mikarga.data.sync.SimulacionRepositoryReal
import bo.umsa.mikarga.data.sync.SincronizadorEntregasImpl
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
import bo.umsa.mikarga.domain.service.AnaliticaEventos
import bo.umsa.mikarga.domain.service.CompresorEvidencias
import bo.umsa.mikarga.domain.service.GestorTokensPush
import bo.umsa.mikarga.domain.service.HistorialEntregasRemoto
import bo.umsa.mikarga.domain.service.InicializadorServicios
import bo.umsa.mikarga.domain.service.NavegacionService
import bo.umsa.mikarga.domain.service.NotificationService
import bo.umsa.mikarga.domain.service.RastreoGps
import bo.umsa.mikarga.domain.service.Reloj
import bo.umsa.mikarga.domain.service.RelojSistema
import bo.umsa.mikarga.domain.service.RemoteRoutingService
import bo.umsa.mikarga.domain.service.RoutingService
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
import bo.umsa.mikarga.domain.service.SupervisionRemota
import bo.umsa.mikarga.domain.service.TemporizadorCorrutinas
import bo.umsa.mikarga.domain.service.TemporizadorSimulacion
import bo.umsa.mikarga.domain.service.UbicacionDispositivo
import bo.umsa.mikarga.location.RastreoGpsImpl
import bo.umsa.mikarga.location.UbicacionDispositivoImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Enlaces del flavor full.
 *
 * Auth, usuarios, catalogos, pedidos, cargas, rutas, entregas, incidencias y
 * notificaciones usan servicios reales contra Supabase/FCM. El motor de rutas
 * local queda como respaldo offline y la simulacion sigue siendo del prototipo.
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
    abstract fun enlazarRutaRepository(impl: RutaRepositoryImpl): RutaRepository

    @Binds
    @Singleton
    abstract fun enlazarSimulacionRepository(impl: SimulacionRepositoryReal): SimulacionRepository

    @Binds
    @Singleton
    abstract fun enlazarEntregaRepository(impl: EntregaRepositoryImpl): EntregaRepository

    @Binds
    @Singleton
    abstract fun enlazarIncidenciaRepository(impl: IncidenciaRepositoryImpl): IncidenciaRepository

    @Binds
    @Singleton
    abstract fun enlazarNotificacionRepository(impl: FakeNotificacionRepository): NotificacionRepository

    @Binds
    @Singleton
    abstract fun enlazarNotificacionService(impl: NotificacionRemotaService): NotificationService

    @Binds
    @Singleton
    abstract fun enlazarRastreoGps(impl: RastreoGpsImpl): RastreoGps

    @Binds
    @Singleton
    abstract fun enlazarUbicacionDispositivo(impl: UbicacionDispositivoImpl): UbicacionDispositivo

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

    @Binds
    @Singleton
    abstract fun enlazarSincronizadorEntregas(impl: SincronizadorEntregasImpl): SincronizadorEntregas

    @Binds
    @Singleton
    abstract fun enlazarCompresorEvidencias(impl: CompresorEvidenciasImpl): CompresorEvidencias

    @Binds
    @Singleton
    abstract fun enlazarGestorTokens(impl: GestorTokensPushImpl): GestorTokensPush

    @Binds
    @Singleton
    abstract fun enlazarSupervisionRemota(impl: SupervisionRemotaImpl): SupervisionRemota

    @Binds
    @Singleton
    abstract fun enlazarHistorialRemoto(impl: HistorialEntregasRemotoImpl): HistorialEntregasRemoto

    @Binds
    @Singleton
    abstract fun enlazarInicializador(impl: InicializadorServiciosImpl): InicializadorServicios

    @Binds
    @Singleton
    abstract fun enlazarAnalitica(impl: FirebaseAnaliticaEventos): AnaliticaEventos
}
