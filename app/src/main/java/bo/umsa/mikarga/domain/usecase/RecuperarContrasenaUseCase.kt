package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.validation.ValidadorUsuario
import javax.inject.Inject

/** Envia el correo de recuperacion de contrasena de Firebase. */
class RecuperarContrasenaUseCase
    @Inject
    constructor(
        private val repositorio: AuthRepository,
    ) {
        suspend operator fun invoke(email: String) {
            val correo = ValidadorUsuario.validarEmail(email)
            repositorio.enviarRecuperacion(correo)
        }
    }
