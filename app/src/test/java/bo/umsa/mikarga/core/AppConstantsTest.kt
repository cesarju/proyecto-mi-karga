package bo.umsa.mikarga.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pruebas unitarias de las constantes globales. */
class AppConstantsTest {
    @Test
    fun `los intervalos de sincronizacion son los definidos en AGENTS`() {
        assertEquals(15L, AppConstants.SYNC_INTERVAL_MINUTES)
        assertEquals(30L, AppConstants.GPS_INTERVAL_SECONDS)
        assertEquals(300.0, AppConstants.ROUTE_DEVIATION_METERS, 0.0)
    }
}
