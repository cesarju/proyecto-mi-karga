package bo.umsa.mikarga.domain.service

import org.junit.Assert.assertEquals
import org.junit.Test

/** El muestreo evita decodificar evidencias mas grandes que el limite permitido. */
class MuestreoImagenTest {
    @Test
    fun `una imagen grande se reduce a potencias de dos`() {
        assertEquals(4, MuestreoImagen.calcularInSampleSize(4_000, 3_000, 1_280))
        assertEquals(2, MuestreoImagen.calcularInSampleSize(2_000, 100, 1_280))
    }

    @Test
    fun `una imagen pequena no se remuestrea`() {
        assertEquals(1, MuestreoImagen.calcularInSampleSize(100, 100, 1_280))
        assertEquals(1, MuestreoImagen.calcularInSampleSize(1_280, 720, 1_280))
    }
}
