package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.DeteccionCambio
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.Ruta

/** Detecta cambios relevantes que obligan a recalcular la ruta. */
object DetectorCambiosRelevantes {
    /**
     * Una sola posicion fuera de ruta no dispara: se requieren dos
     * consecutivas a mas de 300 m. Incidencia grave o cambio de carga
     * disparan de inmediato.
     */
    fun evaluar(
        posicion: Coordenada,
        ruta: Ruta,
        estado: EstadoDeteccion,
        incidenciaGrave: Boolean = false,
        cargaModificada: Boolean = false,
    ): DeteccionCambio {
        val distancia = GeometriaRutas.distanciaAPolilinea(posicion, ruta.trazado)
        val fuera = distancia > ParametrosRuta.UMBRAL_DESVIO_METROS
        val consecutivas = if (fuera) estado.posicionesFueraRutaConsecutivas + 1 else 0
        val nuevoEstado = EstadoDeteccion(consecutivas, posicionAnterior = posicion)

        val motivo =
            when {
                cargaModificada -> MotivoCambio.CAMBIO_CARGA
                incidenciaGrave -> MotivoCambio.INCIDENCIA_GRAVE
                consecutivas >= 2 -> MotivoCambio.DESVIO
                else -> null
            }
        return DeteccionCambio(
            hayCambio = motivo != null,
            motivo = motivo,
            estado = nuevoEstado,
            distanciaFueraRutaMetros = distancia,
            dentroDeRuta = !fuera,
        )
    }
}
