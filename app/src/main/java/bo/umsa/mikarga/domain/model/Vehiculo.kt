package bo.umsa.mikarga.domain.model

/** Estados operativos de un vehiculo de la flota. */
enum class EstadoVehiculo(
    val etiqueta: String,
) {
    DISPONIBLE("Disponible"),
    ASIGNADO("Asignado"),
    FUERA_DE_SERVICIO("Fuera de servicio"),
}

/** Vehiculo de la flota. La placa es unica en todo el sistema. */
data class Vehiculo(
    val id: String,
    val placa: String,
    val modelo: String,
    val capacidadKg: Double,
    val estado: EstadoVehiculo = EstadoVehiculo.DISPONIBLE,
)
