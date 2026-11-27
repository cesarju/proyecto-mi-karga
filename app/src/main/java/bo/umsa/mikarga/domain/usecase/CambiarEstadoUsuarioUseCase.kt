package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.repository.UserRepository
import javax.inject.Inject

/** Activa o desactiva un usuario (Firebase + Supabase). */
class CambiarEstadoUsuarioUseCase
    @Inject
    constructor(
        private val repositorio: UserRepository,
    ) {
        suspend operator fun invoke(
            userId: String,
            activo: Boolean,
        ): Usuario {
            if (userId.isBlank()) {
                throw ErrorDominio(CodigoError.VALIDACION, "El usuario no es valido.")
            }
            return repositorio.cambiarEstado(userId, activo)
        }
    }
