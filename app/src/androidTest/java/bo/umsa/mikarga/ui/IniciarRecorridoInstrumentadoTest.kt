package bo.umsa.mikarga.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import bo.umsa.mikarga.CONDUCTOR_ID
import bo.umsa.mikarga.HiltTestActivity
import bo.umsa.mikarga.asegurarCargaAsignada
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.ui.screens.rutas.RecorridoScreen
import bo.umsa.mikarga.ui.theme.MiKargaTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

/** Flujo del conductor: verificar GPS y poner en marcha la ruta asignada. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class IniciarRecorridoInstrumentadoTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @Inject
    lateinit var cargas: CargaRepository

    @Before
    fun preparar() {
        hiltRule.inject()
        runBlocking { asegurarCargaAsignada(cargas) }
    }

    @Test
    fun gps_verificado_inicia_el_recorrido_y_muestra_la_siguiente_parada() {
        composeTestRule.setContent {
            MiKargaTheme {
                RecorridoScreen(
                    conductorId = CONDUCTOR_ID,
                    alVolver = {},
                    alRegistrarEntrega = { _, _ -> },
                )
            }
        }

        composeTestRule.onNodeWithText("Continuar con la ubicacion verificada").performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasText("Iniciar recorrido"))
        composeTestRule.onNodeWithText("Iniciar recorrido").performClick()

        composeTestRule.waitUntilAtLeastOneExists(hasText("Próxima parada"))
        composeTestRule.onNodeWithText("Registrar entrega en esta parada").assertIsDisplayed()
    }
}
