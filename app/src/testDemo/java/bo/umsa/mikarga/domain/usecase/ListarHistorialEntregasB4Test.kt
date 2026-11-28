package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Entrega
import bo.umsa.mikarga.domain.model.EstadoSincronizacion
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.EntregaRepository
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.service.EntregaRemota
import bo.umsa.mikarga.domain.service.HistorialEntregasRemoto
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** El historial fusiona la cola local con el backend y conserva URLs firmadas. */
@OptIn(ExperimentalCoroutinesApi::class)
class ListarHistorialEntregasB4Test {
    private val entregas = mockk<EntregaRepository>()
    private val cargas = mockk<CargaRepository>(relaxed = true)
    private val usuarios = mockk<UserRepository>(relaxed = true)
    private val establecimientos = mockk<EstablecimientoRepository>(relaxed = true)

    private fun repositorioRemoto(entradas: List<EntregaRemota>) =
        object : HistorialEntregasRemoto {
            override suspend fun listar(cargaId: String?): List<EntregaRemota> = entradas
        }

    private fun useCase(remoto: HistorialEntregasRemoto) =
        ListarHistorialEntregasUseCase(
            entregas = entregas,
            cargas = cargas,
            usuarios = usuarios,
            establecimientos = establecimientos,
            historialRemoto = remoto,
        )

    @Test
    fun `entregas locales y remotas se muestran juntas`() =
        runTest {
            coEvery { entregas.listar() } returns listOf(entregaLocal("ent-local", 100L))
            coEvery { cargas.listar() } returns emptyList()
            coEvery { usuarios.listarUsuarios() } returns emptyList()
            coEvery { establecimientos.listar() } returns emptyList()

            val resultado =
                useCase(
                    repositorioRemoto(
                        listOf(
                            EntregaRemota(
                                id = "ent-remota",
                                cargaId = "car-1",
                                resultado = ResultadoEntrega.PARCIAL,
                                creadaEnEpochSegundos = 200L,
                                evidenciasUrl = listOf("https://firmada/evidencia"),
                            ),
                        ),
                    ),
                )()

            assertEquals(2, resultado.size)
            assertTrue(resultado.any { it.entrega.id == "ent-local" })
            val remota = resultado.single { it.entrega.id == "ent-remota" }
            assertEquals(ResultadoEntrega.PARCIAL, remota.entrega.resultado)
            assertEquals(
                listOf("https://firmada/evidencia"),
                remota.entrega.evidenciasUrl,
            )
            assertEquals(EstadoSincronizacion.SINCRONIZADA, remota.entrega.estadoSincronizacion)
        }

    @Test
    fun `la version remota prevalece sobre la cola local pendiente`() =
        runTest {
            coEvery { entregas.listar() } returns listOf(entregaLocal("ent-1", 100L))
            coEvery { cargas.listar() } returns emptyList()
            coEvery { usuarios.listarUsuarios() } returns emptyList()
            coEvery { establecimientos.listar() } returns emptyList()

            val resultado =
                useCase(
                    repositorioRemoto(
                        listOf(
                            EntregaRemota(
                                id = "ent-1",
                                cargaId = "car-1",
                                resultado = ResultadoEntrega.COMPLETA,
                                creadaEnEpochSegundos = 100L,
                                evidenciasUrl = listOf("https://firmada/firma"),
                            ),
                        ),
                    ),
                )()

            val unica = resultado.single()
            assertEquals("ent-1", unica.entrega.id)
            assertEquals(EstadoSincronizacion.SINCRONIZADA, unica.entrega.estadoSincronizacion)
            assertEquals(listOf("https://firmada/firma"), unica.entrega.evidenciasUrl)
        }

    private fun entregaLocal(
        id: String,
        confirmadaEn: Long,
    ) = Entrega(
        id = id,
        cargaId = "car-1",
        paradaId = "par-1",
        establecimientoId = "est-1",
        resultado = ResultadoEntrega.COMPLETA,
        cantidades = emptyList(),
        evidencias = emptyList(),
        firma = null,
        confirmadaEnEpochSegundos = confirmadaEn,
        clientId = id,
        estadoSincronizacion = EstadoSincronizacion.PENDIENTE,
    )
}
