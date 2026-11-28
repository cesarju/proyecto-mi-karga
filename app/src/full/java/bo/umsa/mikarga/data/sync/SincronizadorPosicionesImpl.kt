package bo.umsa.mikarga.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.dto.PosicionLoteDto
import bo.umsa.mikarga.data.remote.dto.PosicionSincronizarDto
import bo.umsa.mikarga.domain.repository.PosicionRepository
import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Cola offline real: siempre lee de Room y envia en orden de recorded_at. */
@Singleton
class SincronizadorPosicionesImpl
    @Inject
    constructor(
        @param:ApplicationContext private val contexto: Context,
        private val api: MiKargaApi,
        private val posiciones: PosicionRepository,
    ) : SincronizadorPosiciones {
        override fun programar() {
            val restriccion =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            val trabajo =
                OneTimeWorkRequestBuilder<PosicionSyncWorker>()
                    .setConstraints(restriccion)
                    .setBackoffCriteria(
                        androidx.work.BackoffPolicy.EXPONENTIAL,
                        RETARDO_BASE_SEGUNDOS,
                        TimeUnit.SECONDS,
                    ).build()
            WorkManager
                .getInstance(contexto)
                .enqueueUniqueWork(
                    SincronizadorPosiciones.NOMBRE_TRABAJO,
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    trabajo,
                )
        }

        override suspend fun sincronizar(): Int {
            val lote = posiciones.obtenerPendientes(SincronizadorPosiciones.TAMANO_LOTE)
            if (lote.isEmpty()) return 0
            val respuesta =
                api.sincronizarPosiciones(
                    PosicionLoteDto(
                        positions =
                            lote.map { posicion ->
                                PosicionSincronizarDto(
                                    clientId = posicion.clientId,
                                    routeId = posicion.cargaId,
                                    lat = posicion.latitud,
                                    lng = posicion.longitud,
                                    speed = null,
                                    recordedAt = Instant.ofEpochSecond(posicion.timestamp).toString(),
                                )
                            },
                    ),
                )
            if (!respuesta.isSuccessful) {
                error("No se pudo sincronizar: HTTP ${respuesta.code()}")
            }
            posiciones.marcarSincronizadas(lote.map { it.id })
            return lote.size
        }

        companion object {
            private const val RETARDO_BASE_SEGUNDOS = 30L
        }
    }
