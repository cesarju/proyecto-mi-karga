package bo.umsa.mikarga.data.sync

import android.content.Context
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

/** El worker reintenta con backoff y solo falla tras agotar los intentos. */
@OptIn(ExperimentalCoroutinesApi::class)
class EntregaSyncWorkerTest {
    private val sincronizador = mockk<SincronizadorEntregas>(relaxed = true)
    private val parametros = mockk<WorkerParameters>(relaxed = true)

    private fun worker(intentos: Int): EntregaSyncWorker {
        every { parametros.runAttemptCount } returns intentos
        return EntregaSyncWorker(mockk<Context>(relaxed = true), parametros, sincronizador)
    }

    @Test
    fun `una sincronizacion correcta termina en exito`() =
        runTest {
            coEvery { sincronizador.sincronizar() } returns 3

            assertTrue(worker(0).doWork() is Result.Success)

            coVerify { sincronizador.sincronizar() }
        }

    @Test
    fun `un error de red programa un reintento`() =
        runTest {
            coEvery { sincronizador.sincronizar() } throws IllegalStateException("sin conexion")

            assertTrue(worker(0).doWork() is Result.Retry)
        }

    @Test
    fun `tras el maximo de intentos el trabajo falla`() =
        runTest {
            coEvery { sincronizador.sincronizar() } throws IllegalStateException("sin conexion")

            assertTrue(worker(SincronizadorEntregas.MAX_REINTENTOS).doWork() is Result.Failure)
        }
}
