package bo.umsa.mikarga.ui.screens.cargas

import bo.umsa.mikarga.ui.components.TonoEstado
import org.junit.Assert.assertEquals
import org.junit.Test

class NivelOcupacionTest {
    @Test
    fun `sin capacidad es neutro`() {
        assertEquals(TonoEstado.NEUTRO, nivelOcupacion(100.0, 0.0))
    }

    @Test
    fun `hasta el 70 por ciento es holgado`() {
        assertEquals(TonoEstado.EXITO, nivelOcupacion(0.0, 1000.0))
        assertEquals(TonoEstado.EXITO, nivelOcupacion(700.0, 1000.0))
    }

    @Test
    fun `entre 70 y 90 por ciento avisa con advertencia`() {
        assertEquals(TonoEstado.ADVERTENCIA, nivelOcupacion(701.0, 1000.0))
        assertEquals(TonoEstado.ADVERTENCIA, nivelOcupacion(900.0, 1000.0))
    }

    @Test
    fun `sobre 90 por ciento es critico y sobre la capacidad es peligro`() {
        assertEquals(TonoEstado.ERROR, nivelOcupacion(901.0, 1000.0))
        assertEquals(TonoEstado.ERROR, nivelOcupacion(1000.0, 1000.0))
        assertEquals(TonoEstado.PELIGRO, nivelOcupacion(1001.0, 1000.0))
    }
}
