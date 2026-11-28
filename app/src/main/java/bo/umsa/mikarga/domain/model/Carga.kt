package bo.umsa.mikarga.domain.model

/** Estados permitidos de una carga. */
enum class EstadoCarga(
    val etiqueta: String,
) {
    PENDING("Pendiente"),
    PREPARED("Preparada"),
    ASSIGNED("Asignada"),
    IN_TRANSIT("En transito"),
    COMPLETED("Completada"),
    CANCELLED("Cancelada"),
}

/** Un vehiculo o conductor con carga en estos estados ya esta ocupado. */
val EstadoCarga.esActiva: Boolean
    get() =
        this in
            setOf(
                EstadoCarga.PENDING,
                EstadoCarga.PREPARED,
                EstadoCarga.ASSIGNED,
                EstadoCarga.IN_TRANSIT,
            )

/** Registro del historial de estados de una carga. */
data class EventoCarga(
    val estado: EstadoCarga,
    val fechaEpochSegundos: Long,
    val detalle: String,
)

/** Carga logistica: agrupa pedidos aprobados y asigna vehiculo y conductor. */
data class Carga(
    val id: String,
    val pedidoIds: List<String>,
    val vehiculoId: String?,
    val conductorId: String?,
    val estado: EstadoCarga,
    val creadaEnEpochSegundos: Long,
    val historial: List<EventoCarga> = emptyList(),
)
