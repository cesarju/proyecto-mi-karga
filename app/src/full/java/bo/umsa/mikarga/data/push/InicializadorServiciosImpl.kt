package bo.umsa.mikarga.data.push

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.domain.service.InicializadorServicios
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import bo.umsa.mikarga.domain.usecase.ObservarSesionUseCase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Arranque del flavor full: inicializa Firebase sin google-services.json, crea
 * el canal, mantiene el token al dia y programa la cola al recuperar red.
 */
@Singleton
class InicializadorServiciosImpl
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val observarSesion: ObservarSesionUseCase,
        private val gestorTokens: GestorTokensPushImpl,
        private val notificaciones: NotificacionRemotaService,
        private val sincronizador: SincronizadorEntregas,
    ) : InicializadorServicios {
        private var iniciado = false

        override fun iniciar() {
            if (iniciado) return
            iniciado = true
            inicializarFirebase()
            notificaciones.crearCanal()
            sincronizarTokenConSesion()
            observarRed()
        }

        private fun inicializarFirebase() {
            if (BuildConfig.FIREBASE_PROJECT_ID.isBlank() || BuildConfig.FIREBASE_APP_ID.isBlank()) return
            if (FirebaseApp.getApps(context).isNotEmpty()) return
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

        private fun sincronizarTokenConSesion() {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                this@InicializadorServiciosImpl.observarSesion.invoke().collect { sesion ->
                    runCatching {
                        if (sesion != null) gestorTokens.registrar(sesion.uid) else gestorTokens.eliminar()
                    }
                }
            }
        }

        private fun observarRed() {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            manager.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        sincronizador.programar()
                    }
                },
            )
        }
    }
