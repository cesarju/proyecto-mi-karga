package bo.umsa.mikarga.data.analytics

import android.content.Context
import android.os.Bundle
import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.domain.service.AnaliticaEventos
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Analitica del flavor full. Reutiliza el arranque manual de Firebase de
 * InicializadorServiciosImpl: no depende de google-services.json versionado.
 * Sin configuracion (demo local o CI) los eventos se descartan sin fallar.
 */
@Singleton
class FirebaseAnaliticaEventos
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : AnaliticaEventos {
        override fun registrarEvento(
            nombre: String,
            parametros: Map<String, String>,
        ) {
            if (!firebaseListo()) return
            runCatching {
                val bundle =
                    Bundle().apply {
                        parametros.forEach { (clave, valor) -> putString(clave, valor) }
                    }
                FirebaseAnalytics.getInstance(context).logEvent(nombre, bundle)
            }.onFailure { Timber.d(it, "No se pudo registrar el evento %s", nombre) }
        }

        override fun registrarError(
            error: Throwable,
            parametros: Map<String, String>,
        ) {
            if (!firebaseListo()) return
            runCatching {
                val crashlytics = FirebaseCrashlytics.getInstance()
                parametros.forEach { (clave, valor) -> crashlytics.setCustomKey(clave, valor) }
                crashlytics.recordException(error)
            }.onFailure { Timber.d(it, "No se pudo registrar el error en Crashlytics") }
        }

        private fun firebaseListo(): Boolean {
            if (BuildConfig.FIREBASE_PROJECT_ID.isBlank() || BuildConfig.FIREBASE_APP_ID.isBlank()) return false
            return try {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    val opciones =
                        FirebaseOptions
                            .Builder()
                            .setApiKey(BuildConfig.FIREBASE_API_KEY)
                            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                            .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                            .build()
                    FirebaseApp.initializeApp(context, opciones)
                }
                FirebaseApp.getApps(context).isNotEmpty()
            } catch (e: RuntimeException) {
                // Analytics nunca debe tumbar la app: Android puede no tener
                // RuntimeEnvironment (unit tests) o Firebase puede estar
                // mal inicializado en el dispositivo.
                Timber.d(e, "Firebase no esta disponible en este dispositivo")
                false
            }
        }
    }
