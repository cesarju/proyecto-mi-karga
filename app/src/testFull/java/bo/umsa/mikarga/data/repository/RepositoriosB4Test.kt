package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.dao.EntregaPendienteDao
import bo.umsa.mikarga.data.local.dao.EvidenciaPendienteDao
import bo.umsa.mikarga.data.local.dao.IncidenciaPendienteDao
import bo.umsa.mikarga.data.local.entity.EntregaPendienteEntity
import bo.umsa.mikarga.data.local.entity.EvidenciaPendienteEntity
import bo.umsa.mikarga.data.local.entity.IncidenciaPendienteEntity
import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.Entrega
import bo.umsa.mikarga.domain.model.EstadoSincronizacion
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.service.CompresorEvidencias
import bo.umsa.mikarga.domain.service.EvidenciaComprimida
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Offline-first: Room primero, compression y programa de sincronizacion despues. */
@OptIn(ExperimentalCoroutinesApi::class)
class RepositoriosB4Test {
    private val entregasDao = mockk<EntregaPendienteDao>(relaxed = true)
    private val evidenciasDao = mockk<EvidenciaPendienteDao>(relaxed = true)
    private val incidenciasDao = mockk<IncidenciaPendienteDao>(relaxed = true)
    private val sincronizador = mockk<SincronizadorEntregas>(relaxed = true)

    private val compresor =
        object : CompresorEvidencias {
            override suspend fun comprimir(uriLocal: String) =
                EvidenciaComprimida(rutaLocal = "/cache/evidencia.jpg", bytes = byteArrayOf(1, 2, 3))
        }

    private fun repositorioEntregas() =
        EntregaRepositoryImpl(
            entregasDao,
            evidenciasDao,
            compresor,
            sincronizador,
            jsonPruebas,
        )

    private fun repositorioIncidencias() =
        IncidenciaRepositoryImpl(
            incidenciasDao,
            sincronizador,
        )

    @Test
    fun `guardar entrega genera client_id y encola la evidencia comprimida`() =
        runTest {
            val entrada = slot<EntregaPendienteEntity>()
            val evidenciaEntrada = slot<EvidenciaPendienteEntity>()
            coEvery { entregasDao.insertar(capture(entrada)) } returns 1L
            coEvery { evidenciasDao.insertar(capture(evidenciaEntrada)) } returns 2L

            val guardada = repositorioEntregas().guardar(entrega(clientId = "id-local"))

            assertTrue(esUuid(guardada.clientId))
            assertEquals(EstadoSincronizacion.PENDIENTE, guardada.estadoSincronizacion)
            assertEquals("pendiente", entrada.captured.estado)
            assertEquals("partial", entrada.captured.resultado)
            assertEquals("Ana", entrada.captured.receptor)
            assertEquals("/cache/evidencia.jpg", evidenciaEntrada.captured.uriLocal)
            assertEquals(guardada.clientId, evidenciaEntrada.captured.entregaClientId)
            coVerify { sincronizador.programar() }
        }

    @Test
    fun `un client_id de cliente se conserva para garantizar idempotencia`() =
        runTest {
            val entrada = slot<EntregaPendienteEntity>()
            coEvery { entregasDao.insertar(capture(entrada)) } returns 1L
            val clientId = "70000000-0000-4000-8000-000000000001"

            val guardada = repositorioEntregas().guardar(entrega(clientId = clientId, evidencias = emptyList()))

            assertEquals(clientId, guardada.clientId)
            assertEquals(clientId, entrada.captured.clientId)
            coVerify(exactly = 0) { evidenciasDao.insertar(any()) }
        }

    @Test
    fun `guardar incidencia conserva ruta y posicion y programa la cola`() =
        runTest {
            val entrada = slot<IncidenciaPendienteEntity>()
            coEvery { incidenciasDao.insertar(capture(entrada)) } returns 1L
            val clientId = "70000000-0000-4000-8000-000000000002"

            val guardada =
                repositorioIncidencias().guardar(
                    incidencia(clientId = clientId),
                )

            assertEquals(clientId, guardada.clientId)
            assertEquals(EstadoSincronizacion.PENDIENTE, guardada.estadoSincronizacion)
            assertEquals("car-1", entrada.captured.cargaId)
            assertEquals("rut-1", entrada.captured.rutaId)
            assertEquals(-16.5, entrada.captured.latitud)
            assertEquals(-68.12, entrada.captured.longitud)
            assertEquals("pendiente", entrada.captured.estado)
            coVerify { sincronizador.programar() }
        }

    private fun entrega(
        clientId: String,
        evidencias: List<EvidenciaEntrega> =
            listOf(EvidenciaEntrega(TipoEvidencia.FOTO_CAMARA, "content://foto", "Foto")),
    ) = Entrega(
        id = clientId,
        cargaId = "car-1",
        paradaId = "par-1",
        establecimientoId = "est-1",
        resultado = ResultadoEntrega.PARCIAL,
        cantidades = listOf(CantidadEntregada("prod-1", "Leche", 12, 8, 4)),
        evidencias = evidencias,
        firma = FirmaReceptor("Ana"),
        confirmadaEnEpochSegundos = 1_700_000_000L,
        clientId = clientId,
        estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
    )

    private fun incidencia(clientId: String) =
        Incidencia(
            id = clientId,
            cargaId = "car-1",
            paradaId = "par-1",
            tipo = TipoIncidencia.TRAFICO,
            severidad = SeveridadIncidencia.ALTA,
            descripcion = "Retraso por trafico",
            reportadaPor = "uid_driver_001",
            creadaEnEpochSegundos = 1_700_000_000L,
            clientId = clientId,
            rutaId = "rut-1",
            latitud = -16.5,
            longitud = -68.12,
        )
}
