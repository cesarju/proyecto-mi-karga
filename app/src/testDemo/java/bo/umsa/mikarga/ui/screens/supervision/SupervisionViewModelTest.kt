package bo.umsa.mikarga.ui.screens.supervision

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A2Fixtures.motor
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.ConductorActivo
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.service.SupervisionRemota
import bo.umsa.mikarga.domain.service.SupervisionRemotaVacia
import bo.umsa.mikarga.domain.usecase.ListarConductoresUseCase
import bo.umsa.mikarga.domain.usecase.ListarRutasActivasUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pruebas del ViewModel de supervision con tres conductores simulados. */
@OptIn(ExperimentalCoroutinesApi::class)
class SupervisionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val listarRutas = mockk<ListarRutasActivasUseCase>()
    private val listarConductores = mockk<ListarConductoresUseCase>()

    private fun crearRuta(
        cargaId: String,
        conductorId: String,
        indices: List<Int>,
    ) = motor
        .calcular(
            A2Fixtures.planta,
            indices.map { A2Fixtures.solicitudes[it] },
            25.0,
        ).copy(id = "rut-$cargaId", cargaId = cargaId, conductorId = conductorId)

    private fun crearViewModel(remoto: SupervisionRemota = SupervisionRemotaVacia): SupervisionViewModel =
        SupervisionViewModel(
            listarRutas = listarRutas,
            listarConductores = listarConductores,
            routing = motor,
            temporizador = A2Fixtures.TemporizadorInactivo,
            supervisionRemota = remoto,
        )

    private val rutas =
        listOf(
            crearRuta("car-sup-1", "uid_driver_001", listOf(0, 1)),
            crearRuta("car-sup-2", "uid_driver_002", listOf(1, 2)),
            crearRuta("car-sup-3", "uid_driver_003", listOf(2, 0)),
        )

    private val conductores =
        listOf(
            Usuario("uid_driver_001", "Juan Quispe", "jquispe", "j@mikarga.test", Rol.DRIVER),
            Usuario("uid_driver_002", "Ana Mamani", "amamani", "a@mikarga.test", Rol.DRIVER),
            Usuario("uid_driver_003", "Luis Choque", "lchoque", "l@mikarga.test", Rol.DRIVER),
        )

    @Test
    fun `inicializar muestra solo conductores con ruta activa`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listarRutas() } returns rutas
            coEvery { listarConductores() } returns conductores
            val viewModel = crearViewModel()

            viewModel.inicializar()
            runCurrent()

            val estado = viewModel.estado.value
            assertEquals(3, estado.activos)
            assertEquals(
                3,
                estado.conductores
                    .map { it.ruta.id }
                    .distinct()
                    .size,
            )
            assertEquals(
                listOf("Juan Quispe", "Ana Mamani", "Luis Choque"),
                estado.conductores.map { it.nombre },
            )
            assertTrue(estado.conductores.all { it.siguiente != null })
        }

    @Test
    fun `avanzar paso mueve a los tres conductores a la vez`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listarRutas() } returns rutas
            coEvery { listarConductores() } returns conductores
            val viewModel = crearViewModel()
            viewModel.inicializar()
            runCurrent()
            val posicionesIniciales =
                viewModel.estado.value.conductores
                    .map { it.posicion }

            viewModel.avanzarPaso()

            val actuales = viewModel.estado.value.conductores
            assertEquals(3, actuales.size)
            actuales.forEachIndexed { indice, conductor ->
                assertNotEquals(posicionesIniciales[indice], conductor.posicion)
                assertTrue(conductor.distanciaRecorridaKm > 0.0)
            }
        }

    @Test
    fun `al tocar un conductor se muestra su panel con carga y proxima parada`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listarRutas() } returns rutas
            coEvery { listarConductores() } returns conductores
            val viewModel = crearViewModel()
            viewModel.inicializar()
            runCurrent()

            viewModel.seleccionar("uid_driver_002")

            val seleccionado = viewModel.estado.value.seleccionado
            assertEquals("uid_driver_002", seleccionado?.conductorId)
            assertEquals("car-sup-2", seleccionado?.ruta?.cargaId)
            assertEquals("Ana Mamani", seleccionado?.nombre)
            assertTrue(seleccionado?.etaMinutos!! >= 0)
        }

    @Test
    fun `el backend remoto prevalece sobre la simulacion local`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listarRutas() } returns rutas
            coEvery { listarConductores() } returns conductores
            val remoto = mockk<SupervisionRemota>()
            coEvery { remoto.conductoresActivos() } returns
                listOf(
                    ConductorActivo(
                        conductorId = "uid_driver_001",
                        nombre = "Juan remoto",
                        cargaId = "car-remota",
                        rutaId = "rut-car-sup-1",
                        version = 9,
                        siguienteParadaId = "par-remota",
                        eta = "18 min",
                    ),
                )
            val viewModel = crearViewModel(remoto)

            viewModel.inicializar()
            runCurrent()

            val estado = viewModel.estado.value
            assertEquals(1, estado.activos)
            val conductor = estado.conductores.single()
            assertEquals("Juan remoto", conductor.nombre)
            assertEquals("car-remota", conductor.cargaId)
            assertEquals("18 min", conductor.etaRemota)
            assertEquals("par-remota", conductor.siguienteParadaRemotaId)
            assertEquals(9, conductor.ruta.version)
        }
}
