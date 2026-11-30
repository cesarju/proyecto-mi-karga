package bo.umsa.mikarga.domain.model

/** Punto geografico simple, sin depender del SDK de Maps. */
data class Coordenada(
    val latitud: Double,
    val longitud: Double,
)

/** Estado operativo de una parada dentro de una ruta. */
enum class EstadoParada {
    PENDIENTE,
    EN_CURSO,
    ENTREGADA,
}

/** Datos minimos necesarios para planificar una parada. */
data class SolicitudParada(
    val establecimientoId: String,
    val nombre: String,
    val direccion: String,
    val coordenada: Coordenada,
)

/** Parada ya ordenada dentro de una ruta, con distancia y ETA acumulados. */
data class ParadaRuta(
    val id: String,
    val establecimientoId: String,
    val nombre: String,
    val direccion: String,
    val coordenada: Coordenada,
    val orden: Int,
    val estado: EstadoParada = EstadoParada.PENDIENTE,
    val distanciaDesdeAnteriorKm: Double = 0.0,
    val distanciaAcumuladaKm: Double = 0.0,
    val etaMinutosAcumulado: Int = 0,
)

/** Tramo de la ruta al que se le aplica trafico simulado. */
data class Tramo(
    val desde: Coordenada,
    val hasta: Coordenada,
)

/** Penalizacion de trafico simulada sobre un tramo de la ruta. */
data class PenalizacionTrafico(
    val tramo: Tramo,
    val minutosExtra: Int = 15,
)

/** Ruta calculada localmente para una carga. */
data class Ruta(
    val id: String,
    val cargaId: String,
    val conductorId: String,
    val planta: Coordenada,
    val paradas: List<ParadaRuta>,
    val distanciaTotalKm: Double,
    val etaTotalMinutos: Int,
    val trazado: List<Coordenada>,
    val actualizadaEnEpochSegundos: Long,
    val version: Int = 1,
    val penalizacion: PenalizacionTrafico? = null,
) {
    val pendientes: List<ParadaRuta>
        get() = paradas.filter { it.estado != EstadoParada.ENTREGADA }

    val siguiente: ParadaRuta?
        get() = pendientes.firstOrNull()

    val activa: Boolean
        get() = pendientes.isNotEmpty()
}

/** Motivo por el que se recalcula una ruta. */
enum class MotivoCambio {
    DESVIO,
    INCIDENCIA_GRAVE,
    CAMBIO_CARGA,
    TRAFICO,
    ELECCION_ALTERNATIVA,
}

/** Estado del detector entre lecturas consecutivas del GPS. */
data class EstadoDeteccion(
    val posicionesFueraRutaConsecutivas: Int = 0,
    /** Ultima lectura valida, necesaria para enviar dos posiciones al backend. */
    val posicionAnterior: Coordenada? = null,
    /** Evita repetir el aviso mientras el vehiculo siga fuera despues de recalcular. */
    val desvioActivo: Boolean = false,
)

/** Resultado de evaluar una posicion frente a la ruta vigente. */
data class DeteccionCambio(
    val hayCambio: Boolean,
    val motivo: MotivoCambio?,
    val estado: EstadoDeteccion,
    val distanciaFueraRutaMetros: Double,
    val dentroDeRuta: Boolean,
)

/** Resultado de un recalculo, incluido el tiempo de computo. */
data class ResultadoRecalculo(
    val ruta: Ruta,
    val motivo: MotivoCambio,
    val tiempoMs: Long,
    val cumpleObjetivo: Boolean,
    val alternativa: Ruta? = null,
)

/** Resultado de registrar una posicion del vehiculo. */
data class ResultadoPosicion(
    val estado: EstadoDeteccion,
    val deteccion: DeteccionCambio,
    val recalculo: ResultadoRecalculo? = null,
)

/** Parametros configurables del motor de rutas. */
object ParametrosRuta {
    const val VELOCIDAD_URBANA_KMH: Double = 25.0
    const val UMBRAL_DESVIO_METROS: Double = 300.0
    const val OBJETIVO_RECALCULO_MS: Long = 5_000L
    const val RADIO_TIERRA_METROS: Double = 6_371_000.0

    /** Planta de origen de la demo (Plaza Murillo, La Paz). */
    val PLANTA: Coordenada = Coordenada(-16.4897, -68.1193)
}
