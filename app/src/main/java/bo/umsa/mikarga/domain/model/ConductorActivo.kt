package bo.umsa.mikarga.domain.model

/** Conductor con recorrido activo devuelto por el backend de supervision. */
data class ConductorActivo(
    val conductorId: String,
    val nombre: String,
    val cargaId: String,
    val rutaId: String,
    val version: Int = 1,
    val siguienteParadaId: String = "",
    val siguienteEstablecimientoId: String = "",
    val eta: String? = null,
)
