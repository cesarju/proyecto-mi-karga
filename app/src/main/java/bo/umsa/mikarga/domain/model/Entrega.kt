package bo.umsa.mikarga.domain.model

/** Resultado operativo de una entrega registrada por el conductor. */
enum class ResultadoEntrega(
    val etiqueta: String,
) {
    COMPLETA("Completa"),
    PARCIAL("Parcial"),
    FALLIDA("Fallida"),
}

/** Origen de la evidencia adjunta a una entrega. */
enum class TipoEvidencia(
    val etiqueta: String,
) {
    FOTO_CAMARA("Foto de camara"),
    IMAGEN("Imagen adjunta"),
    IMAGEN_EJEMPLO("Imagen de ejemplo"),
    FIRMA("Firma del receptor"),
}

/** Estado de sincronizacion remota de una entrega offline-first. */
enum class EstadoSincronizacion {
    PENDIENTE,
    SINCRONIZADA,
    FALLIDA,
}

/** Evidencia simple: el flavor demo guarda una referencia, no archivos reales. */
data class EvidenciaEntrega(
    val tipo: TipoEvidencia,
    val referencia: String,
    val descripcion: String = "",
)

/** Trazos de la firma dibujados en el lienzo de Compose. */
data class FirmaReceptor(
    val nombre: String,
    val trazos: List<List<Pair<Float, Float>>> = emptyList(),
)

/** Cantidades acordadas para un producto dentro de una entrega. */
data class CantidadEntregada(
    val productoId: String,
    val nombreProducto: String,
    val esperada: Int,
    val entregada: Int,
    val pendiente: Int,
)

/** Datos capturados en la pantalla antes de validar y registrar la entrega. */
@Suppress("LongParameterList")
data class SolicitudRegistroEntrega(
    val resultado: ResultadoEntrega? = null,
    val nombreReceptor: String = "",
    val cantidades: List<CantidadEntregada> = emptyList(),
    val evidencias: List<EvidenciaEntrega> = emptyList(),
    val firma: FirmaReceptor? = null,
    val incidencia: Incidencia? = null,
)

/** Registro final de la entrega de una parada. */
@Suppress("LongParameterList")
data class Entrega(
    val id: String,
    val cargaId: String,
    val paradaId: String,
    val establecimientoId: String,
    val resultado: ResultadoEntrega,
    val cantidades: List<CantidadEntregada>,
    val evidencias: List<EvidenciaEntrega>,
    val firma: FirmaReceptor?,
    val incidenciaId: String? = null,
    val confirmadaEnEpochSegundos: Long,
    val clientId: String = id,
    val estadoSincronizacion: EstadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
    val evidenciasUrl: List<String> = emptyList(),
)

/** Resultado de registrar una entrega: incluye el estado final de la ruta. */
@Suppress("LongParameterList")
data class ResultadoRegistroEntrega(
    val entrega: Entrega,
    val ruta: Ruta,
    val cargaCompletada: Boolean,
    val recalculo: ResultadoRecalculo? = null,
)

/** Entrega enriquecida para el historial filtrable. */
data class EntregaResumen(
    val entrega: Entrega,
    val conductorId: String,
    val conductorNombre: String,
    val establecimientoNombre: String,
)
