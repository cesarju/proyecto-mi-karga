package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
import javax.inject.Inject
import javax.inject.Singleton

/** Demo: no hay red ni cola real; el simulador mantiene el contador. */
@Singleton
class SincronizadorPosicionesDemo
    @Inject
    constructor() : SincronizadorPosiciones {
        override fun programar() = Unit

        override suspend fun sincronizar(): Int = 0
    }
