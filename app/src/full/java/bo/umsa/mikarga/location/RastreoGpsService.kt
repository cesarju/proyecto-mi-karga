package bo.umsa.mikarga.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import bo.umsa.mikarga.MainActivity
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.service.RastreoGps
import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
import bo.umsa.mikarga.domain.usecase.RegistrarPosicionUseCase
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/** Servicio en primer plano: solo envia posiciones mientras hay recorrido activo. */
@AndroidEntryPoint
class RastreoGpsService : Service() {
    @Inject lateinit var rastreoGps: RastreoGps

    @Inject lateinit var rutas: RutaRepository

    @Inject lateinit var registrarPosicion: RegistrarPosicionUseCase

    @Inject lateinit var sincronizador: SincronizadorPosiciones

    private lateinit var cliente: FusedLocationProviderClient
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bloqueo = Mutex()
    private var cargaId: String? = null
    private var estado: EstadoDeteccion = EstadoDeteccion()

    private val callback =
        object : LocationCallback() {
            override fun onLocationResult(resultado: LocationResult) {
                val carga = cargaId ?: return
                resultado.locations
                    .filter { esPrecisa(it) }
                    .forEach { ubicacion -> procesar(carga, ubicacion) }
            }
        }

    override fun onCreate() {
        super.onCreate()
        cliente = LocationServices.getFusedLocationProviderClient(this)
        crearCanal()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val carga = intent?.getStringExtra(EXTRA_CARGA_ID)
        if (carga.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (cargaId != carga) {
            estado = EstadoDeteccion()
        }
        cargaId = carga
        startForeground(ID_NOTIFICACION, notificacion())
        val intervalo = rastreoGps.intervaloMs()
        val solicitud =
            LocationRequest
                .Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalo)
                .setMinUpdateIntervalMillis(intervalo / 2)
                .build()
        cliente.requestLocationUpdates(solicitud, callback, Looper.getMainLooper())
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        cliente.removeLocationUpdates(callback)
        alcance.cancel()
        super.onDestroy()
    }

    private fun procesar(
        carga: String,
        ubicacion: Location,
    ) {
        alcance.launch {
            // Serializa las lecturas para que el desvio de dos posiciones
            // consecutivas se evalue en el orden real de captura.
            bloqueo.withLock {
                val ruta = rutas.obtener(carga) ?: return@withLock
                val resultado =
                    registrarPosicion(
                        ruta = ruta,
                        posicion = Coordenada(ubicacion.latitude, ubicacion.longitude),
                        estado = estado,
                    )
                estado = resultado.estado
                sincronizador.programar()
            }
        }
    }

    /** Descarta lecturas con precision insuficiente para el seguimiento. */
    private fun esPrecisa(ubicacion: Location): Boolean =
        ubicacion.accuracy <= PRECISION_MAXIMA_METROS &&
            ubicacion.latitude in -90.0..90.0 &&
            ubicacion.longitude in -180.0..180.0

    private fun crearCanal() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal =
            NotificationChannel(
                CANAL_GPS,
                "Seguimiento de recorrido",
                NotificationManager.IMPORTANCE_LOW,
            )
        canal.description = "Ubicacion del vehiculo durante el recorrido activo"
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    private fun notificacion(): Notification {
        val intencion =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        return NotificationCompat
            .Builder(this, CANAL_GPS)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Recorrido activo")
            .setContentText("Compartiendo la ubicacion del vehiculo con logistica.")
            .setOngoing(true)
            .setContentIntent(intencion)
            .build()
    }

    companion object {
        const val EXTRA_CARGA_ID = "carga_id"
        private const val CANAL_GPS = "mikarga_gps"
        private const val ID_NOTIFICACION = 4101
        private const val PRECISION_MAXIMA_METROS = 50f
    }
}
