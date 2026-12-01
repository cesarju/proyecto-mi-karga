package bo.umsa.mikarga.ui.screens.entregas

import bo.umsa.mikarga.domain.model.ResultadoEntrega
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntregaUiTest {
    @Test
    fun `no se puede confirmar sin resultado`() {
        assertFalse(EntregaUiState(nombreReceptor = "Ana").puedeConfirmar)
    }

    @Test
    fun `no se puede confirmar sin nombre del receptor`() {
        assertFalse(EntregaUiState(resultado = ResultadoEntrega.COMPLETA, nombreReceptor = "   ").puedeConfirmar)
    }

    @Test
    fun `se puede confirmar con resultado y receptor`() {
        assertTrue(EntregaUiState(resultado = ResultadoEntrega.PARCIAL, nombreReceptor = "Ana").puedeConfirmar)
    }

    @Test
    fun `no se confirma de nuevo mientras guarda`() {
        val estado = EntregaUiState(resultado = ResultadoEntrega.COMPLETA, nombreReceptor = "Ana", guardando = true)
        assertFalse(estado.puedeConfirmar)
    }

    @Test
    fun `la cantidad entregada nunca baja de cero ni supera lo esperado`() {
        assertEquals(0, ajustarEntregada(actual = 0, delta = -1, esperada = 10))
        assertEquals(10, ajustarEntregada(actual = 10, delta = 1, esperada = 10))
        assertEquals(5, ajustarEntregada(actual = 4, delta = 1, esperada = 10))
        assertEquals(3, ajustarEntregada(actual = 4, delta = -1, esperada = 10))
    }
}
