package bo.umsa.mikarga.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class InicialesTest {
    @Test
    fun `toma la inicial de las dos primeras palabras en mayusculas`() {
        assertEquals("CM", iniciales("carlos mamani quispe"))
    }

    @Test
    fun `un solo nombre da una inicial`() {
        assertEquals("A", iniciales("Administrador"))
    }

    @Test
    fun `ignora espacios sobrantes`() {
        assertEquals("AB", iniciales("  ana   bautista "))
    }

    @Test
    fun `texto vacio da cadena vacia`() {
        assertEquals("", iniciales("   "))
    }
}
