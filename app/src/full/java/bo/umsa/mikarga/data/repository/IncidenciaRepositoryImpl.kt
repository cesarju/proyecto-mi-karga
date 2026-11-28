package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.dao.IncidenciaPendienteDao
import bo.umsa.mikarga.data.local.entity.IncidenciaPendienteEntity
import bo.umsa.mikarga.domain.model.EstadoSincronizacion
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.repository.IncidenciaRepository
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Incidencias offline-first: se guardan localmente y se encolan para el backend. */
@Singleton
class IncidenciaRepositoryImpl
    @Inject
    constructor(
        private val dao: IncidenciaPendienteDao,
        private val sincronizador: SincronizadorEntregas,
    ) : IncidenciaRepository {
        override suspend fun listar(): List<Incidencia> = dao.listarTodas().map { it.aDominio() }

        override suspend fun listarPorCarga(cargaId: String): List<Incidencia> =
            dao.listarTodas().filter { it.cargaId == cargaId }.map { it.aDominio() }

        override suspend fun obtener(id: String): Incidencia? = dao.listarTodas().firstOrNull { it.clientId == id }?.aDominio()

        override suspend fun guardar(incidencia: Incidencia): Incidencia {
            val clientId = incidencia.clientId.takeIf(::esUuid) ?: UUID.randomUUID().toString()
            dao.insertar(
                IncidenciaPendienteEntity(
                    clientId = clientId,
                    cargaId = incidencia.cargaId,
                    rutaId = incidencia.rutaId,
                    tipo = incidencia.tipo.name,
                    severidad = incidencia.severidad.name,
                    descripcion = incidencia.descripcion,
                    latitud = incidencia.latitud,
                    longitud = incidencia.longitud,
                    estado = "pendiente",
                    creadoEn = incidencia.creadaEnEpochSegundos * 1_000L,
                ),
            )
            sincronizador.programar()
            return incidencia.copy(
                id = clientId,
                clientId = clientId,
                estadoSincronizacion = EstadoSincronizacion.PENDIENTE,
            )
        }
    }
