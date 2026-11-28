package bo.umsa.mikarga.domain.service

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import javax.inject.Inject
import javax.inject.Singleton

/** Fuente de ticks para avanzar simulaciones. Se puede desactivar en pruebas. */
interface TemporizadorSimulacion {
    fun ticks(intervaloMs: () -> Long): Flow<Unit>
}

/** Temporizador real: emite un tick cada intervalo mientras la coroutine este activa. */
@Singleton
class TemporizadorCorrutinas
    @Inject
    constructor() : TemporizadorSimulacion {
        override fun ticks(intervaloMs: () -> Long): Flow<Unit> =
            flow {
                while (currentCoroutineContext().isActive) {
                    delay(intervaloMs().coerceAtLeast(1L))
                    emit(Unit)
                }
            }
    }
