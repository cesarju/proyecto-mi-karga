package bo.umsa.mikarga.data.remote.dto

import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** Contrato HTTP de FASE B4: nombres de campos y traduccion de enums. */
class B4DtosTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    @Test
    fun `la entrega conserva el client_id y las cantidades acordadas`() {
        val dto =
            EntregaSyncRequestDto(
                clientId = "70000000-0000-4000-8000-000000000099",
                stopId = "par-demo-001",
                status = "completed",
                items =
                    listOf(
                        ItemEntregaDto(
                            productId = "prod-leche-001",
                            qtyDelivered = 8,
                            qtyPending = 0,
                        ),
                    ),
                receivedBy = "Ana Mamani",
            )

        val raiz = json.parseToJsonElement(json.encodeToString(dto)).jsonObject
        val items = requireNotNull(raiz["items"]).jsonArray

        assertEquals("70000000-0000-4000-8000-000000000099", raiz.campo("clientId"))
        assertEquals("par-demo-001", raiz.campo("stopId"))
        assertEquals("completed", raiz.campo("status"))
        assertEquals("prod-leche-001", items[0].jsonObject.campo("productId"))
        assertEquals("8", items[0].jsonObject.campo("qtyDelivered"))
        assertEquals("Ana Mamani", raiz.campo("receivedBy"))
    }

    @Test
    fun `los enum del dominio se traducen al contrato del backend`() {
        assertEquals("completed", ResultadoEntrega.COMPLETA.codigoB4())
        assertEquals("partial", ResultadoEntrega.PARCIAL.codigoB4())
        assertEquals("failed", ResultadoEntrega.FALLIDA.codigoB4())
        assertEquals("low", SeveridadIncidencia.BAJA.codigoB4())
        assertEquals("medium", SeveridadIncidencia.MEDIA.codigoB4())
        assertEquals("high", SeveridadIncidencia.ALTA.codigoB4())
        assertEquals("critical", SeveridadIncidencia.CRITICA.codigoB4())
        assertEquals("establecimiento_cerrado", TipoIncidencia.ESTABLECIMIENTO_CERRADO.codigoB4())
        assertEquals("producto_danado", TipoIncidencia.PRODUCTO_DANADO.codigoB4())
        assertEquals("producto_faltante", TipoIncidencia.PRODUCTO_FALTANTE.codigoB4())
        assertEquals("retraso", TipoIncidencia.TRAFICO.codigoB4())
        assertEquals("falla_mecanica", TipoIncidencia.FALLA_MECANICA.codigoB4())
        assertEquals(ResultadoEntrega.PARCIAL, "partial".aResultadoEntregaB4())
        assertEquals(ResultadoEntrega.FALLIDA, "failed".aResultadoEntregaB4())
        assertEquals(ResultadoEntrega.COMPLETA, "otro".aResultadoEntregaB4())
    }

    @Test
    fun `el token FCM distingue registro de borrado`() {
        val registro = json.parseToJsonElement(json.encodeToString(DeviceTokenRequestDto("token-1"))).jsonObject
        val borrado =
            json
                .parseToJsonElement(json.encodeToString(DeviceTokenRequestDto("token-1", action = "delete")))
                .jsonObject

        assertEquals("token-1", registro.campo("token"))
        assertEquals("token-1", borrado.campo("token"))
        assertEquals("delete", borrado.campo("action"))
    }

    @Test
    fun `supervision e historial llegan con los campos que usa la UI`() {
        val supervision =
            json.decodeFromString<SupervisionDto>(
                """{"drivers":[{"driverId":"uid_driver_001","driverName":"Juan",
                    "loadId":"car-1","routeId":"rut-1","version":4,
                    "nextStopId":"par-2","eta":"18 min"}]}""",
            )
        val historial =
            json.decodeFromString<HistorialEntregasDto>(
                """{"deliveries":[{"id":"ent-1","status":"partial",
                    "evidenceUrl":"https://firmada/evidencia","signatureUrl":"https://firmada/firma"}]}""",
            )

        val conductor = supervision.drivers.single()
        assertEquals("uid_driver_001", conductor.driverId)
        assertEquals("Juan", conductor.driverName)
        assertEquals(4, conductor.version)
        assertEquals("par-2", conductor.nextStopId)
        assertEquals("18 min", conductor.eta)

        val entrega = historial.deliveries.single()
        assertEquals(ResultadoEntrega.PARCIAL, entrega.status.aResultadoEntregaB4())
        assertEquals("https://firmada/evidencia", entrega.evidenceUrl)
        assertEquals("https://firmada/firma", entrega.signatureUrl)
    }

    private fun JsonObject.campo(nombre: String): String = requireNotNull(this[nombre]).jsonPrimitive.content
}
