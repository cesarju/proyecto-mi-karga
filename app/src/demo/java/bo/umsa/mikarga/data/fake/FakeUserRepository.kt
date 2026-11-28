package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.EditarUsuario
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.repository.UserRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Usuarios demo para login, admin y selector de conductores. */
@Singleton
class FakeUserRepository
    @Inject
    constructor(
        private val establecimientos: FakeEstablecimientoRepository,
    ) : UserRepository {
        private val usuarios = DemoDatos.usuarios.toMutableList()
        private val bloqueo = Mutex()

        override suspend fun listarUsuarios(): List<Usuario> = bloqueo.withLock { usuarios.toList() }

        override suspend fun listarTiendas(): List<Tienda> =
            establecimientos
                .listar()
                .filter { it.activo }
                .map { Tienda(it.id, it.nombre) }

        override suspend fun crearUsuario(solicitud: NuevoUsuario): Usuario =
            bloqueo.withLock {
                val usuario =
                    Usuario(
                        id = "uid-demo-${UUID.randomUUID()}",
                        nombre = solicitud.nombre,
                        username = solicitud.username,
                        email = solicitud.email,
                        rol = solicitud.rol,
                        storeId = solicitud.storeId,
                    )
                usuarios.add(0, usuario)
                usuario
            }

        override suspend fun actualizarUsuario(solicitud: EditarUsuario): Usuario =
            bloqueo.withLock {
                val indice = indiceDe(solicitud.userId)
                val actualizado =
                    usuarios[indice].copy(
                        nombre = solicitud.nombre,
                        username = solicitud.username,
                        email = solicitud.email,
                        rol = solicitud.rol,
                        storeId = solicitud.storeId,
                    )
                usuarios[indice] = actualizado
                actualizado
            }

        override suspend fun cambiarEstado(
            userId: String,
            activo: Boolean,
        ): Usuario =
            bloqueo.withLock {
                val indice = indiceDe(userId)
                val actualizado = usuarios[indice].copy(activo = activo)
                usuarios[indice] = actualizado
                actualizado
            }

        private fun indiceDe(id: String): Int =
            usuarios.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el usuario.")
    }
