package bo.umsa.mikarga.ui.screens.adminusers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.EditarUsuario
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.usecase.ActualizarUsuarioUseCase
import bo.umsa.mikarga.domain.usecase.CambiarEstadoUsuarioUseCase
import bo.umsa.mikarga.domain.usecase.CrearUsuarioUseCase
import bo.umsa.mikarga.domain.usecase.ListarTiendasUseCase
import bo.umsa.mikarga.domain.usecase.ListarUsuariosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Datos del formulario de creacion/edicion de usuario. */
data class FormularioUsuario(
    val userId: String? = null,
    val nombre: String = "",
    val username: String = "",
    val email: String = "",
    val contrasena: String = "",
    val rol: Rol = Rol.DRIVER,
    val storeId: String? = null,
) {
    val esEdicion: Boolean get() = userId != null
}

/** Estado de la pantalla de administracion de usuarios. */
data class AdminUsersUiState(
    val usuarios: List<Usuario> = emptyList(),
    val tiendas: List<Tienda> = emptyList(),
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val formulario: FormularioUsuario? = null,
    val guardando: Boolean = false,
    val errorFormulario: String? = null,
)

/** Lista, crea, edita y activa/desactiva usuarios (solo admin). */
@HiltViewModel
class AdminUsersViewModel
    @Inject
    constructor(
        private val listarUsuarios: ListarUsuariosUseCase,
        private val listarTiendas: ListarTiendasUseCase,
        private val crearUsuario: CrearUsuarioUseCase,
        private val actualizarUsuario: ActualizarUsuarioUseCase,
        private val cambiarEstadoUsuario: CambiarEstadoUsuarioUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(AdminUsersUiState())
        val estado: StateFlow<AdminUsersUiState> = _estado.asStateFlow()

        init {
            cargar()
        }

        /** Recarga la lista de usuarios y las tiendas disponibles. */
        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val usuarios = listarUsuarios()
                    val tiendas = cargarTiendas()
                    _estado.update {
                        it.copy(
                            usuarios = usuarios,
                            tiendas = tiendas,
                            cargando = false,
                            error = null,
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun abrirCrear() {
            _estado.update {
                it.copy(
                    formulario = FormularioUsuario(),
                    errorFormulario = null,
                    mensaje = null,
                )
            }
        }

        fun abrirEditar(usuario: Usuario) {
            _estado.update {
                it.copy(
                    formulario =
                        FormularioUsuario(
                            userId = usuario.id,
                            nombre = usuario.nombre,
                            username = usuario.username,
                            email = usuario.email,
                            rol = usuario.rol,
                            storeId = usuario.storeId,
                        ),
                    errorFormulario = null,
                    mensaje = null,
                )
            }
        }

        fun cerrarFormulario() {
            if (_estado.value.guardando) {
                return
            }
            _estado.update { it.copy(formulario = null, errorFormulario = null) }
        }

        fun cambiarNombre(valor: String) = actualizarFormulario { it.copy(nombre = valor) }

        fun cambiarUsername(valor: String) = actualizarFormulario { it.copy(username = valor) }

        fun cambiarEmail(valor: String) = actualizarFormulario { it.copy(email = valor) }

        fun cambiarContrasena(valor: String) = actualizarFormulario { it.copy(contrasena = valor) }

        fun cambiarRol(rol: Rol) =
            actualizarFormulario {
                it.copy(
                    rol = rol,
                    storeId = if (rol == Rol.STORE) it.storeId else null,
                )
            }

        fun cambiarTienda(storeId: String?) = actualizarFormulario { it.copy(storeId = storeId) }

        /** Guarda el formulario: crea o actualiza segun tenga userId. */
        fun guardar() {
            val actual = _estado.value
            val formulario = actual.formulario ?: return
            if (actual.guardando) {
                return
            }
            viewModelScope.launch {
                _estado.update { it.copy(guardando = true, errorFormulario = null) }
                try {
                    if (formulario.esEdicion) {
                        actualizarUsuario(
                            EditarUsuario(
                                userId = formulario.userId.orEmpty(),
                                nombre = formulario.nombre,
                                username = formulario.username,
                                email = formulario.email,
                                rol = formulario.rol,
                                storeId = formulario.storeId,
                            ),
                        )
                    } else {
                        crearUsuario(
                            NuevoUsuario(
                                nombre = formulario.nombre,
                                username = formulario.username,
                                email = formulario.email,
                                contrasena = formulario.contrasena,
                                rol = formulario.rol,
                                storeId = formulario.storeId,
                            ),
                        )
                    }
                    _estado.update {
                        it.copy(
                            guardando = false,
                            formulario = null,
                            errorFormulario = null,
                            mensaje = if (formulario.esEdicion) "Usuario actualizado." else "Usuario creado.",
                        )
                    }
                    refrescarUsuarios()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(guardando = false, errorFormulario = e.message) }
                }
            }
        }

        /** Activa o desactiva un usuario de la lista. */
        fun alternarActivo(
            usuario: Usuario,
            activo: Boolean,
        ) {
            viewModelScope.launch {
                try {
                    val actualizado = cambiarEstadoUsuario(usuario.id, activo)
                    _estado.update { actual ->
                        actual.copy(
                            usuarios = actual.usuarios.map { if (it.id == actualizado.id) actualizado else it },
                            mensaje = "Estado actualizado.",
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(mensaje = e.message) }
                }
            }
        }

        fun consumirMensaje() {
            _estado.update { it.copy(mensaje = null) }
        }

        private suspend fun refrescarUsuarios() {
            try {
                val usuarios = listarUsuarios()
                _estado.update { it.copy(usuarios = usuarios, error = null) }
            } catch (e: ErrorDominio) {
                _estado.update { it.copy(error = e.message) }
            }
        }

        private suspend fun cargarTiendas(): List<Tienda> =
            try {
                listarTiendas()
            } catch (_: ErrorDominio) {
                // El selector de tiendas es opcional; el resto de la pantalla sigue operativa.
                emptyList()
            }

        private inline fun actualizarFormulario(transform: (FormularioUsuario) -> FormularioUsuario) {
            _estado.update { actual ->
                val formulario = actual.formulario ?: return@update actual
                actual.copy(formulario = transform(formulario), errorFormulario = null)
            }
        }
    }
