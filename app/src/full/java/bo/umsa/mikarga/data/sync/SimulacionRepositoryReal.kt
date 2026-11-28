package bo.umsa.mikarga.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import bo.umsa.mikarga.domain.repository.PosicionRepository
import bo.umsa.mikarga.domain.repository.SimulacionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Conectividad real: red del dispositivo + contador de posiciones pendientes. */
@Singleton
class SimulacionRepositoryReal
    @Inject
    constructor(
        @param:ApplicationContext private val contexto: Context,
        private val posiciones: PosicionRepository,
    ) : SimulacionRepository {
        private val conectividad: Flow<Boolean> =
            callbackFlow {
                val manejador = contexto.getSystemService(ConnectivityManager::class.java)
                val callback =
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            trySend(true)
                        }

                        override fun onLost(network: Network) {
                            trySend(false)
                        }

                        override fun onCapabilitiesChanged(
                            network: Network,
                            capabilities: NetworkCapabilities,
                        ) {
                            trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
                        }
                    }
                val activa = manejador?.activeNetwork
                trySend(manejador != null && esConectado(manejador.getNetworkCapabilities(activa)))
                manejador?.registerDefaultNetworkCallback(callback)
                awaitClose { manejador?.unregisterNetworkCallback(callback) }
            }

        override val conectado: Flow<Boolean> = conectividad

        override val registrosPendientes: Flow<Int> = posiciones.contarPendientes()

        override suspend fun perderConexion() {
            // En produccion no se simula la red; el banner refleja ConnectivityManager.
        }

        override suspend fun recuperarConexion() {
            // La reconexion real dispara WorkManager via restriccion de red.
        }

        override suspend fun registrarOffline() {
            // Las posiciones reales ya se guardan en Room desde el servicio GPS.
        }

        private fun esConectado(capacidades: NetworkCapabilities?): Boolean =
            capacidades?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
