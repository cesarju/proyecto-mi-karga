package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.data.auth.FirebaseAuthDataSource
import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.auth.SessionTokenProvider
import bo.umsa.mikarga.data.local.MiKargaDatabase
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.dto.ResolveUsernameRequest
import bo.umsa.mikarga.data.remote.dto.UsuarioDto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Implementacion de autenticacion: Firebase + perfil Supabase + sesion local. */
@Singleton
class AuthRepositoryImpl
    @Inject
    constructor(
        private val firebase: FirebaseAuthDataSource,
        private val api: MiKargaApi,
        private val store: SessionStore,
        private val tokenProvider: SessionTokenProvider,
        private val baseDatos: MiKargaDatabase,
    ) : AuthRepository {
        override val sesion: StateFlow<Sesion?> = store.sesion

        override suspend fun iniciarSesion(
            identificador: String,
            contrasena: String,
        ): Sesion {
            val email = if (identificador.contains("@")) identificador.trim().lowercase() else resolverEmail(identificador.trim())
            val firebaseSesion = firebase.iniciarSesion(email, contrasena)
            val usuario = cargarPerfil(firebaseSesion.uid, firebaseSesion.idToken)

            if (!usuario.activo) {
                throw ErrorDominio(
                    CodigoError.USUARIO_INACTIVO,
                    "Tu cuenta esta inactiva. Contacta al administrador.",
                )
            }

            val sesion =
                Sesion(
                    uid = firebaseSesion.uid,
                    idToken = firebaseSesion.idToken,
                    refreshToken = firebaseSesion.refreshToken,
                    expiraEnEpochSegundos = firebaseSesion.expiraEnEpochSegundos,
                    usuario = usuario,
                )
            store.guardar(sesion)
            return sesion
        }

        @Suppress("ReturnCount") // Salidas anticipadas: sin sesion, token vencido, offline e inactivo.
        override suspend fun restaurarSesion(): Sesion? {
            val guardada = store.leer() ?: return null
            // Un usuario desactivado no puede reanudar la sesion ni siquiera offline.
            if (!guardada.usuario.activo) {
                store.limpiar()
                throw ErrorDominio(
                    CodigoError.USUARIO_INACTIVO,
                    "Tu cuenta esta inactiva. Contacta al administrador.",
                )
            }
            var token = guardada.idToken

            if (!guardada.tokenVigente(ahoraEpochSegundos())) {
                token = tokenProvider.refrescarSesion()?.idToken ?: return null
            }

            val usuario =
                try {
                    cargarPerfilConReintento(guardada.uid, token).let { (perfil, tokenValido) ->
                        token = tokenValido
                        perfil
                    }
                } catch (e: ErrorDominio) {
                    if (e.codigo == CodigoError.RED) {
                        // Modo offline: se conserva la sesion guardada.
                        Timber.w(e, "No se pudo validar el perfil; se usa la sesion local")
                        val offline = guardada.copy(idToken = token)
                        store.guardar(offline)
                        return offline
                    }
                    store.limpiar()
                    if (e.codigo == CodigoError.USUARIO_INACTIVO) {
                        throw e
                    }
                    return null
                }

            if (!usuario.activo) {
                store.limpiar()
                throw ErrorDominio(
                    CodigoError.USUARIO_INACTIVO,
                    "Tu cuenta esta inactiva. Contacta al administrador.",
                )
            }

            val actualizada = guardada.copy(idToken = token, usuario = usuario)
            store.guardar(actualizada)
            return actualizada
        }

        override suspend fun cerrarSesion() {
            store.limpiar()
            withContext(Dispatchers.IO) {
                baseDatos.clearAllTables()
            }
        }

        override suspend fun enviarRecuperacion(email: String) {
            firebase.enviarRecuperacion(email)
        }

        @Suppress("ThrowsCount") // Distingue 404, error HTTP y error de red.
        private suspend fun resolverEmail(username: String): String {
            val respuesta =
                try {
                    api.resolverUsuario(ResolveUsernameRequest(username = username))
                } catch (e: HttpException) {
                    if (e.code() == 404) {
                        throw ErrorDominio(
                            CodigoError.NO_ENCONTRADO,
                            "No existe una cuenta con ese nombre de usuario.",
                            e,
                        )
                    }
                    throw ErrorDominio(
                        CodigoError.SERVIDOR,
                        "No se pudo verificar el usuario. Intenta nuevamente.",
                        e,
                    )
                } catch (e: IOException) {
                    throw ErrorDominio(CodigoError.RED, "Sin conexion. Revisa tu red e intenta nuevamente.", e)
                }

            if (respuesta.email.isBlank()) {
                throw ErrorDominio(
                    CodigoError.NO_ENCONTRADO,
                    "No existe una cuenta con ese nombre de usuario.",
                )
            }
            return respuesta.email.trim().lowercase()
        }

        private suspend fun cargarPerfilConReintento(
            uid: String,
            token: String,
        ): Pair<Usuario, String> =
            try {
                cargarPerfil(uid, token) to token
            } catch (e: ErrorDominio) {
                if (e.codigo != CodigoError.SESION_EXPIRADA) {
                    throw e
                }
                val nuevo = tokenProvider.refrescarSesion() ?: throw e
                cargarPerfil(uid, nuevo.idToken) to nuevo.idToken
            }

        @Suppress("ThrowsCount") // Distingue sesion expirada, permisos, error HTTP, red y perfil ausente.
        private suspend fun cargarPerfil(
            uid: String,
            token: String,
        ): Usuario {
            val perfiles: List<UsuarioDto> =
                try {
                    api.obtenerUsuario(
                        authorization = "Bearer $token",
                        id = "eq.$uid",
                        select = AppConstants.PERFIL_SELECT,
                    )
                } catch (e: HttpException) {
                    throw when (e.code()) {
                        401 -> ErrorDominio(CodigoError.SESION_EXPIRADA, "Tu sesion expiro.", e)
                        403 -> ErrorDominio(CodigoError.SIN_PERMISO, "No tienes acceso a este perfil.", e)
                        else -> ErrorDominio(CodigoError.SERVIDOR, "No se pudo cargar tu perfil.", e)
                    }
                } catch (e: IOException) {
                    throw ErrorDominio(CodigoError.RED, "Sin conexion. Revisa tu red e intenta nuevamente.", e)
                }

            return perfiles.firstOrNull()?.aDominio()
                ?: throw ErrorDominio(
                    CodigoError.PERFIL_NO_ENCONTRADO,
                    "No se encontro tu perfil en MiKarga. Contacta al administrador.",
                )
        }

        private fun ahoraEpochSegundos(): Long = System.currentTimeMillis() / 1000
    }
