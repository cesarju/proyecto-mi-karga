package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.repository.UserRepository
import javax.inject.Inject

/** Lista todos los usuarios (solo admin). */
class ListarUsuariosUseCase
    @Inject
    constructor(
        private val repositorio: UserRepository,
    ) {
        suspend operator fun invoke(): List<Usuario> = repositorio.listarUsuarios()
    }
