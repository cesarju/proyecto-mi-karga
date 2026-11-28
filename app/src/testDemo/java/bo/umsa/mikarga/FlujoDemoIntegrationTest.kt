package bo.umsa.mikarga

import bo.umsa.mikarga.data.fake.DemoDatos
import bo.umsa.mikarga.data.fake.FakeCargaRepository
import bo.umsa.mikarga.data.fake.FakeEstablecimientoRepository
import bo.umsa.mikarga.data.fake.FakePedidoRepository
import bo.umsa.mikarga.data.fake.FakeProductoRepository
import bo.umsa.mikarga.data.fake.FakeUserRepository
import bo.umsa.mikarga.data.fake.FakeVehiculoRepository
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.ItemPedidoNuevo
import bo.umsa.mikarga.domain.service.RelojSistema
import bo.umsa.mikarga.domain.usecase.AjustarCantidadPedidoUseCase
import bo.umsa.mikarga.domain.usecase.AprobarPedidoUseCase
import bo.umsa.mikarga.domain.usecase.CambiarEstadoCargaUseCase
import bo.umsa.mikarga.domain.usecase.CrearCargaUseCase
import bo.umsa.mikarga.domain.usecase.CrearPedidoUseCase
import bo.umsa.mikarga.domain.usecase.ListarMisPedidosUseCase
import bo.umsa.mikarga.domain.usecase.MiCargaUseCase
import bo.umsa.mikarga.domain.usecase.NotificarAsignacionCargaUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Recorrido completo del flavor demo usando los repositorios Fake reales. */
@OptIn(ExperimentalCoroutinesApi::class)
class FlujoDemoIntegrationTest {
    private val establecimientos = FakeEstablecimientoRepository()
    private val productos = FakeProductoRepository()
    private val usuarios = FakeUserRepository(establecimientos)
    private val pedidos = FakePedidoRepository()
    private val cargas = FakeCargaRepository()
    private val vehiculos = FakeVehiculoRepository()

    @Test
    fun `tienda solicita, logistica aprueba, crea carga y el conductor la ve`() =
        runTest {
            val productoLeche = DemoDatos.productos.first()
            val productoYogur = DemoDatos.productos.first { it.categoria == CategoriaProducto.YOGUR }

            val crearPedido = CrearPedidoUseCase(pedidos, productos)
            val solicitud =
                crearPedido(
                    DemoDatos.STORE_ID,
                    listOf(
                        ItemPedidoNuevo(productoLeche.id, 12),
                        ItemPedidoNuevo(productoYogur.id, 5),
                    ),
                )
            assertEquals(EstadoPedido.SOLICITUD, solicitud.estado)
            assertEquals(2, solicitud.items.size)

            val historial = ListarMisPedidosUseCase(pedidos)(DemoDatos.STORE_ID)
            assertTrue(historial.any { it.id == solicitud.id })

            val productoInactivo = productos.listar().first { !it.activo }
            val errorInactivo =
                runCatching {
                    crearPedido(DemoDatos.STORE_ID, listOf(ItemPedidoNuevo(productoInactivo.id, 1)))
                }.exceptionOrNull()
            check(errorInactivo is ErrorDominio) { "Se esperaba ErrorDominio" }
            assertTrue(errorInactivo.message.orEmpty().contains("deshabilitado"))

            val ajustado = AjustarCantidadPedidoUseCase(pedidos)(solicitud.id, productoLeche.id, 20)
            assertEquals(20, ajustado.items.first { it.productoId == productoLeche.id }.cantidad)
            val aprobado = AprobarPedidoUseCase(pedidos)(solicitud.id)
            assertEquals(EstadoPedido.APROBADO, aprobado.estado)
            assertNotNull(aprobado.aprobadoEnEpochSegundos)

            val vehiculo = vehiculos.listar().first()
            val crearCarga =
                CrearCargaUseCase(
                    cargas = cargas,
                    pedidos = pedidos,
                    productos = productos,
                    vehiculos = vehiculos,
                    usuarios = usuarios,
                    notificarAsignacion =
                        NotificarAsignacionCargaUseCase(
                            notificador = A3Fixtures.NotificadorFalso(),
                            reloj = RelojSistema(),
                        ),
                )
            val carga = crearCarga(listOf(aprobado.id), vehiculo.id, DemoDatos.DRIVER_ID)
            assertEquals(EstadoCarga.ASSIGNED, carga.estado)
            assertEquals(
                listOf(EstadoCarga.PENDING, EstadoCarga.PREPARED, EstadoCarga.ASSIGNED),
                carga.historial.map { it.estado },
            )
            assertEquals(
                EstadoVehiculo.ASIGNADO,
                vehiculos.listar().first { it.id == vehiculo.id }.estado,
            )

            val errorDoble =
                runCatching {
                    crearCarga(
                        listOf(DemoDatos.pedidos.first { it.estado == EstadoPedido.APROBADO }.id),
                        vehiculo.id,
                        DemoDatos.DRIVER_ID,
                    )
                }.exceptionOrNull()
            check(errorDoble is ErrorDominio) { "Se esperaba ErrorDominio" }

            val delConductor = MiCargaUseCase(cargas)(DemoDatos.DRIVER_ID)
            assertNotNull(delConductor)
            assertEquals(carga.id, delConductor?.id)
            assertNull(MiCargaUseCase(cargas)("conductor-sin-carga"))

            val pedidoEnCarga = pedidos.obtener(aprobado.id)
            assertNotNull(pedidoEnCarga)
            val establecimiento =
                establecimientos.listar().first { it.id == pedidoEnCarga?.storeId }
            assertEquals("Tienda Sopocachi", establecimiento.nombre)

            val cambiarEstado = CambiarEstadoCargaUseCase(cargas, vehiculos)
            val enTransito = cambiarEstado(carga.id, EstadoCarga.IN_TRANSIT)
            assertEquals(EstadoCarga.IN_TRANSIT, enTransito.estado)
            val completada = cambiarEstado(carga.id, EstadoCarga.COMPLETED)
            assertEquals(EstadoCarga.COMPLETED, completada.estado)
            assertEquals(
                EstadoVehiculo.DISPONIBLE,
                vehiculos.listar().first { it.id == vehiculo.id }.estado,
            )
        }
}
