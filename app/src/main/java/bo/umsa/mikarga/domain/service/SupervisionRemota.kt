package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.ConductorActivo

/**
 * Supervision en tiempo casi real. El flavor full consulta el backend con
 * polling corto (15 s); la demo no expone este servicio.
 */
interface SupervisionRemota {
    suspend fun conductoresActivos(): List<ConductorActivo>

    companion object {
        const val INTERVALO_MS = 15_000L
    }
}

/** Implementacion inerte del flavor demo. */
object SupervisionRemotaVacia : SupervisionRemota {
    override suspend fun conductoresActivos(): List<ConductorActivo> = emptyList()
}
