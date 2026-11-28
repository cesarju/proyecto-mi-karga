package bo.umsa.mikarga.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import bo.umsa.mikarga.HiltTestActivity
import bo.umsa.mikarga.NOMBRE_CONDUCTOR
import bo.umsa.mikarga.PLACA_DEMO
import bo.umsa.mikarga.ui.screens.cargas.CargasScreen
import bo.umsa.mikarga.ui.theme.MiKargaTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Flujo de logistica: agrupar un pedido aprobado y asignar vehiculo y conductor. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class CrearCargaInstrumentadoTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @Before
    fun preparar() {
        hiltRule.inject()
    }

    @Test
    fun nueva_carga_queda_creada_y_asignada() {
        composeTestRule.setContent {
            MiKargaTheme {
                CargasScreen(alVolver = {})
            }
        }
        composeTestRule.waitUntilAtLeastOneExists(hasText("Cargas"))

        composeTestRule.onNodeWithText("Nueva carga").performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasText("Pedidos aprobados"))

        composeTestRule
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))[0]
            .performClick()
        composeTestRule.onNodeWithText(PLACA_DEMO).performClick()
        composeTestRule.onNodeWithText(NOMBRE_CONDUCTOR).performClick()
        composeTestRule.onNodeWithText("Crear carga").performClick()

        composeTestRule.waitUntilAtLeastOneExists(hasText("Carga creada y asignada."))
        composeTestRule.onNodeWithText("Carga creada y asignada.").assertIsDisplayed()
    }
}
