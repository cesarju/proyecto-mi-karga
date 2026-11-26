package bo.umsa.mikarga

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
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
    }
}
