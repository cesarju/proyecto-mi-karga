package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A3Fixtures
import bo.umsa.mikarga.AnaliticaFalsa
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
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.service.EventosAnalitica
import bo.umsa.mikarga.domain.service.RemoteRoutingServiceLocal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica las claves exactas de los seis eventos instrumentados en B5. */
@OptIn(ExperimentalCoroutinesApi::class)
class EventosAnaliticaTest {
    private val reloj = A2Fixtures.RelojFijo(3_000L)
    private val notificador = A3Fixtures.NotificadorFalso()
    private val analitica = AnaliticaFalsa()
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
                notificarAsignacion = NotificarAsignacionCargaUseCase(notificador = notificador, reloj = reloj),
            )
        val carga = crear(listOf(pedido.id), vehiculos.listar().first().id, DemoDatos.DRIVER_ID)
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

    private fun recalcular() =
        RecalcularRutaUseCase(
            routing = A2Fixtures.motor,
            remoto = RemoteRoutingServiceLocal(A2Fixtures.motor),
            reloj = reloj,
            notificador = notificador,
            analitica = analitica,
        )

    private fun registrarIncidencia() =
        RegistrarIncidenciaUseCase(
            incidencias = incidencias,
            rutas = rutas,
            recalcular = recalcular(),
            notificador = notificador,
            reloj = reloj,
            analitica = analitica,
        )

    private fun registrarEntrega() =
        RegistrarEntregaUseCase(
            rutas = rutas,
            cargas = cargas,
            pedidos = pedidos,
            entregas = entregas,
            registrarIncidencia = registrarIncidencia(),
            cambiarEstadoCarga = CambiarEstadoCargaUseCase(cargas, vehiculos),
            reloj = reloj,
            analitica = analitica,
        )

    private fun solicitudParcial(pedido: Pedido) =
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
            evidencias = listOf(EvidenciaEntrega(TipoEvidencia.IMAGEN_EJEMPLO, "ejemplo://entrega")),
        )

    @Test
    fun `iniciar recorrido emite ruta_iniciada con carga y conductor`() =
        runTest {
            val carga =
                cargas.crear(
                    A1Fixtures.carga(
                        vehiculoId = vehiculos.listar().first().id,
                        pedidoIds = listOf("ped-demo-001"),
                    ),
                )
            val calcular =
                CalcularRutaUseCase(
                    cargas = cargas,
                    pedidos = pedidos,
                    establecimientos = establecimientos,
                    routing = A2Fixtures.motor,
                    remoto = RemoteRoutingServiceLocal(A2Fixtures.motor),
                    rutas = rutas,
                )
            val caso =
                IniciarRecorridoUseCase(
                    cargas = cargas,
                    calcularRuta = calcular,
                    cambiarEstado = CambiarEstadoCargaUseCase(cargas, vehiculos),
                    analitica = analitica,
                )

            caso(carga.id, DemoDatos.DRIVER_ID)

            assertEquals(1, analitica.contar(EventosAnalitica.RUTA_INICIADA))
            val evento = analitica.ultimo(EventosAnalitica.RUTA_INICIADA)
            assertEquals(carga.id, evento.parametros["carga_id"])
            assertEquals(DemoDatos.DRIVER_ID, evento.parametros["conductor_id"])
        }

    @Test
    fun `recalcular emite recalculo_recibido con motivo y objetivo`() =
        runTest {
            val ruta = A2Fixtures.ruta()

            recalcular()(ruta, ruta.planta, MotivoCambio.TRAFICO)

            assertEquals(1, analitica.contar(EventosAnalitica.RECALCULO_RECIBIDO))
            val evento = analitica.ultimo(EventosAnalitica.RECALCULO_RECIBIDO)
            assertEquals(ruta.id, evento.parametros["ruta_id"])
            assertEquals(MotivoCambio.TRAFICO.name, evento.parametros["motivo"])
            assertEquals("true", evento.parametros["cumple_objetivo"])
        }

    @Test
    fun `registrar entrega emite parada_completada una sola vez`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga)

            registrarEntrega()(
                conductorId = DemoDatos.DRIVER_ID,
                rutaId = ruta.id,
                paradaId = ruta.paradas.first().id,
                solicitud = solicitudParcial(pedido),
            )

            assertEquals(1, analitica.contar(EventosAnalitica.PARADA_COMPLETADA))
            val evento = analitica.ultimo(EventosAnalitica.PARADA_COMPLETADA)
            assertEquals(carga.id, evento.parametros["carga_id"])
            assertEquals(ruta.id, evento.parametros["ruta_id"])
            assertEquals(ruta.paradas.first().id, evento.parametros["parada_id"])
            assertEquals(ResultadoEntrega.PARCIAL.name, evento.parametros["resultado"])
            assertEquals(0, analitica.contar(EventosAnalitica.RUTA_FINALIZADA))
        }

    @Test
    fun `la ultima parada emite ruta_finalizada`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga, numeroParadas = 1)

            registrarEntrega()(
                conductorId = DemoDatos.DRIVER_ID,
                rutaId = ruta.id,
                paradaId = ruta.paradas.first().id,
                solicitud =
                    solicitudParcial(pedido).copy(
                        resultado = ResultadoEntrega.COMPLETA,
                        cantidades =
                            pedido.items.map { item ->
                                CantidadEntregada(
                                    productoId = item.productoId,
                                    nombreProducto = item.nombreProducto,
                                    esperada = item.cantidad,
                                    entregada = item.cantidad,
                                    pendiente = 0,
                                )
                            },
                    ),
            )

            assertEquals(1, analitica.contar(EventosAnalitica.PARADA_COMPLETADA))
            assertEquals(1, analitica.contar(EventosAnalitica.RUTA_FINALIZADA))
            val evento = analitica.ultimo(EventosAnalitica.RUTA_FINALIZADA)
            assertEquals(carga.id, evento.parametros["carga_id"])
            assertEquals(ruta.id, evento.parametros["ruta_id"])
        }

    @Test
    fun `registrar incidencia emite incidencia_registrada`() =
        runTest {
            val (carga, _) = prepararCarga()
            val ruta = prepararRuta(carga)

            registrarIncidencia()(
                cargaId = carga.id,
                paradaId = ruta.paradas.first().id,
                tipo = TipoIncidencia.ESTABLECIMIENTO_CERRADO,
                severidad = SeveridadIncidencia.CRITICA,
                descripcion = "Local cerrado al llegar",
                reportadaPor = DemoDatos.DRIVER_ID,
                rutaId = ruta.id,
            )

            assertEquals(1, analitica.contar(EventosAnalitica.INCIDENCIA_REGISTRADA))
            val evento = analitica.ultimo(EventosAnalitica.INCIDENCIA_REGISTRADA)
            assertEquals(carga.id, evento.parametros["carga_id"])
            assertEquals(TipoIncidencia.ESTABLECIMIENTO_CERRADO.name, evento.parametros["tipo"])
            assertEquals(SeveridadIncidencia.CRITICA.name, evento.parametros["severidad"])
            assertTrue(evento.parametros["incidencia_id"]!!.startsWith("inc-"))
        }

    @Test
    fun `una entrega con incidencia grave no duplica parada_completada`() =
        runTest {
            val (carga, pedido) = prepararCarga()
            val ruta = prepararRuta(carga)

            registrarEntrega()(
                conductorId = DemoDatos.DRIVER_ID,
                rutaId = ruta.id,
                paradaId = ruta.paradas.first().id,
                solicitud =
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
                    ),
            )

            assertEquals(1, analitica.contar(EventosAnalitica.PARADA_COMPLETADA))
            assertEquals(1, analitica.contar(EventosAnalitica.INCIDENCIA_REGISTRADA))
        }
}
