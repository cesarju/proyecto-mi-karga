package bo.umsa.mikarga.domain.model

/** Codigos de error de dominio que la UI traduce a mensajes. */
enum class CodigoError {
    VALIDACION,
    NO_ENCONTRADO,
    CREDENCIALES,
    USUARIO_INACTIVO,
    PERFIL_NO_ENCONTRADO,
    SIN_PERMISO,
    RED,
    SERVIDOR,
    SESION_EXPIRADA,
}

/**
 * Error controlado de la capa de dominio. El mensaje ya esta en espanol y es
 * apto para mostrarse al usuario.
 */
class ErrorDominio(
    val codigo: CodigoError,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
