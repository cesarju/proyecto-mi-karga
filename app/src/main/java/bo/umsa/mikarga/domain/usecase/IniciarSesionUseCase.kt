package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.validation.ValidadorUsuario
import javax.inject.Inject

/** Valida las credenciales y delega el login al repositorio. */
class IniciarSesionUseCase
    @Inject
    constructor(
        private val repositorio: AuthRepository,
    ) {
        suspend operator fun invoke(
            identificador: String,
            contrasena: String,
        ): Sesion {
            val limpio = identificador.trim()
            validarIdentificador(limpio)
            validarContrasena(contrasena)
            return repositorio.iniciarSesion(limpio, contrasena)
        }

        private fun validarIdentificador(limpio: String) {
            if (limpio.isEmpty()) {
                throw ErrorDominio(CodigoError.VALIDACION, "Ingresa tu correo o nombre de usuario.")
            }
            if (limpio.contains("@")) {
                ValidadorUsuario.validarEmail(limpio)
            } else if (!NOMBRE_USUARIO_VALIDO.matches(limpio)) {
                throw ErrorDominio(
                    CodigoError.VALIDACION,
                    "El nombre de usuario debe tener entre 3 y 32 caracteres.",
                )
            }
        }

        private fun validarContrasena(contrasena: String) {
            if (contrasena.length < LONGITUD_MINIMA_CONTRASENA) {
                throw ErrorDominio(
                    CodigoError.VALIDACION,
                    "La contrasena debe tener al menos 6 caracteres.",
                )
            }
        }

        private companion object {
            val NOMBRE_USUARIO_VALIDO = Regex("^[a-zA-Z0-9._-]{3,32}$")
            const val LONGITUD_MINIMA_CONTRASENA = 6
        }
    }
