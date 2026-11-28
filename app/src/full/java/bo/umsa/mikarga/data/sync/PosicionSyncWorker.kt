package bo.umsa.mikarga.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Worker con reintentos de espera creciente; WorkManager aplica el backoff. */
@HiltWorker
class PosicionSyncWorker
    @AssistedInject
    constructor(
        @Assisted contexto: Context,
        @Assisted parametros: WorkerParameters,
        private val sincronizador: SincronizadorPosiciones,
    ) : CoroutineWorker(contexto, parametros) {
        override suspend fun doWork(): Result =
            try {
                sincronizador.sincronizar()
                Result.success()
            } catch (e: Exception) {
                if (runAttemptCount < SincronizadorPosiciones.MAX_REINTENTOS) Result.retry() else Result.failure()
            }
    }
