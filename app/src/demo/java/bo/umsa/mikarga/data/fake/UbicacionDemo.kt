package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.service.UbicacionDispositivo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject
import javax.inject.Singleton

/** El demo no lee el GPS: el ViewModel mueve el vehiculo con el simulador. */
@Singleton
class UbicacionDemo
    @Inject
    constructor() : UbicacionDispositivo {
        override val esReal: Boolean = false

        override fun observar(): Flow<Coordenada> = emptyFlow()

        override suspend fun ultimaConocida(): Coordenada? = null
    }
