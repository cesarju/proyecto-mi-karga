package bo.umsa.mikarga

import bo.umsa.mikarga.data.fake.DemoDatos
import bo.umsa.mikarga.data.fake.FakeCargaRepository
import bo.umsa.mikarga.data.fake.FakeEntregaRepository
import bo.umsa.mikarga.data.fake.FakeEstablecimientoRepository
import bo.umsa.mikarga.data.fake.FakeIncidenciaRepository
import bo.umsa.mikarga.data.fake.FakePedidoRepository
import bo.umsa.mikarga.data.fake.FakeProductoRepository
import bo.umsa.mikarga.data.fake.FakeRutaRepository
import bo.umsa.mikarga.data.fake.FakeUserRepository
import bo.umsa.mikarga.data.fake.FakeVehiculoRepository
import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.ItemPedidoNuevo
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.model.TipoNotificacion
import bo.umsa.mikarga.domain.service.RemoteRoutingServiceLocal
import bo.umsa.mikarga.domain.usecase.AprobarPedidoUseCase
import bo.umsa.mikarga.domain.usecase.CambiarEstadoCargaUseCase
import bo.umsa.mikarga.domain.usecase.ConfirmarRecepcionUseCase
import bo.umsa.mikarga.domain.usecase.CrearCargaUseCase
import bo.umsa.mikarga.domain.usecase.CrearPedidoUseCase
import bo.umsa.mikarga.domain.usecase.FiltrosHistorialEntregas
import bo.umsa.mikarga.domain.usecase.GenerarReporteUseCase
import bo.umsa.mikarga.domain.usecase.ListarHistorialEntregasUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosEntregadosUseCase
import bo.umsa.mikarga.domain.usecase.NotificarAsignacionCargaUseCase
import bo.umsa.mikarga.domain.usecase.RecalcularRutaUseCase
import bo.umsa.mikarga.domain.usecase.RegistrarEntregaUseCase
import bo.umsa.mikarga.domain.usecase.RegistrarIncidenciaUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Flujo completo de cierre del prototipo usando los repositorios Fake del flavor demo. */
@OptIn(ExperimentalCoroutinesApi::class)
class FlujoDemoA3IntegrationTest {
    private val reloj = A2Fixtures.RelojFijo(5_000L)
    private val notificador = A3Fixtures.NotificadorFalso()
    private val productos = FakeProductoRepository()
    private val establecimientos = FakeEstablecimientoRepository()
    private val usuarios = FakeUserRepository(establecimientos)
    private val pedidos = FakePedidoRepository()
    private val cargas = FakeCargaRepository()
    private val vehiculos = FakeVehiculoRepository()
    private val entregas = FakeEntregaRepository()
    private val incidencias = FakeIncidenciaRepository()
    private val rutas = FakeRutaRepository(A2Fixtures.motor)

    @Test
    fun `pedido carga entrega recepcion historial y reporte con incidencia grave`() =
        runTest {
            val pedido =
                CrearPedidoUseCase(pedidos, productos)(
                    DemoDatos.STORE_ID,
                    listOf(
                        ItemPedidoNuevo(DemoDatos.productos[0].id, 12),
                        ItemPedidoNuevo(DemoDatos.productos[2].id, 8),
                    ),
                )
            val aprobado = AprobarPedidoUseCase(pedidos)(pedido.id)
            assertEquals(EstadoPedido.APROBADO, aprobado.estado)

            val carga =
                CrearCargaUseCase(
                    cargas = cargas,
                    pedidos = pedidos,
                    productos = productos,
                    vehiculos = vehiculos,
                    usuarios = usuarios,
                    notificarAsignacion =
                        NotificarAsignacionCargaUseCase(
                            notificador = notificador,
                            reloj = reloj,
                        ),
                )(listOf(aprobado.id), DemoDatos.vehiculos.first().id, DemoDatos.DRIVER_ID)
            assertEquals(EstadoCarga.ASSIGNED, carga.estado)
            assertTrue(
                notificador.enviados.any {
                    it.tipo == TipoNotificacion.ASIGNACION_CARGA && it.entidadId == carga.id
                },
            )

            CambiarEstadoCargaUseCase(cargas, vehiculos)(carga.id, EstadoCarga.IN_TRANSIT)
            val base = A2Fixtures.ruta(cargaId = carga.id, conductorId = DemoDatos.DRIVER_ID)
            val ruta =
                rutas.guardar(
                    base.copy(
                        paradas =
                            listOf(
                                base.paradas.first().copy(
                                    establecimientoId = DemoDatos.STORE_ID,
                                    nombre = "Tienda Sopocachi",
                                    estado = EstadoParada.PENDIENTE,
                                ),
                            ),
                    ),
                )

            val recalcular =
                RecalcularRutaUseCase(
                    routing = A2Fixtures.motor,
                    remoto = RemoteRoutingServiceLocal(A2Fixtures.motor),
                    reloj = reloj,
                    notificador = notificador,
                )
            val registrarIncidencia =
                RegistrarIncidenciaUseCase(
                    incidencias = incidencias,
                    rutas = rutas,
                    recalcular = recalcular,
                    notificador = notificador,
                    reloj = reloj,
                )
            val resultado =
                RegistrarEntregaUseCase(
                    rutas = rutas,
                    cargas = cargas,
                    pedidos = pedidos,
                    entregas = entregas,
                    registrarIncidencia = registrarIncidencia,
                    cambiarEstadoCarga = CambiarEstadoCargaUseCase(cargas, vehiculos),
                    reloj = reloj,
                )(
                    conductorId = DemoDatos.DRIVER_ID,
                    rutaId = ruta.id,
                    paradaId = ruta.paradas.first().id,
                    solicitud =
                        SolicitudRegistroEntrega(
                            resultado = ResultadoEntrega.PARCIAL,
                            nombreReceptor = "Responsable Sopocachi",
                            cantidades =
                                aprobado.items.map { item ->
                                    CantidadEntregada(
                                        productoId = item.productoId,
                                        nombreProducto = item.nombreProducto,
                                        esperada = item.cantidad,
                                        entregada = item.cantidad - 2,
                                        pendiente = 2,
                                    )
                                },
                            evidencias =
                                listOf(
                                    EvidenciaEntrega(TipoEvidencia.IMAGEN_EJEMPLO, "ejemplo://sopocachi"),
                                ),
                            firma = FirmaReceptor("Responsable Sopocachi"),
                            incidencia =
                                Incidencia(
                                    id = "inc-demo",
                                    cargaId = carga.id,
                                    paradaId = ruta.paradas.first().id,
                                    tipo = TipoIncidencia.PRODUCTO_FALTANTE,
                                    severidad = SeveridadIncidencia.ALTA,
                                    descripcion = "Faltaron dos unidades de leche",
                                    reportadaPor = "",
                                    creadaEnEpochSegundos = 0L,
                                ),
                        ),
                )

            assertEquals(ResultadoEntrega.PARCIAL, resultado.entrega.resultado)
            assertEquals(
                EstadoParada.ENTREGADA,
                resultado.ruta.paradas
                    .first()
                    .estado,
            )
            assertEquals(EstadoPedido.ENTREGADO_PARCIAL, pedidos.obtener(aprobado.id)?.estado)
            assertEquals(EstadoCarga.COMPLETED, cargas.obtener(carga.id)?.estado)
            assertEquals(
                EstadoVehiculo.DISPONIBLE,
                vehiculos.listar().first { it.id == carga.vehiculoId }.estado,
            )
            assertTrue(resultado.cargaCompletada)
            assertEquals(ruta.version + 1, resultado.ruta.version)
            assertTrue(
                notificador.enviados.any { it.tipo == TipoNotificacion.INCIDENCIA },
            )
            assertTrue(
                notificador.enviados.any { it.tipo == TipoNotificacion.RECALCULO_CRITICO },
            )

            val bandeja = ListarPedidosEntregadosUseCase(pedidos)(DemoDatos.STORE_ID)
            assertEquals(1, bandeja.size)
            val recibido =
                ConfirmarRecepcionUseCase(pedidos, reloj)(aprobado.id, DemoDatos.STORE_ID)
            assertEquals(EstadoPedido.RECIBIDO, recibido.estado)
            assertEquals(5L, recibido.recibidoEnEpochSegundos)

            val historial =
                ListarHistorialEntregasUseCase(
                    entregas = entregas,
                    cargas = cargas,
                    usuarios = usuarios,
                    establecimientos = establecimientos,
                )(
                    FiltrosHistorialEntregas(
                        estado = ResultadoEntrega.PARCIAL,
                        conductorId = DemoDatos.DRIVER_ID,
                        desdeEpochSegundos = 0L,
                        hastaEpochSegundos = 10_000L,
                    ),
                )
            assertEquals(1, historial.size)
            assertEquals(DemoDatos.DRIVER_NOMBRE, historial.first().conductorNombre)
            assertEquals("Tienda Sopocachi", historial.first().establecimientoNombre)
            assertTrue(
                ListarHistorialEntregasUseCase(
                    entregas = entregas,
                    cargas = cargas,
                    usuarios = usuarios,
                    establecimientos = establecimientos,
                )(FiltrosHistorialEntregas(conductorId = "otro")).isEmpty(),
            )

            val reporte =
                GenerarReporteUseCase(
                    entregas = entregas,
                    incidencias = incidencias,
                    cargas = cargas,
                    pedidos = pedidos,
                    usuarios = usuarios,
                    rutas = rutas,
                    reloj = reloj,
                )()
            assertEquals(1, reporte.conteos.parciales)
            assertEquals(1, reporte.recorridos.size)
            assertEquals(1, reporte.conductores.size)
            assertEquals(1, reporte.conductores.first().incidencias)
        }
}
