package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.dao.PosicionDao
import bo.umsa.mikarga.data.local.entity.PosicionEntity
import bo.umsa.mikarga.domain.model.Posicion
import bo.umsa.mikarga.domain.repository.PosicionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Implementacion del repositorio de posiciones basada en Room (offline-first). */
@Singleton
class PosicionRepositoryImpl
    @Inject
    constructor(
        private val posicionDao: PosicionDao,
    ) : PosicionRepository {
        override fun pendientes(): Flow<List<Posicion>> = posicionDao.pendientes().map { filas -> filas.map { fila -> fila.aDominio() } }

        override fun contarPendientes(): Flow<Int> = posicionDao.contarPendientes()

        override suspend fun obtenerPendientes(limite: Int): List<Posicion> =
            posicionDao.obtenerPendientes(limite).map { fila -> fila.aDominio() }

        override suspend fun guardar(posicion: Posicion) {
            posicionDao.insertar(posicion.aEntidad())
        }

        override suspend fun marcarSincronizadas(ids: List<Long>) {
            if (ids.isNotEmpty()) {
                posicionDao.marcarSincronizadas(ids)
            }
        }

        private fun PosicionEntity.aDominio(): Posicion =
            Posicion(
                id = id,
                cargaId = cargaId,
                latitud = latitud,
                longitud = longitud,
                timestamp = timestamp,
                clientId = clientId,
                sincronizada = sincronizada,
            )

        private fun Posicion.aEntidad(): PosicionEntity =
            PosicionEntity(
                id = id,
                cargaId = cargaId,
                latitud = latitud,
                longitud = longitud,
                timestamp = timestamp,
                clientId = clientId,
                sincronizada = sincronizada,
            )
    }
