package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Rol
import javax.inject.Inject

/** Caso de uso: obtener los roles disponibles del sistema. */
class ObtenerRolesUseCase
    @Inject
    constructor() {
        operator fun invoke(): List<Rol> = Rol.entries
    }
