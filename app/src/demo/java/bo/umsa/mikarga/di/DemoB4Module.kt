package bo.umsa.mikarga.di

import bo.umsa.mikarga.domain.service.CompresorEvidencias
import bo.umsa.mikarga.domain.service.CompresorEvidenciasVacio
import bo.umsa.mikarga.domain.service.GestorTokensPush
import bo.umsa.mikarga.domain.service.GestorTokensPushVacio
import bo.umsa.mikarga.domain.service.HistorialEntregasRemoto
import bo.umsa.mikarga.domain.service.HistorialEntregasRemotoVacio
import bo.umsa.mikarga.domain.service.InicializadorServicios
import bo.umsa.mikarga.domain.service.InicializadorServiciosVacio
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import bo.umsa.mikarga.domain.service.SincronizadorEntregasVacio
import bo.umsa.mikarga.domain.service.SupervisionRemota
import bo.umsa.mikarga.domain.service.SupervisionRemotaVacia
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** El flavor demo no tiene red: los servicios B4 son inertes. */
@Module
@InstallIn(SingletonComponent::class)
object DemoB4Module {
    @Provides
    @Singleton
    fun sincronizadorEntregas(): SincronizadorEntregas = SincronizadorEntregasVacio

    @Provides
    @Singleton
    fun gestorTokens(): GestorTokensPush = GestorTokensPushVacio

    @Provides
    @Singleton
    fun supervisionRemota(): SupervisionRemota = SupervisionRemotaVacia

    @Provides
    @Singleton
    fun historialRemoto(): HistorialEntregasRemoto = HistorialEntregasRemotoVacio

    @Provides
    @Singleton
    fun inicializador(): InicializadorServicios = InicializadorServiciosVacio

    @Provides
    @Singleton
    fun compresor(): CompresorEvidencias = CompresorEvidenciasVacio
}
