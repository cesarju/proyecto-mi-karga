package bo.umsa.mikarga.domain.validation

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Rol

/** Validaciones compartidas entre casos de uso de autenticacion y usuarios. */
object ValidadorUsuario {
    private val PATRON_USERNAME = Regex("^[a-zA-Z0-9._-]{3,32}$")
    private val PATRON_EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun validarNombre(nombre: String): String {
        val limpio = nombre.trim()
        if (limpio.isEmpty()) {
            throw ErrorDominio(CodigoError.VALIDACION, "El nombre es obligatorio.")
        }
        if (limpio.length > 120) {
            throw ErrorDominio(CodigoError.VALIDACION, "El nombre no puede superar 120 caracteres.")
        }
        return limpio
    }

    fun validarUsername(username: String): String {
        val limpio = username.trim().lowercase()
        if (!PATRON_USERNAME.matches(limpio)) {
            throw ErrorDominio(
                CodigoError.VALIDACION,
                "El usuario debe tener entre 3 y 32 caracteres (letras, numeros, punto, guion o guion bajo).",
            )
        }
        return limpio
    }

    fun validarEmail(email: String): String {
        val limpio = email.trim().lowercase()
        if (limpio.length > 254 || !PATRON_EMAIL.matches(limpio)) {
            throw ErrorDominio(CodigoError.VALIDACION, "El correo no es valido.")
        }
        return limpio
    }

    fun validarContrasena(contrasena: String): String {
        if (contrasena.length < 8 || contrasena.length > 128) {
            throw ErrorDominio(
                CodigoError.VALIDACION,
                "La contrasena debe tener entre 8 y 128 caracteres.",
            )
        }
        return contrasena
    }

    /** Solo el rol store requiere tienda; los demas roles la dejan en null. */
    fun validarStore(
        rol: Rol,
        storeId: String?,
    ): String? {
        if (rol != Rol.STORE) {
            return null
        }
        val limpio = storeId?.trim().orEmpty()
        if (limpio.isEmpty()) {
            throw ErrorDominio(CodigoError.VALIDACION, "Selecciona la tienda para el rol store.")
        }
        return limpio
    }
}
