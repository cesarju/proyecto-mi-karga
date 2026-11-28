package bo.umsa.mikarga.data.local.dto

import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** Serializacion de los campos complejos guardados en la cola Room. */
class B4LocalDtosTest {
    private val json = Json

    @Test
    fun `cantidades evidencias y firma sobreviven al JSON de Room`() {
        val cantidades =
            listOf(
                CantidadEntregada("prod-leche-001", "Leche entera", 12, 8, 4),
            )
        val evidencias =
            listOf(
                EvidenciaEntrega(TipoEvidencia.FOTO_CAMARA, "content://foto", "Foto de la entrega"),
            )
        val firma =
            FirmaReceptor(
                nombre = "Ana Mamani",
                trazos = listOf(listOf(1.5f to 2.5f, 3.5f to 4.5f)),
            )

        assertEquals(cantidades, cantidades.aJson(json).aCantidades(json))
        assertEquals(evidencias, evidencias.aEvidenciasJson(json).aEvidencias(json))
        assertEquals(firma, firma.aJson(json).aFirma(json))
    }

    @Test
    fun `la incidencia conserva client_id ruta y posicion`() {
        val incidencia =
            Incidencia(
                id = "inc-1",
                cargaId = "car-1",
                paradaId = "par-1",
                tipo = TipoIncidencia.TRAFICO,
                severidad = SeveridadIncidencia.ALTA,
                descripcion = "Retraso por trafico",
                reportadaPor = "uid_driver_001",
                creadaEnEpochSegundos = 1_700_000_000L,
                clientId = "70000000-0000-4000-8000-000000000098",
                rutaId = "rut-1",
                latitud = -16.5,
                longitud = -68.12,
            )

        assertEquals(incidencia, incidencia.aJson(json).aIncidencia(json))
    }
}
