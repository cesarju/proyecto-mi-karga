package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.EditarUsuario
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.validation.ValidadorUsuario
import javax.inject.Inject

/** Valida y actualiza los datos de un usuario existente. */
class ActualizarUsuarioUseCase
    @Inject
    constructor(
        private val repositorio: UserRepository,
    ) {
        suspend operator fun invoke(datos: EditarUsuario): Usuario {
            if (datos.userId.isBlank()) {
                throw ErrorDominio(CodigoError.VALIDACION, "El usuario no es valido.")
            }
            val solicitud =
                datos.copy(
                    nombre = ValidadorUsuario.validarNombre(datos.nombre),
                    username = ValidadorUsuario.validarUsername(datos.username),
                    email = ValidadorUsuario.validarEmail(datos.email),
                    storeId = ValidadorUsuario.validarStore(datos.rol, datos.storeId),
                )
            return repositorio.actualizarUsuario(solicitud)
        }
    }
