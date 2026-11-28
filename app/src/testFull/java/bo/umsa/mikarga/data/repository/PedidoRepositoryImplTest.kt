package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.Pedido
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Pruebas del repositorio de pedidos: lectura PostgREST y escrituras RPC. */
class PedidoRepositoryImplTest {
    private lateinit var servidor: MockWebServer
    private lateinit var repositorio: PedidoRepositoryImpl

    @Before
    fun configurar() {
        servidor = MockWebServer()
        servidor.start()
        repositorio = PedidoRepositoryImpl(crearApi(servidor), jsonPruebas)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun `lista pedidos con sus items y mapea los estados`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$PEDIDO_JSON]"))

            val resultado = repositorio.listar()

            val pedido = resultado.single()
            val item = pedido.items.single()
            assertEquals("ped-b2-001", pedido.id)
            assertEquals(EstadoPedido.APROBADO, pedido.estado)
            assertEquals("prod-leche-001", item.productoId)
            assertEquals("Leche entera", item.nombreProducto)
            assertEquals(12, item.cantidad)
            assertEquals(1.0, item.pesoUnitarioKg, 0.0)
            assertEquals("/rest/v1/orders", servidor.takeRequest().path?.substringBefore("?"))
        }

    @Test
    fun `crea el pedido por RPC con los items que espera la funcion`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody(PEDIDO_RPC_JSON))
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$PEDIDO_JSON]"))

            val resultado = repositorio.crear(pedido(EstadoPedido.SOLICITUD))

            assertEquals("ped-b2-001", resultado.id)
            assertEquals(1, resultado.items.size)
            val peticion = servidor.takeRequest()
            assertEquals("/rest/v1/rpc/b2_order_create", peticion.path)
            val cuerpo = peticion.body.readUtf8()
            assertEquals(true, cuerpo.contains("\"p_store_id\":\"10000000-0000-4000-8000-000000000001\""))
            assertEquals(true, cuerpo.contains("\"productId\":\"prod-leche-001\""))
            assertEquals(true, cuerpo.contains("\"qty\":12"))
            servidor.takeRequest()
        }

    @Test
    fun `aprueba un pedido sin reenviar los items`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody(PEDIDO_RPC_JSON))
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$PEDIDO_JSON]"))

            repositorio.actualizar(
                pedido(EstadoPedido.APROBADO).copy(aprobadoEnEpochSegundos = 1_793_000_000L),
            )

            val cuerpo = servidor.takeRequest().body.readUtf8()
            assertEquals(true, cuerpo.contains("\"p_status\":\"approved\""))
            assertEquals(false, cuerpo.contains("p_items"))
            assertEquals(true, cuerpo.contains("\"p_approved_at\""))
            servidor.takeRequest()
        }

    @Test
    fun `muestra el error de la rpc cuando la tienda intenta aprobar`() =
        runTest {
            servidor.enqueue(
                MockResponse()
                    .setResponseCode(403)
                    .setBody(
                        "{\"message\":\"PERMISO_DENEGADO: la tienda no puede aprobar sus propios pedidos.\"," +
                            "\"code\":\"42501\"}",
                    ),
            )

            var error: ErrorDominio? = null
            try {
                repositorio.actualizar(pedido(EstadoPedido.APROBADO))
            } catch (e: ErrorDominio) {
                error = e
            }

            assertEquals(CodigoError.SIN_PERMISO, error?.codigo)
            assertEquals("PERMISO_DENEGADO: la tienda no puede aprobar sus propios pedidos.", error?.message)
            assertEquals(1, servidor.requestCount)
        }

    @Test
    fun `la confirmacion de la tienda usa la rpc b4 con el receptor`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$PEDIDO_JSON]"))

            val recibido =
                repositorio.actualizar(
                    pedido(EstadoPedido.RECIBIDO).copy(recibidoPor = "uid_store_001"),
                )

            val peticion = servidor.takeRequest()
            assertEquals("/functions/v1/deliveries/store-confirm", peticion.path)
            val cuerpo = peticion.body.readUtf8()
            assertEquals(true, cuerpo.contains("\"orderId\":\"ped-b2-001\""))
            assertEquals(true, cuerpo.contains("\"receivedBy\":\"uid_store_001\""))
            assertEquals("ped-b2-001", recibido.id)
            servidor.takeRequest()
        }

    private fun pedido(estado: EstadoPedido) =
        Pedido(
            id = "ped-b2-001",
            storeId = "10000000-0000-4000-8000-000000000001",
            items =
                listOf(
                    ItemPedido(
                        productoId = "prod-leche-001",
                        nombreProducto = "Leche entera",
                        cantidad = 12,
                        pesoUnitarioKg = 1.0,
                    ),
                ),
            estado = estado,
            creadoEnEpochSegundos = 1_792_999_800L,
        )

    private companion object {
        const val PEDIDO_JSON =
            """{"id":"50000000-0000-4000-8000-000000000001","external_id":"ped-b2-001",
               "store_id":"10000000-0000-4000-8000-000000000001","status":"approved",
               "created_at":"2026-11-28T10:00:00Z","approved_at":"2026-11-28T10:05:00Z",
               "received_at":null,
               "order_items":[{"product_id":"20000000-0000-4000-8000-000000000001","qty":12,
               "products":{"external_id":"prod-leche-001","name":"Leche entera","weight_kg":1.0}}]}"""

        const val PEDIDO_RPC_JSON =
            """{"id":"50000000-0000-4000-8000-000000000001","external_id":"ped-b2-001",
               "store_id":"10000000-0000-4000-8000-000000000001","status":"approved",
               "created_at":"2026-11-28T10:00:00Z","approved_at":"2026-11-28T10:05:00Z"}"""
    }
}
