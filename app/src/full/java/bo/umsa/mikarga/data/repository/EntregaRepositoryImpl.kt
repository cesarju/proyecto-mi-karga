package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.dao.EntregaPendienteDao
import bo.umsa.mikarga.data.local.dao.EvidenciaPendienteDao
import bo.umsa.mikarga.data.local.dto.aEvidenciasJson
import bo.umsa.mikarga.data.local.dto.aJson
import bo.umsa.mikarga.data.local.entity.EntregaPendienteEntity
import bo.umsa.mikarga.data.local.entity.EvidenciaPendienteEntity
import bo.umsa.mikarga.data.remote.dto.codigoB4
import bo.umsa.mikarga.domain.model.Entrega
import bo.umsa.mikarga.domain.model.EstadoSincronizacion
import bo.umsa.mikarga.domain.repository.EntregaRepository
import bo.umsa.mikarga.domain.service.CompresorEvidencias
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository offline-first de entregas: la confirmacion se escribe primero en
 * Room y solo despues se programa la subida. Nunca se toca la red en la UI.
 */
@Singleton
class EntregaRepositoryImpl
    @Inject
    constructor(
        private val dao: EntregaPendienteDao,
        private val evidenciasDao: EvidenciaPendienteDao,
        private val compresor: CompresorEvidencias,
        private val sincronizador: SincronizadorEntregas,
        private val json: Json,
    ) : EntregaRepository {
        override suspend fun listar(): List<Entrega> = dao.listarTodas().map { it.aDominio(json) }

        override suspend fun listarPorCarga(cargaId: String): List<Entrega> = dao.porCarga(cargaId).map { it.aDominio(json) }

        override suspend fun obtener(id: String): Entrega? = dao.obtener(id)?.aDominio(json)

        override suspend fun guardar(entrega: Entrega): Entrega {
            val clientId = entrega.clientId.takeIf(::esUuid) ?: UUID.randomUUID().toString()
            dao.insertar(
                EntregaPendienteEntity(
                    clientId = clientId,
                    cargaId = entrega.cargaId,
                    paradaId = entrega.paradaId,
                    establecimientoId = entrega.establecimientoId,
                    resultado = entrega.resultado.codigoB4(),
                    receptor = entrega.firma?.nombre.orEmpty(),
                    cantidadesJson = entrega.cantidades.aJson(json),
                    evidenciasJson = entrega.evidencias.aEvidenciasJson(json),
                    firmaJson = entrega.firma?.aJson(json),
                    incidenciaJson = entrega.incidenciaId,
                    estado = "pendiente",
                    creadoEn = entrega.confirmadaEnEpochSegundos * 1_000L,
                ),
            )
            for (evidencia in entrega.evidencias) {
                val comprimida = compresor.comprimir(evidencia.referencia)
                evidenciasDao.insertar(
                    EvidenciaPendienteEntity(
                        clientId = UUID.randomUUID().toString(),
                        entregaClientId = clientId,
                        tipo = evidencia.tipo.name,
                        uriLocal = comprimida?.rutaLocal ?: evidencia.referencia,
                    ),
                )
            }
            sincronizador.programar()
            return entrega.copy(
                id = clientId,
                clientId = clientId,
                estadoSincronizacion = EstadoSincronizacion.PENDIENTE,
            )
        }
    }
