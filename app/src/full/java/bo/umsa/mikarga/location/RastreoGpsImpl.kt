package bo.umsa.mikarga.location

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.domain.service.EstadoGps
import bo.umsa.mikarga.domain.service.RastreoGps
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Implementacion real del GPS usando permisos del sistema y servicio en primer plano. */
@Singleton
class RastreoGpsImpl
    @Inject
    constructor(
        @ApplicationContext private val contexto: Context,
    ) : RastreoGps {
        private val preferencias =
            contexto.getSharedPreferences(PREFERENCIAS_GPS, Context.MODE_PRIVATE)
        private var permisoConcedido = false

        override fun estado(): EstadoGps {
            val permiso = tienePermiso()
            permisoConcedido = permiso
            val manejador = contexto.getSystemService(LocationManager::class.java)
            val gpsActivo = manejador?.isLocationEnabled == true
            // Con el servicio en primer plano (foregroundServiceType=location)
            // no se requiere ACCESS_BACKGROUND_LOCATION a partir de Android 10.
            val segundoPlano = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || permiso
            return EstadoGps(permiso, gpsActivo, segundoPlano)
        }

        override fun permisosNecesarios(): List<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                listOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            } else {
                listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            }

        override fun onResultadoPermisos(concedidos: Boolean) {
            permisoConcedido = concedidos && tienePermiso()
        }

        override fun intervaloMs(): Long =
            preferencias
                .getLong(CLAVE_INTERVALO_SEGUNDOS, AppConstants.GPS_INTERVAL_SECONDS)
                .coerceAtLeast(5L) * 1_000L

        /** Permite cambiar el intervalo sin recompilar (30 s por defecto). */
        fun configurarIntervalo(segundos: Long) {
            preferencias.edit().putLong(CLAVE_INTERVALO_SEGUNDOS, segundos.coerceAtLeast(5L)).apply()
        }

        override fun iniciar(cargaId: String) {
            val intencion =
                Intent(contexto, RastreoGpsService::class.java).putExtra(RastreoGpsService.EXTRA_CARGA_ID, cargaId)
            ContextCompat.startForegroundService(contexto, intencion)
        }

        override fun detener() {
            contexto.stopService(Intent(contexto, RastreoGpsService::class.java))
        }

        private fun tienePermiso(): Boolean =
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        companion object {
            private const val PREFERENCIAS_GPS = "mikarga_gps"
            private const val CLAVE_INTERVALO_SEGUNDOS = "intervalo_segundos"
        }
    }
