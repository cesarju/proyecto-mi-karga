package bo.umsa.mikarga.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.service.UbicacionDispositivo
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Tasks
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** GPS real del celular para el marcador local; el envio al backend sigue en RastreoGpsService. */
@Singleton
class UbicacionDispositivoImpl
    @Inject
    constructor(
        @ApplicationContext private val contexto: Context,
    ) : UbicacionDispositivo {
        override val esReal: Boolean = true

        override fun observar(): Flow<Coordenada> =
            callbackFlow {
                if (!tienePermiso()) {
                    close()
                    return@callbackFlow
                }
                val cliente = LocationServices.getFusedLocationProviderClient(contexto)
                val solicitud =
                    LocationRequest
                        .Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVALO_MAPA_MS)
                        .setMinUpdateIntervalMillis(INTERVALO_MINIMO_MS)
                        .build()
                val callback =
                    object : LocationCallback() {
                        override fun onLocationResult(resultado: LocationResult) {
                            resultado.lastLocation
                                ?.takeIf(::esValida)
                                ?.let { trySend(it.aCoordenada()) }
                        }
                    }
                cliente.requestLocationUpdates(solicitud, callback, Looper.getMainLooper())
                awaitClose { cliente.removeLocationUpdates(callback) }
            }

        override suspend fun ultimaConocida(): Coordenada? =
            withContext(Dispatchers.IO) {
                if (!tienePermiso()) return@withContext null
                val cliente: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(contexto)
                runCatching { Tasks.await(cliente.lastLocation) }
                    .getOrNull()
                    ?.takeIf(::esValida)
                    ?.aCoordenada()
            }

        private fun tienePermiso(): Boolean =
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        private fun esValida(ubicacion: Location): Boolean =
            ubicacion.accuracy <= PRECISION_MAXIMA_METROS &&
                ubicacion.latitude in -90.0..90.0 &&
                ubicacion.longitude in -180.0..180.0

        private fun Location.aCoordenada(): Coordenada = Coordenada(latitude, longitude)

        private companion object {
            const val INTERVALO_MAPA_MS = 2_000L
            const val INTERVALO_MINIMO_MS = 1_000L
            const val PRECISION_MAXIMA_METROS = 50f
        }
    }
