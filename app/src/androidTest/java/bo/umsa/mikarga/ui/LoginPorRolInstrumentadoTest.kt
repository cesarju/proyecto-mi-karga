package bo.umsa.mikarga.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import bo.umsa.mikarga.CLAVE_DEMO
import bo.umsa.mikarga.HiltTestActivity
import bo.umsa.mikarga.NOMBRE_ADMIN
import bo.umsa.mikarga.NOMBRE_CONDUCTOR
import bo.umsa.mikarga.NOMBRE_LOGISTICA
import bo.umsa.mikarga.NOMBRE_TIENDA
import bo.umsa.mikarga.USUARIO_ADMIN
import bo.umsa.mikarga.USUARIO_CONDUCTOR
import bo.umsa.mikarga.USUARIO_LOGISTICA
import bo.umsa.mikarga.USUARIO_TIENDA
import bo.umsa.mikarga.ui.navigation.MiKargaNavHost
import bo.umsa.mikarga.ui.theme.MiKargaTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Comprueba que el login demo abre el inicio correspondiente a cada rol. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class LoginPorRolInstrumentadoTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @Before
    fun preparar() {
        hiltRule.inject()
    }

    @Test
    fun admin_accede_a_su_panel() = verificar(USUARIO_ADMIN, NOMBRE_ADMIN)

    @Test
    fun logistica_accede_a_su_panel() = verificar(USUARIO_LOGISTICA, NOMBRE_LOGISTICA)

    @Test
    fun conductor_accede_a_su_panel() = verificar(USUARIO_CONDUCTOR, NOMBRE_CONDUCTOR)

    @Test
    fun tienda_accede_a_su_panel() = verificar(USUARIO_TIENDA, NOMBRE_TIENDA)

    private fun verificar(
        identificador: String,
        nombre: String,
    ) {
        composeTestRule.setContent {
            MiKargaTheme {
                MiKargaNavHost()
            }
        }
        composeTestRule.waitUntilAtLeastOneExists(hasText("Inicia sesion"))

        composeTestRule.onAllNodes(hasSetTextAction())[0].performTextInput(identificador)
        composeTestRule.onAllNodes(hasSetTextAction())[1].performTextInput(CLAVE_DEMO)
        composeTestRule.onNodeWithText("Ingresar").performClick()

        composeTestRule.waitUntilAtLeastOneExists(hasText("Hola, $nombre"))
        composeTestRule.onNodeWithText("Rol:").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Cerrar sesion").performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasText("Inicia sesion"))
        composeTestRule.onAllNodesWithText(identificador).assertCountEquals(0)
    }
}
