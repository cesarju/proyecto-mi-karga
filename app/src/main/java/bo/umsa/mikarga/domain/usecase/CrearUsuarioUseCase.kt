package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.validation.ValidadorUsuario
import javax.inject.Inject

/** Valida y crea un usuario (cuenta Firebase + perfil Supabase). */
class CrearUsuarioUseCase
    @Inject
    constructor(
        private val repositorio: UserRepository,
    ) {
        suspend operator fun invoke(datos: NuevoUsuario): Usuario {
            val solicitud =
                datos.copy(
                    nombre = ValidadorUsuario.validarNombre(datos.nombre),
                    username = ValidadorUsuario.validarUsername(datos.username),
                    email = ValidadorUsuario.validarEmail(datos.email),
                    contrasena = ValidadorUsuario.validarContrasena(datos.contrasena),
                    storeId = ValidadorUsuario.validarStore(datos.rol, datos.storeId),
                )
            return repositorio.crearUsuario(solicitud)
        }
    }
