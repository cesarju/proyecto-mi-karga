package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.TipoNotificacion
import org.junit.Assert.assertEquals
import org.junit.Test

/** Payload FCM -> dominio: deep links, tipos y fecha del aviso. */
class NotificacionPushMapperTest {
    @Test
    fun `la asignacion abre la ruta del conductor`() {
        val aviso =
            NotificacionPushMapper.mapear(
                datos =
                    mapOf(
                        "notificationId" to "notif-1",
                        "kind" to "load_assigned",
                        "screen" to "RUTA",
                        "entityId" to "car-demo-1",
                    ),
                titulo = "Nueva carga asignada",
                cuerpo = null,
                enviadoEnEpochMilis = 1_700_000_123_000L,
            )

        assertEquals("notif-1", aviso.id)
        assertEquals(TipoNotificacion.ASIGNACION_CARGA, aviso.tipo)
        assertEquals(PantallaNotificacion.RUTA, aviso.pantalla)
        assertEquals("car-demo-1", aviso.entidadId)
        assertEquals("Tienes un aviso nuevo.", aviso.mensaje)
        assertEquals(1_700_000_123L, aviso.creadaEnEpochSegundos)
    }

    @Test
    fun `el recalculo critico abre supervision y el resto incidencias`() {
        val critico =
            NotificacionPushMapper.mapear(
                datos = mapOf("kind" to "critical_recalculation", "screen" to "SUPERVISION"),
                titulo = "Ruta recalculada",
                cuerpo = "Llegada 15 min mas tarde",
                enviadoEnEpochMilis = null,
            )
        val otro =
            NotificacionPushMapper.mapear(
                datos = mapOf("kind" to "critical_incident", "screen" to "PANTALLA_DESCONOCIDA"),
                titulo = "Incidencia",
                cuerpo = "Local cerrado",
                enviadoEnEpochMilis = 1_700_000_000_000L,
            )

        assertEquals(TipoNotificacion.RECALCULO_CRITICO, critico.tipo)
        assertEquals(PantallaNotificacion.SUPERVISION, critico.pantalla)
        assertEquals(TipoNotificacion.INCIDENCIA, otro.tipo)
        assertEquals(PantallaNotificacion.HISTORIAL, otro.pantalla)
    }
}
