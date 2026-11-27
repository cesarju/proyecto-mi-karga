package bo.umsa.mikarga

import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.Usuario

/** Datos de prueba compartidos por las pruebas unitarias. */
object Fixtures {
    const val TIENDA_ID = "10000000-0000-4000-8000-000000000001"

    val admin =
        Usuario(
            id = "uid_admin_001",
            nombre = "Administrador MiKarga",
            username = "admin",
            email = "admin@mikarga.bo",
            rol = Rol.ADMIN,
        )

    val driver =
        Usuario(
            id = "uid_driver_001",
            nombre = "Juan Quispe",
            username = "jquispe",
            email = "juan.quispe@mikarga.bo",
            rol = Rol.DRIVER,
        )

    val store =
        Usuario(
            id = "uid_store_001",
            nombre = "Responsable Sopocachi",
            username = "tienda_sopocachi",
            email = "sopocachi@mikarga.bo",
            rol = Rol.STORE,
            storeId = TIENDA_ID,
        )

    val tienda = Tienda(id = TIENDA_ID, nombre = "Sucursal Sopocachi")

    fun sesion(usuario: Usuario = admin): Sesion =
        Sesion(
            uid = usuario.id,
            idToken = "id-token",
            refreshToken = "refresh-token",
            expiraEnEpochSegundos = 4_000_000_000L,
            usuario = usuario,
        )
}
