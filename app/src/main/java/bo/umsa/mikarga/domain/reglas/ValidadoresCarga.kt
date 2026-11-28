package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.esActiva
import kotlin.math.round

/** Valida que el peso de la carga no supere la capacidad del vehiculo. */
object ValidarCapacidad {
    fun ejecutar(
        pesoKg: Double,
        capacidadKg: Double,
    ) {
        if (pesoKg > capacidadKg) {
            throw ErrorDominio(
                CodigoError.VALIDACION,
                "La carga supera la capacidad del vehiculo: " +
                    "${pesoKg.formatear()} kg > ${capacidadKg.formatear()} kg.",
            )
        }
    }
}

/**
 * Evita que un vehiculo o conductor figure en dos cargas activas al mismo
 * tiempo. La carga que se esta editando se excluye por id.
 */
object ValidarDobleAsignacion {
    fun ejecutar(
        cargas: List<Carga>,
        vehiculoId: String,
        conductorId: String,
        cargaIdExcluida: String? = null,
    ) {
        val activas = cargas.filter { it.estado.esActiva && it.id != cargaIdExcluida }
        val porVehiculo = activas.firstOrNull { it.vehiculoId == vehiculoId }
        if (porVehiculo != null) {
            throw ErrorDominio(
                CodigoError.VALIDACION,
                "El vehiculo ya tiene la carga activa ${porVehiculo.id}.",
            )
        }
        val porConductor = activas.firstOrNull { it.conductorId == conductorId }
        if (porConductor != null) {
            throw ErrorDominio(
                CodigoError.VALIDACION,
                "El conductor ya tiene la carga activa ${porConductor.id}.",
            )
        }
    }
}

private fun Double.formatear(): String =
    if (this % UNO == 0.0) {
        round(this).toLong().toString()
    } else {
        "%.2f".format(this)
    }

private const val UNO = 1.0
