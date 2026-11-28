package bo.umsa.mikarga.domain.model

/** Conteosbasicos para el grafico de anillo de entregas. */
data class ConteoEntregas(
    val completadas: Int = 0,
    val pendientes: Int = 0,
    val parciales: Int = 0,
    val fallidas: Int = 0,
) {
    val total: Int
        get() = completadas + pendientes + parciales + fallidas
}

/** Distancia y tiempo reales calculados para un recorrido. */
@Suppress("LongParameterList")
data class ReporteRecorrido(
    val cargaId: String,
    val conductorId: String,
    val conductorNombre: String,
    val distanciaKm: Double,
    val duracionMinutos: Int,
    val entregadas: Int,
    val totalParadas: Int,
)

/** Rendimiento agregado por conductor para el grafico de barras. */
@Suppress("LongParameterList")
data class ReporteConductor(
    val conductorId: String,
    val nombre: String,
    val completadas: Int,
    val parciales: Int,
    val incidencias: Int,
    val distanciaKm: Double,
    val duracionMinutos: Int,
)

/** Reporte completo consumido por la pantalla de reportes. */
@Suppress("LongParameterList")
data class ReporteGeneral(
    val conteos: ConteoEntregas,
    val recorridos: List<ReporteRecorrido>,
    val conductores: List<ReporteConductor>,
    val distanciaTotalKm: Double,
    val tiempoTotalMinutos: Int,
    val generadoEnEpochSegundos: Long,
)
