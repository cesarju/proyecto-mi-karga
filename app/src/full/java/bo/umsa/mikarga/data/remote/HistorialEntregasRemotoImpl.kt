package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.data.remote.dto.aResultadoEntregaB4
import bo.umsa.mikarga.domain.service.EntregaRemota
import bo.umsa.mikarga.domain.service.HistorialEntregasRemoto
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Historial real con URLs firmadas por la Edge Function. */
@Singleton
class HistorialEntregasRemotoImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
    ) : HistorialEntregasRemoto {
        override suspend fun listar(cargaId: String?): List<EntregaRemota> =
            api.historialEntregas(cargaId).deliveries.map { dto ->
                EntregaRemota(
                    id = dto.id,
                    cargaId = dto.loadId,
                    resultado = dto.status.aResultadoEntregaB4(),
                    creadaEnEpochSegundos =
                        dto.createdAt?.let { texto -> runCatching { Instant.parse(texto).epochSecond }.getOrNull() },
                    establecimientoId = dto.storeId,
                    evidenciasUrl = listOfNotNull(dto.evidenceUrl, dto.signatureUrl),
                )
            }
    }
