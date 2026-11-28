package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.data.fake.DemoDatos
import bo.umsa.mikarga.data.fake.FakeCargaRepository
import bo.umsa.mikarga.data.fake.FakeEntregaRepository
import bo.umsa.mikarga.data.fake.FakeEstablecimientoRepository
import bo.umsa.mikarga.data.fake.FakeIncidenciaRepository
import bo.umsa.mikarga.data.fake.FakePedidoRepository
import bo.umsa.mikarga.data.fake.FakeRutaRepository
import bo.umsa.mikarga.data.fake.FakeUserRepository
import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.Entrega
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Agregaciones usadas por las tarjetas y los graficos de reportes. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReporteUseCasesTest {
    private val reloj = A2Fixtures.RelojFijo(12_000L)
    private val entregas = FakeEntregaRepository()
    private val incidencias = FakeIncidenciaRepository()
    private val cargas = FakeCargaRepository()
    private val pedidos = FakePedidoRepository()
    private val establecimientos = FakeEstablecimientoRepository()
    private val usuarios = FakeUserRepository(establecimientos)
    private val rutas = FakeRutaRepository(A2Fixtures.motor)

    private suspend fun prepararCarga(): Carga =
        cargas.crear(
            Carga(
                id = "car-reporte",
                pedidoIds = listOf("ped-demo-001"),
                vehiculoId = DemoDatos.vehiculos.first().id,
                conductorId = DemoDatos.DRIVER_ID,
                estado = EstadoCarga.IN_TRANSIT,
                creadaEnEpochSegundos = 1_000L,
            ),
        )

    private suspend fun prepararRuta(carga: Carga): Ruta {
        val base = A2Fixtures.ruta(cargaId = carga.id, conductorId = DemoDatos.DRIVER_ID)
        val paradas =
            base.paradas.mapIndexed { indice, parada ->
                if (indice == 0) {
                    parada.copy(
                        establecimientoId = DemoDatos.STORE_ID,
                        estado = EstadoParada.ENTREGADA,
                    )
                } else {
                    parada
                }
            }
        return rutas.guardar(base.copy(paradas = paradas))
    }

    private suspend fun guardarEntrega(
        id: String,
        resultado: ResultadoEntrega,
    ) {
        entregas.guardar(
            Entrega(
                id = id,
                cargaId = "car-reporte",
                paradaId = "par-$id",
                establecimientoId = DemoDatos.STORE_ID,
                resultado = resultado,
                cantidades =
                    listOf(
                        CantidadEntregada("prod", "Leche", 10, if (resultado == ResultadoEntrega.COMPLETA) 10 else 6, 4),
                    ),
                evidencias =
                    listOf(
                        EvidenciaEntrega(TipoEvidencia.IMAGEN_EJEMPLO, "ejemplo://$id"),
                    ),
                firma = null,
                confirmadaEnEpochSegundos = 2_000L,
            ),
        )
    }

    private fun generar() =
        GenerarReporteUseCase(
            entregas = entregas,
            incidencias = incidencias,
            cargas = cargas,
            pedidos = pedidos,
            usuarios = usuarios,
            rutas = rutas,
            reloj = reloj,
        )

    @Test
    fun `el reporte cuenta entregas, pendientes e incidencias`() =
        runTest {
            val carga = prepararCarga()
            val ruta = prepararRuta(carga)
            guardarEntrega("ent-1", ResultadoEntrega.COMPLETA)
            guardarEntrega("ent-2", ResultadoEntrega.PARCIAL)
            incidencias.guardar(
                Incidencia(
                    id = "inc-1",
                    cargaId = carga.id,
                    paradaId = ruta.paradas.first().id,
                    tipo = TipoIncidencia.PRODUCTO_DANADO,
                    severidad = SeveridadIncidencia.MEDIA,
                    descripcion = "Producto danado",
                    reportadaPor = DemoDatos.DRIVER_ID,
                    creadaEnEpochSegundos = 2_500L,
                ),
            )

            val reporte = generar()()

            assertEquals(1, reporte.conteos.completadas)
            assertEquals(1, reporte.conteos.parciales)
            assertEquals(0, reporte.conteos.fallidas)
            assertEquals(2, reporte.conteos.pendientes)
            assertEquals(4, reporte.conteos.total)
            assertEquals(12L, reporte.generadoEnEpochSegundos)
        }

    @Test
    fun `el reporte resume distancia tiempo y rendimiento por conductor`() =
        runTest {
            val carga = prepararCarga()
            val ruta = prepararRuta(carga)
            guardarEntrega("ent-1", ResultadoEntrega.COMPLETA)
            guardarEntrega("ent-2", ResultadoEntrega.PARCIAL)
            incidencias.guardar(
                Incidencia(
                    id = "inc-1",
                    cargaId = carga.id,
                    paradaId = null,
                    tipo = TipoIncidencia.TRAFICO,
                    severidad = SeveridadIncidencia.BAJA,
                    descripcion = "Trafico",
                    reportadaPor = DemoDatos.DRIVER_ID,
                    creadaEnEpochSegundos = 2_500L,
                ),
            )

            val reporte = generar()()
            val recorrido = reporte.recorridos.single()
            val conductor = reporte.conductores.single()

            assertEquals(carga.id, recorrido.cargaId)
            assertEquals(DemoDatos.DRIVER_NOMBRE, recorrido.conductorNombre)
            assertEquals(ruta.distanciaTotalKm, recorrido.distanciaKm, 0.0)
            assertEquals(ruta.etaTotalMinutos, recorrido.duracionMinutos)
            assertEquals(2, recorrido.entregadas)
            assertEquals(ruta.paradas.size, recorrido.totalParadas)
            assertEquals(DemoDatos.DRIVER_ID, conductor.conductorId)
            assertEquals(1, conductor.completadas)
            assertEquals(1, conductor.parciales)
            assertEquals(1, conductor.incidencias)
            assertEquals(ruta.distanciaTotalKm, conductor.distanciaKm, 0.0)
            assertEquals(ruta.distanciaTotalKm, reporte.distanciaTotalKm, 0.0)
            assertEquals(ruta.etaTotalMinutos, reporte.tiempoTotalMinutos)
        }

    @Test
    fun `sin cargas solo se cuentan pedidos aprobados sin ruta`() =
        runTest {
            val reporte = generar()()

            assertEquals(0, reporte.conteos.completadas)
            assertEquals(0, reporte.conteos.parciales)
            assertEquals(0, reporte.conteos.fallidas)
            assertEquals(1, reporte.conteos.pendientes)
            assertTrue(reporte.recorridos.isEmpty())
            assertTrue(reporte.conductores.isEmpty())
            assertEquals(0.0, reporte.distanciaTotalKm, 0.0)
            assertEquals(0, reporte.tiempoTotalMinutos)
        }
}
