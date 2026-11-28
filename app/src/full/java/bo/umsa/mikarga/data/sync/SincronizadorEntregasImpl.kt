package bo.umsa.mikarga.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.local.dao.EntregaPendienteDao
import bo.umsa.mikarga.data.local.dao.EvidenciaPendienteDao
import bo.umsa.mikarga.data.local.dao.IncidenciaPendienteDao
import bo.umsa.mikarga.data.local.dto.aCantidades
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.dto.CoordenadaDto
import bo.umsa.mikarga.data.remote.dto.EntregaSyncRequestDto
import bo.umsa.mikarga.data.remote.dto.IncidenciaSyncRequestDto
import bo.umsa.mikarga.data.remote.dto.ItemEntregaDto
import bo.umsa.mikarga.data.remote.dto.codigoB4
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cola B4: primero se suben las evidencias comprimidas, luego se envian las
 * entregas y finalmente las incidencias. El clientId se conserva en cada paso,
 * por lo que un reintento nunca crea duplicados.
 */
@Singleton
class SincronizadorEntregasImpl
    @Inject
    constructor(
        @param:ApplicationContext private val contexto: Context,
        private val api: MiKargaApi,
        private val entregasDao: EntregaPendienteDao,
        private val evidenciasDao: EvidenciaPendienteDao,
        private val incidenciasDao: IncidenciaPendienteDao,
        private val sesion: SessionStore,
        private val json: Json,
    ) : SincronizadorEntregas {
        override fun programar() {
            val restriccion =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            val trabajo =
                OneTimeWorkRequestBuilder<EntregaSyncWorker>()
                    .setConstraints(restriccion)
                    .setBackoffCriteria(
                        androidx.work.BackoffPolicy.EXPONENTIAL,
                        RETARDO_BASE_SEGUNDOS,
                        TimeUnit.SECONDS,
                    ).build()
            WorkManager
                .getInstance(contexto)
                .enqueueUniqueWork(
                    SincronizadorEntregas.NOMBRE_TRABAJO,
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    trabajo,
                )
        }

        override suspend fun sincronizar(): Int {
            val uid = sesion.leer()?.uid ?: error("No hay sesion para sincronizar entregas.")
            var confirmados = subirEvidencias(uid)
            confirmados += sincronizarEntregas()
            confirmados += sincronizarIncidencias()
            return confirmados
        }

        private suspend fun subirEvidencias(uid: String): Int {
            var subidas = 0
            for (evidencia in evidenciasDao.obtenerPendientes(SincronizadorEntregas.TAMANO_LOTE)) {
                val archivo = File(evidencia.uriLocal)
                if (!archivo.exists()) {
                    evidenciasDao.marcarFallida(evidencia.id, evidencia.intentos + 1)
                    continue
                }
                val ruta = "$uid/${evidencia.entregaClientId}/${evidencia.clientId}.jpg"
                val respuesta =
                    api.subirEvidencia(
                        ruta = ruta,
                        bytes = archivo.readBytes().toRequestBody("image/jpeg".toMediaType()),
                    )
                if (!respuesta.isSuccessful) {
                    error("No se pudo subir la evidencia ${evidencia.clientId}: HTTP ${respuesta.code()}")
                }
                evidenciasDao.marcarSubida(evidencia.id, ruta)
                subidas += 1
            }
            return subidas
        }

        private suspend fun sincronizarEntregas(): Int {
            var confirmados = 0
            for (fila in entregasDao.obtenerPendientes(SincronizadorEntregas.TAMANO_LOTE)) {
                val subidas = evidenciasDao.porEntrega(fila.clientId).filter { it.rutaRemota != null }
                api.sincronizarEntrega(
                    EntregaSyncRequestDto(
                        clientId = fila.clientId,
                        stopId = fila.paradaId,
                        status = fila.resultado,
                        items =
                            fila.cantidadesJson.aCantidades(json).map { cantidad ->
                                ItemEntregaDto(
                                    productId = cantidad.productoId,
                                    qtyDelivered = cantidad.entregada,
                                    qtyPending = cantidad.pendiente,
                                )
                            },
                        receivedBy = fila.receptor.ifBlank { null },
                        evidencePath = subidas.firstOrNull { it.tipo != FIRMA }?.rutaRemota,
                        signaturePath = subidas.firstOrNull { it.tipo == FIRMA }?.rutaRemota,
                    ),
                )
                entregasDao.marcarSincronizadas(listOf(fila.id))
                confirmados += 1
            }
            return confirmados
        }

        private suspend fun sincronizarIncidencias(): Int {
            var confirmados = 0
            for (fila in incidenciasDao.obtenerPendientes(SincronizadorEntregas.TAMANO_LOTE)) {
                val posicion =
                    if (fila.latitud != null && fila.longitud != null) {
                        CoordenadaDto(fila.latitud, fila.longitud)
                    } else {
                        null
                    }
                val respuesta =
                    api.registrarIncidencia(
                        IncidenciaSyncRequestDto(
                            clientId = fila.clientId,
                            routeId = fila.rutaId,
                            type = TipoIncidencia.valueOf(fila.tipo).codigoB4(),
                            severity = SeveridadIncidencia.valueOf(fila.severidad).codigoB4(),
                            description = fila.descripcion,
                            position = posicion,
                        ),
                    )
                if (!respuesta.isSuccessful) {
                    error("No se pudo registrar la incidencia ${fila.clientId}: HTTP ${respuesta.code()}")
                }
                incidenciasDao.marcarSincronizadas(listOf(fila.id))
                confirmados += 1
            }
            return confirmados
        }

        private companion object {
            const val RETARDO_BASE_SEGUNDOS = 30L
            const val FIRMA = "FIRMA"
        }
    }
