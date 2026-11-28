package bo.umsa.mikarga.domain.model

/** Catalogo de incidencias permitidas durante una entrega o el recorrido. */
enum class TipoIncidencia(
    val etiqueta: String,
) {
    ESTABLECIMIENTO_CERRADO("Establecimiento cerrado"),
    PRODUCTO_DANADO("Producto dañado"),
    PRODUCTO_FALTANTE("Producto faltante"),
    TRAFICO("Tráfico"),
    FALLA_MECANICA("Falla mecánica"),
}

/** Severidad de una incidencia; ALTA y CRITICA disparan recalculo de la ruta. */
enum class SeveridadIncidencia(
    val etiqueta: String,
    val esGrave: Boolean,
) {
    BAJA("Baja", false),
    MEDIA("Media", false),
    ALTA("Alta", true),
    CRITICA("Crítica", true),
}

/** Incidencia reportada por el conductor y visible para logistica. */
@Suppress("LongParameterList")
data class Incidencia(
    val id: String,
    val cargaId: String,
    val paradaId: String?,
    val tipo: TipoIncidencia,
    val severidad: SeveridadIncidencia,
    val descripcion: String,
    val reportadaPor: String,
    val creadaEnEpochSegundos: Long,
    val clientId: String = id,
    val rutaId: String = "",
    val latitud: Double? = null,
    val longitud: Double? = null,
    val estadoSincronizacion: EstadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
) {
    val esGrave: Boolean
        get() = severidad.esGrave
}

/** Incidencia guardada junto con el recalculo que pudo disparar. */
data class ResultadoRegistroIncidencia(
    val incidencia: Incidencia,
    val recalculo: ResultadoRecalculo? = null,
)
