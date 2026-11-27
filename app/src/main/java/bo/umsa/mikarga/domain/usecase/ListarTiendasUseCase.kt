package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.repository.UserRepository
import javax.inject.Inject

/** Lista las tiendas disponibles para asignar a usuarios store. */
class ListarTiendasUseCase
    @Inject
    constructor(
        private val repositorio: UserRepository,
    ) {
        suspend operator fun invoke(): List<Tienda> = repositorio.listarTiendas()
    }
