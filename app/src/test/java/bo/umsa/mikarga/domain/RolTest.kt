package bo.umsa.mikarga.domain

import bo.umsa.mikarga.domain.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pruebas unitarias del modelo de roles. */
class RolTest {
    @Test
    fun `existen los cuatro roles del sistema`() {
        assertEquals(4, Rol.entries.size)
        assertEquals(listOf("admin", "logistics", "driver", "store"), Rol.entries.map { it.codigo })
    }

    @Test
    fun `convierte un codigo valido a rol`() {
        assertEquals(Rol.ADMIN, Rol.desdeCodigo("admin"))
        assertEquals(Rol.LOGISTICS, Rol.desdeCodigo("logistics"))
        assertEquals(Rol.DRIVER, Rol.desdeCodigo("driver"))
        assertEquals(Rol.STORE, Rol.desdeCodigo("store"))
    }

    @Test
    fun `devuelve null para un codigo desconocido`() {
        assertNull(Rol.desdeCodigo("supervisor"))
        assertNull(Rol.desdeCodigo(""))
    }
}
