package bo.umsa.mikarga

import android.app.Application
import bo.umsa.mikarga.domain.service.InicializadorServicios
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import timber.log.Timber

/**
 * Clase Application de MiKarga.
 * Inicializa Hilt y el registro de logs (Timber).
 */
@HiltAndroidApp
class MiKargaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        Timber.i("MiKarga iniciada en entorno %s", BuildConfig.ENVIRONMENT)
        EntryPointAccessors
            .fromApplication(this, ServiciosEntryPoint::class.java)
            .inicializador()
            .iniciar()
    }
}

/** Punto de entrada para arrancar los servicios del flavor sin tocar la UI. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ServiciosEntryPoint {
    fun inicializador(): InicializadorServicios
}
