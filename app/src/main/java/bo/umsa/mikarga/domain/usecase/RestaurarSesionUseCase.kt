package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.repository.AuthRepository
import javax.inject.Inject

/** Restaura la sesion persistida al iniciar la aplicacion. */
class RestaurarSesionUseCase
    @Inject
    constructor(
        private val repositorio: AuthRepository,
    ) {
        suspend operator fun invoke(): Sesion? = repositorio.restaurarSesion()
    }
