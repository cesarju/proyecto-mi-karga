package bo.umsa.mikarga

import bo.umsa.mikarga.data.fake.MotorRutasLocal
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.service.Reloj
import bo.umsa.mikarga.domain.service.TemporizadorSimulacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Datos compartidos por las pruebas de la fase A2. */
object A2Fixtures {
    /** Reloj determinista para medir recalculos en pruebas. */
    class RelojFijo(
        private val millis: Long = 1_000L,
    ) : Reloj {
        override fun ahoraMillis(): Long = millis
    }

    val motor = MotorRutasLocal(RelojFijo())

    /** Sin ticks automaticos: las pruebas avanzan la simulacion de forma explicita. */
    object TemporizadorInactivo : TemporizadorSimulacion {
        override fun ticks(intervaloMs: () -> Long): Flow<Unit> = emptyFlow()
    }

    val planta: Coordenada = ParametrosRuta.PLANTA

    val solicitudes: List<SolicitudParada> =
        listOf(
            SolicitudParada("est-1", "Tienda Norte", "Av. Norte 1", Coordenada(-16.5, -68.12)),
            SolicitudParada("est-2", "Mercado Centro", "Av. Centro 2", Coordenada(-16.495, -68.115)),
            SolicitudParada("est-3", "Tienda Sur", "Av. Sur 3", Coordenada(-16.51, -68.13)),
        )

    fun ruta(
        cargaId: String = "car-a2-1",
        conductorId: String = "uid_driver_001",
        estadoPrimera: EstadoParada = EstadoParada.PENDIENTE,
    ): Ruta {
        val calculada = motor.calcular(planta, solicitudes, ParametrosRuta.VELOCIDAD_URBANA_KMH)
        return calculada.copy(
            id = "rut-$cargaId",
            cargaId = cargaId,
            conductorId = conductorId,
            paradas =
                calculada.paradas.mapIndexed { indice, parada ->
                    if (indice == 0) parada.copy(estado = estadoPrimera) else parada
                },
        )
    }
}
