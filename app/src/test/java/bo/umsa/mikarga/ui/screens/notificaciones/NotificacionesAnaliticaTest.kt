package bo.umsa.mikarga.ui.screens.notificaciones

import bo.umsa.mikarga.AnaliticaFalsa
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.TipoNotificacion
import bo.umsa.mikarga.domain.service.EventosAnalitica
import bo.umsa.mikarga.domain.usecase.MarcarNotificacionLeidaUseCase
import bo.umsa.mikarga.domain.usecase.ObservarNotificacionesUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** La apertura desde la bandeja in-app registra notificacion_abierta una vez. */
class NotificacionesAnaliticaTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `registrarApertura usa las claves exactas del evento`() {
        val observar = mockk<ObservarNotificacionesUseCase>()
        every { observar() } returns flowOf(emptyList())
        val analitica = AnaliticaFalsa()
        val viewModel =
            NotificacionesViewModel(
                observarNotificaciones = observar,
                marcarNotificacionLeida = mockk<MarcarNotificacionLeidaUseCase>(relaxed = true),
                analitica = analitica,
            )
        val notificacion =
            NotificacionApp(
                id = "not-42",
                tipo = TipoNotificacion.ASIGNACION_CARGA,
                titulo = "Carga asignada",
                mensaje = "Mensaje",
                pantalla = PantallaNotificacion.CARGA,
                entidadId = "car-42",
                creadaEnEpochSegundos = 1_000L,
            )

        viewModel.registrarApertura(notificacion)
        viewModel.registrarApertura(notificacion)

        assertEquals(2, analitica.contar(EventosAnalitica.NOTIFICACION_ABIERTA))
        val evento = analitica.ultimo(EventosAnalitica.NOTIFICACION_ABIERTA)
        assertEquals("not-42", evento.parametros["notificacion_id"])
        assertEquals(TipoNotificacion.ASIGNACION_CARGA.name, evento.parametros["tipo"])
        assertEquals(PantallaNotificacion.CARGA.name, evento.parametros["pantalla"])
        assertEquals("bandeja", evento.parametros["origen"])
    }
}
