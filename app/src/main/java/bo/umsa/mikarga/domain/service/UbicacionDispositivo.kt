package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.Coordenada
import kotlinx.coroutines.flow.Flow

/** Fuente de ubicacion para el marcador local del conductor. */
interface UbicacionDispositivo {
    /** true cuando la posicion viene del GPS real; false en el simulador demo. */
    val esReal: Boolean

    /** Lecturas consecutive del dispositivo mientras el recorrido esta activo. */
    fun observar(): Flow<Coordenada>

    /** Ultima posicion conocida, usada antes de la primera lectura. */
    suspend fun ultimaConocida(): Coordenada?
}
