package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.data.remote.dto.ApiErrorDto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

/** Traduccion comun de errores HTTP de PostgREST y Edge Functions. */
internal object SupabaseErrores {
    fun mapear(
        e: HttpException,
        json: Json,
    ): ErrorDominio {
        val mensaje = mensajeServidor(e, json)
        return when (e.code()) {
            401 -> ErrorDominio(CodigoError.SESION_EXPIRADA, "Tu sesion expiro. Inicia sesion nuevamente.", e)
            403 -> ErrorDominio(CodigoError.SIN_PERMISO, mensaje ?: "No tienes permisos para esta accion.", e)
            404 -> ErrorDominio(CodigoError.NO_ENCONTRADO, mensaje ?: "No se encontro el recurso.", e)
            400, 409, 422 -> ErrorDominio(CodigoError.VALIDACION, mensaje ?: "Revisa los datos ingresados.", e)
            else -> ErrorDominio(CodigoError.SERVIDOR, mensaje ?: "Ocurrio un error en el servidor.", e)
        }
    }

    fun sinConexion(e: Exception): ErrorDominio =
        ErrorDominio(CodigoError.RED, "Sin conexion. Los datos disponibles son los guardados en el dispositivo.", e)

    fun respuestaInvalida(e: Exception): ErrorDominio =
        ErrorDominio(CodigoError.SERVIDOR, "El servidor devolvio una respuesta que no se pudo leer.", e)

    fun mensajeServidor(
        e: HttpException,
        json: Json,
    ): String? {
        val crudo =
            try {
                e.response()?.errorBody()?.string()
            } catch (_: IOException) {
                null
            } ?: return null
        return try {
            val dto = json.decodeFromString<ApiErrorDto>(crudo)
            dto.error?.message ?: dto.message
        } catch (_: SerializationException) {
            null
        }
    }
}
