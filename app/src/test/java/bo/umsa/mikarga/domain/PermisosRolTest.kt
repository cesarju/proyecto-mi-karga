package bo.umsa.mikarga.domain

import bo.umsa.mikarga.domain.model.PermisosRol
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.SeccionMenu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermisosRolTest {
    @Test
    fun `solo el admin puede gestionar usuarios`() {
        assertTrue(PermisosRol.puedeGestionarUsuarios(Rol.ADMIN))
        assertFalse(PermisosRol.puedeGestionarUsuarios(Rol.LOGISTICS))
        assertFalse(PermisosRol.puedeGestionarUsuarios(Rol.DRIVER))
        assertFalse(PermisosRol.puedeGestionarUsuarios(Rol.STORE))
    }

    @Test
    fun `solo el admin ve la seccion de usuarios`() {
        assertTrue(PermisosRol.secciones(Rol.ADMIN).contains(SeccionMenu.USUARIOS))
        assertFalse(PermisosRol.secciones(Rol.LOGISTICS).contains(SeccionMenu.USUARIOS))
        assertFalse(PermisosRol.secciones(Rol.DRIVER).contains(SeccionMenu.USUARIOS))
        assertFalse(PermisosRol.secciones(Rol.STORE).contains(SeccionMenu.USUARIOS))
    }

    @Test
    fun `logistics ve la operacion logistica pero no secciones de conductor`() {
        val secciones = PermisosRol.secciones(Rol.LOGISTICS)

        assertTrue(secciones.containsAll(listOf(SeccionMenu.PEDIDOS, SeccionMenu.CARGAS, SeccionMenu.RUTAS)))
        assertFalse(secciones.contains(SeccionMenu.MI_CARGA))
        assertFalse(secciones.contains(SeccionMenu.MI_RUTA))
    }

    @Test
    fun `supervision es visible solo para logistica y administrador`() {
        assertTrue(PermisosRol.tieneSeccion(Rol.ADMIN, SeccionMenu.SUPERVISION))
        assertTrue(PermisosRol.tieneSeccion(Rol.LOGISTICS, SeccionMenu.SUPERVISION))
        assertFalse(PermisosRol.tieneSeccion(Rol.DRIVER, SeccionMenu.SUPERVISION))
        assertFalse(PermisosRol.tieneSeccion(Rol.STORE, SeccionMenu.SUPERVISION))
    }

    @Test
    fun `driver ve solo su operacion`() {
        val secciones = PermisosRol.secciones(Rol.DRIVER)

        assertEquals(
            listOf(
                SeccionMenu.INICIO,
                SeccionMenu.MI_CARGA,
                SeccionMenu.MI_RUTA,
                SeccionMenu.PARADAS,
                SeccionMenu.MIS_PEDIDOS,
                SeccionMenu.ENTREGAS,
                SeccionMenu.INCIDENCIAS,
                SeccionMenu.MIS_ENTREGAS,
                SeccionMenu.NOTIFICACIONES,
            ),
            secciones,
        )
    }

    @Test
    fun `store ve solo inicio, pedidos y entregas propias`() {
        assertEquals(
            listOf(
                SeccionMenu.INICIO,
                SeccionMenu.MIS_PEDIDOS,
                SeccionMenu.MIS_ENTREGAS,
                SeccionMenu.NOTIFICACIONES,
            ),
            PermisosRol.secciones(Rol.STORE),
        )
    }

    @Test
    fun `todas las secciones son unicas y empiezan por inicio`() {
        Rol.entries.forEach { rol ->
            val secciones = PermisosRol.secciones(rol)
            assertEquals(secciones.distinct(), secciones)
            assertEquals(SeccionMenu.INICIO, secciones.first())
        }
    }

    @Test
    fun `la barra inferior tiene 4 destinos que el rol realmente puede ver y empieza en inicio`() {
        Rol.entries.forEach { rol ->
            val inferiores = PermisosRol.seccionesInferiores(rol)

            assertEquals(4, inferiores.size)
            assertEquals(SeccionMenu.INICIO, inferiores.first())
            assertEquals(inferiores.distinct(), inferiores)
            assertTrue(PermisosRol.secciones(rol).containsAll(inferiores))
        }
    }

    @Test
    fun `mas contiene el resto de secciones sin repetir las de la barra`() {
        Rol.entries.forEach { rol ->
            val inferiores = PermisosRol.seccionesInferiores(rol)
            val mas = PermisosRol.seccionesMas(rol)

            assertTrue(mas.none { it in inferiores })
            assertEquals(PermisosRol.secciones(rol).toSet(), (inferiores + mas).toSet())
        }
    }

    @Test
    fun `el conductor lleva su carga y su ruta en la barra y la tienda no tiene secciones extra`() {
        assertEquals(
            listOf(SeccionMenu.INICIO, SeccionMenu.MI_CARGA, SeccionMenu.MI_RUTA, SeccionMenu.INCIDENCIAS),
            PermisosRol.seccionesInferiores(Rol.DRIVER),
        )
        assertTrue(PermisosRol.seccionesMas(Rol.STORE).isEmpty())
        assertTrue(SeccionMenu.USUARIOS in PermisosRol.seccionesMas(Rol.ADMIN))
        assertFalse(SeccionMenu.USUARIOS in PermisosRol.seccionesMas(Rol.LOGISTICS))
    }
}
