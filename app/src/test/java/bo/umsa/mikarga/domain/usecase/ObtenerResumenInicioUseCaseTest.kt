package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ResumenInicio
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.Usuario
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ObtenerResumenInicioUseCaseTest {
    private val miCarga = mockk<MiCargaUseCase>()
    private val obtenerRuta = mockk<ObtenerRutaUseCase>()
    private val listarPedidos = mockk<ListarPedidosUseCase>()
    private val listarMisPedidos = mockk<ListarMisPedidosUseCase>()
    private val listarCargas = mockk<ListarCargasUseCase>()
    private val listarRutasActivas = mockk<ListarRutasActivasUseCase>()
    private val caso =
        ObtenerResumenInicioUseCase(miCarga, obtenerRuta, listarPedidos, listarMisPedidos, listarCargas, listarRutasActivas)

    private fun usuario(
        rol: Rol,
        storeId: String? = null,
    ) = Usuario("u1", "Ana Perez", "ana", "ana@mikarga.bo", rol, storeId)

    private fun carga(estado: EstadoCarga) = Carga("c-$estado", listOf("p1"), "v1", "u1", estado, 0)

    private fun pedido(
        id: String,
        estado: EstadoPedido,
        creado: Long,
    ) = Pedido(id, "s1", emptyList(), estado, creado)

    private fun parada(
        orden: Int,
        estado: EstadoParada,
    ) = ParadaRuta("pa$orden", "e$orden", "Tienda $orden", "Dir", Coordenada(0.0, 0.0), orden, estado)

    private fun ruta(vararg paradas: ParadaRuta) = Ruta("r1", "c1", "u1", Coordenada(0.0, 0.0), paradas.toList(), 0.0, 0, emptyList(), 0)

    @Test
    fun `conductor sin carga devuelve resumen vacio`() =
        runTest {
            coEvery { miCarga("u1") } returns null

            val resumen = caso(usuario(Rol.DRIVER)) as ResumenInicio.Conductor

            assertNull(resumen.carga)
            assertEquals(0, resumen.paradasTotal)
            assertEquals(0f, resumen.progreso, 0f)
            coVerify(exactly = 0) { obtenerRuta(any()) }
        }

    @Test
    fun `conductor con ruta calcula avance y siguiente parada`() =
        runTest {
            val carga = carga(EstadoCarga.IN_TRANSIT)
            coEvery { miCarga("u1") } returns carga
            coEvery { obtenerRuta(carga.id) } returns
                ruta(
                    parada(1, EstadoParada.ENTREGADA),
                    parada(2, EstadoParada.PENDIENTE),
                    parada(3, EstadoParada.PENDIENTE),
                    parada(4, EstadoParada.PENDIENTE),
                )

            val resumen = caso(usuario(Rol.DRIVER)) as ResumenInicio.Conductor

            assertEquals(4, resumen.paradasTotal)
            assertEquals(1, resumen.paradasEntregadas)
            assertEquals("Tienda 2", resumen.siguienteParada)
            assertEquals(0.25f, resumen.progreso, 0f)
        }

    @Test
    fun `conductor con carga pero sin ruta calculada no muestra avance`() =
        runTest {
            val carga = carga(EstadoCarga.ASSIGNED)
            coEvery { miCarga("u1") } returns carga
            coEvery { obtenerRuta(carga.id) } returns null

            val resumen = caso(usuario(Rol.DRIVER)) as ResumenInicio.Conductor

            assertEquals(carga, resumen.carga)
            assertEquals(0, resumen.paradasTotal)
            assertNull(resumen.siguienteParada)
        }

    @Test
    fun `logistica y admin cuentan pedidos por aprobar, cargas activas y rutas en curso`() =
        runTest {
            coEvery { listarPedidos() } returns
                listOf(
                    pedido("a", EstadoPedido.SOLICITUD, 1),
                    pedido("b", EstadoPedido.SOLICITUD, 2),
                    pedido("c", EstadoPedido.APROBADO, 3),
                )
            coEvery { listarCargas() } returns
                listOf(carga(EstadoCarga.ASSIGNED), carga(EstadoCarga.COMPLETED), carga(EstadoCarga.IN_TRANSIT))
            coEvery { listarRutasActivas() } returns listOf(ruta(parada(1, EstadoParada.PENDIENTE)))

            Rol.entries.filter { it == Rol.ADMIN || it == Rol.LOGISTICS }.forEach { rol ->
                assertEquals(ResumenInicio.Operacion(2, 2, 1), caso(usuario(rol)))
            }
        }

    @Test
    fun `tienda resume ultimo pedido, en curso y por confirmar`() =
        runTest {
            coEvery { listarMisPedidos("s1") } returns
                listOf(
                    pedido("a", EstadoPedido.SOLICITUD, 10),
                    pedido("b", EstadoPedido.APROBADO, 20),
                    pedido("c", EstadoPedido.ENTREGADO, 30),
                    pedido("d", EstadoPedido.ENTREGADO_PARCIAL, 40),
                    pedido("e", EstadoPedido.RECIBIDO, 5),
                )

            val resumen = caso(usuario(Rol.STORE, storeId = "s1")) as ResumenInicio.Tienda

            assertEquals("d", resumen.ultimoPedido?.id)
            assertEquals(2, resumen.pedidosEnCurso)
            assertEquals(2, resumen.porConfirmar)
        }

    @Test
    fun `tienda sin storeId devuelve resumen vacio sin consultar pedidos`() =
        runTest {
            val resumen = caso(usuario(Rol.STORE, storeId = null)) as ResumenInicio.Tienda

            assertNull(resumen.ultimoPedido)
            assertEquals(0, resumen.pedidosEnCurso)
            assertEquals(0, resumen.porConfirmar)
            coVerify(exactly = 0) { listarMisPedidos(any()) }
        }
}
