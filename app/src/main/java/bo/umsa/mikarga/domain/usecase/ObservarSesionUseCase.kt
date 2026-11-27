package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.repository.AuthRepository
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Observa la sesion activa para reaccionar a logins y cierres forzados. */
class ObservarSesionUseCase
    @Inject
    constructor(
        private val repositorio: AuthRepository,
    ) {
        operator fun invoke(): StateFlow<Sesion?> = repositorio.sesion
    }
