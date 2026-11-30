package bo.umsa.mikarga.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModoTemaTest {
    @Test
    fun `sistema sigue al sistema, claro y oscuro son fijos`() {
        assertTrue(ModoTema.SISTEMA.esOscuro(sistemaOscuro = true))
        assertFalse(ModoTema.SISTEMA.esOscuro(sistemaOscuro = false))
        assertFalse(ModoTema.CLARO.esOscuro(sistemaOscuro = true))
        assertTrue(ModoTema.OSCURO.esOscuro(sistemaOscuro = false))
    }

    @Test
    fun `alternar invierte el tema efectivo`() {
        assertEquals(ModoTema.OSCURO, ModoTema.CLARO.alternar(sistemaOscuro = false))
        assertEquals(ModoTema.CLARO, ModoTema.OSCURO.alternar(sistemaOscuro = false))
        assertEquals(ModoTema.CLARO, ModoTema.SISTEMA.alternar(sistemaOscuro = true))
        assertEquals(ModoTema.OSCURO, ModoTema.SISTEMA.alternar(sistemaOscuro = false))
    }

    @Test
    fun `nombre desconocido o nulo vuelve a sistema`() {
        assertEquals(ModoTema.SISTEMA, ModoTema.desdeNombre(null))
        assertEquals(ModoTema.SISTEMA, ModoTema.desdeNombre("otro"))
        assertEquals(ModoTema.OSCURO, ModoTema.desdeNombre("OSCURO"))
    }
}
