package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.repository.AuthRepository
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Login demo sin Firebase: cualquier contrasena no vacia es valida. Se elige
 * por username o correo usando los usuarios del flavor demo.
 */
@Singleton
class FakeAuthRepository
    @Inject
    constructor(
        private val sesionStore: SessionStore,
        private val usuarios: FakeUserRepository,
    ) : AuthRepository {
        override val sesion: StateFlow<Sesion?> = sesionStore.sesion

        override suspend fun iniciarSesion(
            identificador: String,
            contrasena: String,
        ): Sesion {
            if (contrasena.isBlank()) {
                throw ErrorDominio(CodigoError.CREDENCIALES, "Contrasena incorrecta.")
            }
            val buscado = identificador.trim().lowercase()
            val usuario =
                usuarios.listarUsuarios().firstOrNull {
                    it.username.equals(buscado, ignoreCase = true) ||
                        it.email.equals(buscado, ignoreCase = true)
                }
                    ?: throw ErrorDominio(CodigoError.CREDENCIALES, "Credenciales incorrectas.")
            if (!usuario.activo) {
                throw ErrorDominio(CodigoError.USUARIO_INACTIVO, "El usuario esta inactivo.")
            }
            val sesion =
                Sesion(
                    uid = usuario.id,
                    idToken = "demo-token-${usuario.id}",
                    refreshToken = "demo-refresh",
                    expiraEnEpochSegundos = ahora() + VIGENCIA_SEGUNDOS,
                    usuario = usuario,
                )
            sesionStore.guardar(sesion)
            return sesion
        }

        override suspend fun restaurarSesion(): Sesion? = sesionStore.leer()

        override suspend fun cerrarSesion() = sesionStore.limpiar()

        override suspend fun enviarRecuperacion(email: String) {
            if (email.isBlank()) {
                throw ErrorDominio(CodigoError.VALIDACION, "Escribe tu correo.")
            }
        }

        private fun ahora(): Long = System.currentTimeMillis() / MILISENGUNDOS

        private companion object {
            const val VIGENCIA_SEGUNDOS = 86_400L
            const val MILISENGUNDOS = 1000L
        }
    }
