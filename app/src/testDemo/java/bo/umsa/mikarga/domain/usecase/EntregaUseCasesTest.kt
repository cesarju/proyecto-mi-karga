package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A3Fixtures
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
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.model.TipoNotificacion
import bo.umsa.mikarga.domain.service.RemoteRoutingServiceLocal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Transiciones automaticas disparadas por el registro de una entrega. */
@OptIn(ExperimentalCoroutinesApi::class)
class EntregaUseCasesTest {
    private val reloj = A2Fixtures.RelojFijo(3_000L)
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

    private suspend fun prepararCarga(): Pair<Carga, Pedido> {
        val pedido = pedidos.obtener("ped-demo-001")!!
        val crear =
            CrearCargaUseCase(
                cargas = cargas,
                pedidos = pedidos,
                productos = productos,
                vehiculos = vehiculos,
                usuarios = usuarios,
                notificarAsignacion =
                    NotificarAsignacionCargaUseCase(notificador = notificador, reloj = reloj),
            )
        val vehiculo = vehiculos.listar().first()
        val carga = crear(listOf(pedido.id), vehiculo.id, DemoDatos.DRIVER_ID)
        CambiarEstadoCargaUseCase(cargas, vehiculos)(carga.id, EstadoCarga.IN_TRANSIT)
        return carga to pedido
    }

    private suspend fun prepararRuta(
        carga: Carga,
        numeroParadas: Int = 3,
    ): Ruta {
        val base = A2Fixtures.ruta(cargaId = carga.id, conductorId = DemoDatos.DRIVER_ID)
        val paradas =
            base.paradas.take(numeroParadas).mapIndexed { indice, parada ->
                if (indice == 0) {
                    parada.copy(
                        establecimientoId = DemoDatos.STORE_ID,
                        nombre = "Tienda Sopocachi",
                        estado = EstadoParada.PENDIENTE,
                    )
                } else {
                    parada
                }
            }
        return rutas.guardar(base.copy(paradas = paradas))
    }

    private fun registrar(): RegistrarEntregaUseCase {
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
        return RegistrarEntregaUseCase(
            rutas = rutas,
            cargas = cargas,
            pedidos = pedidos,
            entregas = entregas,
            registrarIncidencia = registrarIncidencia,
            cambiarEstadoCarga = CambiarEstadoCargaUseCase(cargas, vehiculos),
            reloj = reloj,
        )
    }

    private fun solicitudParcial(pedido: Pedido): SolicitudRegistroEntrega =
        SolicitudRegistroEntrega(
            resultado = ResultadoEntrega.PARCIAL,
            nombreReceptor = "Ana Perez",
            cantidades =
                pedido.items.map { item ->
                    CantidadEntregada(
                        productoId = item.productoId,
                        nombreProducto = item.nombreProducto,
                        esperada = item.cantidad,
                        entregada = item.cantidad - 1,
                        pendiente = 1,
                    )
                },
            evidencias =
                listOf(
                    EvidenciaEntrega(TipoEvidencia.IMAGEN_EJEMPLO, "ejemplo://sopocachi"),
                ),
            firma = FirmaReceptor("Ana Perez", listOf(listOf(0f to 0f, 1f to 1f))),
        )

    @Test
    fun `una entrega parcial marca la parada y el pedido sin cerrar la carga`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga)

            val resultado =
                registrar()(
                    conductorId = DemoDatos.DRIVER_ID,
                    rutaId = ruta.id,
                    paradaId = ruta.paradas.first().id,
                    solicitud = solicitudParcial(pedido),
                )

            assertEquals(ResultadoEntrega.PARCIAL, resultado.entrega.resultado)
            assertEquals(3L, resultado.entrega.confirmadaEnEpochSegundos)
            assertEquals("Ana Perez", resultado.entrega.firma?.nombre)
            assertEquals(
                EstadoParada.ENTREGADA,
                rutas
                    .obtenerPorId(ruta.id)
                    ?.paradas
                    ?.first()
                    ?.estado,
            )
            assertEquals(
                EstadoPedido.ENTREGADO_PARCIAL,
                pedidos.obtener(pedido.id)?.estado,
            )
            assertEquals(EstadoCarga.IN_TRANSIT, cargas.obtener(carga.id)?.estado)
            assertFalse(resultado.cargaCompletada)
            assertEquals(1, entregas.listarPorCarga(carga.id).size)
        }

    @Test
    fun `la ultima parada completa la carga y libera el vehiculo`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga, numeroParadas = 1)
            val vehiculoId = carga.vehiculoId

            val resultado =
                registrar()(
                    conductorId = DemoDatos.DRIVER_ID,
                    rutaId = ruta.id,
                    paradaId = ruta.paradas.first().id,
                    solicitud =
                        SolicitudRegistroEntrega(
                            resultado = ResultadoEntrega.COMPLETA,
                            nombreReceptor = "Ana Perez",
                            evidencias =
                                listOf(
                                    EvidenciaEntrega(TipoEvidencia.FOTO_CAMARA, "camera://1"),
                                ),
                        ),
                )

            assertTrue(resultado.cargaCompletada)
            assertEquals(EstadoPedido.ENTREGADO, pedidos.obtener(pedido.id)?.estado)
            assertEquals(EstadoCarga.COMPLETED, cargas.obtener(carga.id)?.estado)
            assertEquals(
                EstadoVehiculo.DISPONIBLE,
                vehiculos.listar().first { it.id == vehiculoId }.estado,
            )
            assertEquals(0, resultado.entrega.cantidades.sumOf { it.pendiente })
        }

    @Test
    fun `una incidencia grave recalcula la ruta y notifica`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga)
            val solicitud =
                solicitudParcial(pedido).copy(
                    incidencia =
                        Incidencia(
                            id = "inc-entrada",
                            cargaId = carga.id,
                            paradaId = ruta.paradas.first().id,
                            tipo = TipoIncidencia.ESTABLECIMIENTO_CERRADO,
                            severidad = SeveridadIncidencia.CRITICA,
                            descripcion = "Local cerrado al llegar",
                            reportadaPor = "",
                            creadaEnEpochSegundos = 0L,
                        ),
                )

            val resultado =
                registrar()(
                    conductorId = DemoDatos.DRIVER_ID,
                    rutaId = ruta.id,
                    paradaId = ruta.paradas.first().id,
                    solicitud = solicitud,
                )

            assertNotNull(resultado.recalculo)
            assertEquals(MotivoCambio.INCIDENCIA_GRAVE, resultado.recalculo?.motivo)
            assertEquals(ruta.version + 1, resultado.ruta.version)
            val guardada = incidencias.listarPorCarga(carga.id).single()
            assertEquals(ruta.id, guardada.rutaId)
            assertNotNull(guardada.latitud)
            assertNotNull(guardada.longitud)
            assertNotNull(resultado.entrega.incidenciaId)
            assertTrue(
                notificador.enviados.any { it.tipo == TipoNotificacion.INCIDENCIA },
            )
            assertTrue(
                notificador.enviados.any { it.tipo == TipoNotificacion.RECALCULO_CRITICO },
            )
        }

    @Test
    fun `la misma parada no se entrega dos veces`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga)
            val caso = registrar()
            val solicitud = solicitudParcial(pedido)
            caso(DemoDatos.DRIVER_ID, ruta.id, ruta.paradas.first().id, solicitud)

            val error =
                runCatching {
                    caso(DemoDatos.DRIVER_ID, ruta.id, ruta.paradas.first().id, solicitud)
                }.exceptionOrNull()
            check(error is ErrorDominio) { "Se esperaba ErrorDominio" }
            assertEquals(CodigoError.VALIDACION, error.codigo)
            assertTrue(error.message.orEmpty().contains("ya fue entregada"))
        }

    @Test
    fun `un conductor no puede entregar la ruta de otro`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga)
            val error =
                runCatching {
                    registrar()("otro-conductor", ruta.id, ruta.paradas.first().id, solicitudParcial(pedido))
                }.exceptionOrNull()
            check(error is ErrorDominio) { "Se esperaba ErrorDominio" }
            assertEquals(CodigoError.SIN_PERMISO, error.codigo)
        }

    @Test
    fun `no se registra una entrega sin resultado`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga)
            val error =
                runCatching {
                    registrar()(
                        DemoDatos.DRIVER_ID,
                        ruta.id,
                        ruta.paradas.first().id,
                        solicitudParcial(pedido).copy(resultado = null),
                    )
                }.exceptionOrNull()
            check(error is ErrorDominio) { "Se esperaba ErrorDominio" }
            assertEquals(CodigoError.VALIDACION, error.codigo)
            assertEquals(0, entregas.listar().size)
        }
}
