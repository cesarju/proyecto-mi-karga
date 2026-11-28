package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.dao.PosicionDao
import bo.umsa.mikarga.data.local.entity.PosicionEntity
import bo.umsa.mikarga.domain.model.Posicion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Pruebas del repositorio offline-first de posiciones. */
@OptIn(ExperimentalCoroutinesApi::class)
class PosicionRepositoryImplTest {
    private val dao = mockk<PosicionDao>(relaxed = true)
    private val repositorio = PosicionRepositoryImpl(dao)

    @Test
    fun `guardar conserva el client_id generado en el dispositivo`() =
        runTest {
            val posicion =
                Posicion(
                    cargaId = "car-1",
                    latitud = -16.5,
                    longitud = -68.12,
                    timestamp = 1_700_000_000L,
                    clientId = "cliente-1",
                )
            val capturada = slot<PosicionEntity>()
            coEvery { dao.insertar(capture(capturada)) } returns 9L

            repositorio.guardar(posicion)

            assertEquals("cliente-1", capturada.captured.clientId)
            assertEquals("car-1", capturada.captured.cargaId)
            assertEquals(-16.5, capturada.captured.latitud, 0.0)
            assertFalse(capturada.captured.sincronizada)
        }

    @Test
    fun `obtenerPendientes mapea las filas de Room al dominio`() =
        runTest {
            val fila =
                PosicionEntity(
                    id = 4L,
                    cargaId = "car-2",
                    latitud = -16.51,
                    longitud = -68.13,
                    timestamp = 1_700_000_010L,
                    clientId = "cliente-2",
                )
            coEvery { dao.obtenerPendientes(50) } returns listOf(fila)

            val pendientes = repositorio.obtenerPendientes(50)

            assertEquals(1, pendientes.size)
            assertEquals(4L, pendientes.first().id)
            assertEquals("cliente-2", pendientes.first().clientId)
            assertEquals(1_700_000_010L, pendientes.first().timestamp)
            coVerify { dao.obtenerPendientes(50) }
        }

    @Test
    fun `los flujos reflejan pendientes y contador`() =
        runTest {
            val fila =
                PosicionEntity(
                    id = 1L,
                    cargaId = "car-3",
                    latitud = 0.0,
                    longitud = 0.0,
                    timestamp = 1L,
                    clientId = "cliente-3",
                )
            every { dao.pendientes() } returns flowOf(listOf(fila))
            every { dao.contarPendientes() } returns flowOf(3)

            val pendientes = repositorio.pendientes().first()
            assertEquals("cliente-3", pendientes.first().clientId)
            assertEquals(3, repositorio.contarPendientes().first())
        }

    @Test
    fun `marcarSincronizadas ignora lotes vacios`() =
        runTest {
            repositorio.marcarSincronizadas(emptyList())

            coVerify(exactly = 0) { dao.marcarSincronizadas(any()) }
        }

    @Test
    fun `marcarSincronizadas pasa los ids confirmados al DAO`() =
        runTest {
            repositorio.marcarSincronizadas(listOf(1L, 2L))

            coVerify { dao.marcarSincronizadas(listOf(1L, 2L)) }
        }
}
