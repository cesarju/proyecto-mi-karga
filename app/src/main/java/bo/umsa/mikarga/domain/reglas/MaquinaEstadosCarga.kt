package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga

/** Transiciones permitidas del ciclo de vida de una carga. */
object MaquinaEstadosCarga {
    private val transiciones: Map<EstadoCarga, Set<EstadoCarga>> =
        mapOf(
            EstadoCarga.PENDING to setOf(EstadoCarga.PREPARED, EstadoCarga.CANCELLED),
            EstadoCarga.PREPARED to setOf(EstadoCarga.ASSIGNED, EstadoCarga.CANCELLED),
            EstadoCarga.ASSIGNED to setOf(EstadoCarga.IN_TRANSIT, EstadoCarga.CANCELLED),
            EstadoCarga.IN_TRANSIT to setOf(EstadoCarga.COMPLETED, EstadoCarga.CANCELLED),
            EstadoCarga.COMPLETED to emptySet(),
            EstadoCarga.CANCELLED to emptySet(),
        )

    fun destinosPermitidos(desde: EstadoCarga): Set<EstadoCarga> = transiciones[desde].orEmpty()

    fun esTransicionValida(
        desde: EstadoCarga,
        hacia: EstadoCarga,
    ): Boolean = hacia in destinosPermitidos(desde)

    /** Lanza un error de dominio con un mensaje apto para la UI. */
    fun validar(
        desde: EstadoCarga,
        hacia: EstadoCarga,
    ) {
        if (!esTransicionValida(desde, hacia)) {
            throw ErrorDominio(
                CodigoError.VALIDACION,
                "Transicion de carga no permitida: ${desde.etiqueta} -> ${hacia.etiqueta}.",
            )
        }
    }
}
