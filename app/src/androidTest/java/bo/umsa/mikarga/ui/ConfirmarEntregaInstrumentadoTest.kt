package bo.umsa.mikarga.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import bo.umsa.mikarga.CARGA_ID
import bo.umsa.mikarga.CONDUCTOR_ID
import bo.umsa.mikarga.HiltTestActivity
import bo.umsa.mikarga.asegurarCargaAsignada
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.ui.screens.entregas.EntregaScreen
import bo.umsa.mikarga.ui.theme.MiKargaTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/** Flujo del conductor: cerrar una parada con resultado, receptor y evidencia. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class ConfirmarEntregaInstrumentadoTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @Inject
    lateinit var cargas: CargaRepository

    @Inject
    lateinit var rutas: RutaRepository

    private lateinit var rutaId: String
    private lateinit var paradaId: String

    @Before
    fun preparar() {
        hiltRule.inject()
        runBlocking {
            asegurarCargaAsignada(cargas)
            val ruta = rutas.obtener(CARGA_ID) ?: error("No existe la ruta sembrada de la carga de pruebas.")
            rutaId = ruta.id
            paradaId = ruta.paradas.first().id
        }
    }

    @Test
    fun entrega_completa_registra_y_notifica_al_cierre() {
        val terminado = AtomicBoolean(false)
        composeTestRule.setContent {
            MiKargaTheme {
                EntregaScreen(
                    conductorId = CONDUCTOR_ID,
                    rutaId = rutaId,
                    paradaId = paradaId,
                    alVolver = {},
                    alTerminar = { terminado.set(true) },
                )
            }
        }

        composeTestRule.waitUntilAtLeastOneExists(hasText("Nombre del receptor"))
        composeTestRule.onNode(hasText("Completa") and hasClickAction()).performClick()
        composeTestRule
            .onNode(hasSetTextAction() and hasText("Nombre del receptor"))
            .performTextInput("Ana Perez")
        composeTestRule.onNodeWithText("Usar imagen de ejemplo").performScrollTo().performClick()
        composeTestRule.onNode(hasText("Confirmar entrega") and hasClickAction()).performClick()

        composeTestRule.waitUntil(timeoutMillis = 10_000) { terminado.get() }
        assertTrue(terminado.get())
        composeTestRule.onNodeWithText("Usar imagen de ejemplo").assertIsDisplayed()
    }
}
