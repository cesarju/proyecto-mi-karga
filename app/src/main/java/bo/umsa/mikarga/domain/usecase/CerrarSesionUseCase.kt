package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.repository.AuthRepository
import javax.inject.Inject

/** Cierra la sesion y limpia tokens y datos locales. */
class CerrarSesionUseCase
    @Inject
    constructor(
        private val repositorio: AuthRepository,
    ) {
        suspend operator fun invoke() = repositorio.cerrarSesion()
    }
