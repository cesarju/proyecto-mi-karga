package bo.umsa.mikarga.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Reintenta con backoff hasta que la cola B4 quede vacia. */
@HiltWorker
class EntregaSyncWorker
    @AssistedInject
    constructor(
        @Assisted contexto: Context,
        @Assisted parametros: WorkerParameters,
        private val sincronizador: SincronizadorEntregas,
    ) : CoroutineWorker(contexto, parametros) {
        override suspend fun doWork(): Result =
            try {
                sincronizador.sincronizar()
                Result.success()
            } catch (e: Exception) {
                if (runAttemptCount < SincronizadorEntregas.MAX_REINTENTOS) Result.retry() else Result.failure()
            }
    }
