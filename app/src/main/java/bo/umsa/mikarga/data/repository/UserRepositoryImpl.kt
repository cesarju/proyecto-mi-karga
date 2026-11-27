package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.dto.AdminUsersRequest
import bo.umsa.mikarga.data.remote.dto.ApiErrorDto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.EditarUsuario
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.repository.UserRepository
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Gestion de usuarios contra la Edge Function admin-users. */
@Singleton
class UserRepositoryImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val json: Json,
    ) : UserRepository {
        override suspend fun listarUsuarios(): List<Usuario> =
            ejecutar {
                api
                    .adminUsers(AdminUsersRequest(action = ACCION_LIST))
                    .users
                    .orEmpty()
                    .mapNotNull { it.aDominio() }
            }

        override suspend fun listarTiendas(): List<Tienda> =
            ejecutar {
                api.listarTiendas().map { it.aDominio() }
            }

        override suspend fun crearUsuario(solicitud: NuevoUsuario): Usuario =
            ejecutar {
                val respuesta =
                    api.adminUsers(
                        AdminUsersRequest(
                            action = ACCION_CREATE,
                            name = solicitud.nombre,
                            username = solicitud.username,
                            email = solicitud.email,
                            password = solicitud.contrasena,
                            role = solicitud.rol.codigo,
                            storeId = solicitud.storeId,
                        ),
                    )
                respuesta.user?.aDominio() ?: throw ErrorDominio(
                    CodigoError.SERVIDOR,
                    "El servidor no devolvio el usuario creado.",
                )
            }

        override suspend fun actualizarUsuario(solicitud: EditarUsuario): Usuario =
            ejecutar {
                val respuesta =
                    api.adminUsers(
                        AdminUsersRequest(
                            action = ACCION_UPDATE,
                            userId = solicitud.userId,
                            name = solicitud.nombre,
                            username = solicitud.username,
                            email = solicitud.email,
                            role = solicitud.rol.codigo,
                            storeId = solicitud.storeId,
                        ),
                    )
                respuesta.user?.aDominio() ?: throw ErrorDominio(
                    CodigoError.SERVIDOR,
                    "El servidor no devolvio el usuario actualizado.",
                )
            }

        override suspend fun cambiarEstado(
            userId: String,
            activo: Boolean,
        ): Usuario =
            ejecutar {
                val respuesta =
                    api.adminUsers(
                        AdminUsersRequest(
                            action = ACCION_SET_ACTIVE,
                            userId = userId,
                            active = activo,
                        ),
                    )
                respuesta.user?.aDominio() ?: throw ErrorDominio(
                    CodigoError.SERVIDOR,
                    "El servidor no devolvio el usuario actualizado.",
                )
            }

        private suspend fun <T> ejecutar(bloque: suspend () -> T): T =
            try {
                bloque()
            } catch (e: HttpException) {
                throw mapearHttp(e)
            } catch (e: IOException) {
                throw ErrorDominio(CodigoError.RED, "Sin conexion. Revisa tu red e intenta nuevamente.", e)
            }

        private fun mapearHttp(e: HttpException): ErrorDominio {
            val mensaje = leerMensaje(e)
            return when (e.code()) {
                401 -> ErrorDominio(CodigoError.SESION_EXPIRADA, "Tu sesion expiro. Inicia sesion nuevamente.", e)
                403 -> ErrorDominio(CodigoError.SIN_PERMISO, mensaje ?: "No tienes permisos para esta accion.", e)
                404 -> ErrorDominio(CodigoError.NO_ENCONTRADO, mensaje ?: "No se encontro el recurso.", e)
                409, 422 -> ErrorDominio(CodigoError.VALIDACION, mensaje ?: "Revisa los datos ingresados.", e)
                else -> ErrorDominio(CodigoError.SERVIDOR, mensaje ?: "Ocurrio un error en el servidor.", e)
            }
        }

        private fun leerMensaje(e: HttpException): String? {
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

        private companion object {
            const val ACCION_LIST = "list"
            const val ACCION_CREATE = "create"
            const val ACCION_UPDATE = "update"
            const val ACCION_SET_ACTIVE = "setActive"
        }
    }
