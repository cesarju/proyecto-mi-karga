package bo.umsa.mikarga.ui.screens.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.usecase.IniciarSesionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado del formulario de login. */
data class LoginUiState(
    val identificador: String = "",
    val contrasena: String = "",
    val contrasenaVisible: Boolean = false,
    val cargando: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class LoginViewModel
    @Inject
    constructor(
        private val iniciarSesion: IniciarSesionUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(LoginUiState())
        val estado: StateFlow<LoginUiState> = _estado.asStateFlow()

        fun cambiarIdentificador(valor: String) {
            _estado.update { it.copy(identificador = valor, error = null) }
        }

        fun cambiarContrasena(valor: String) {
            _estado.update { it.copy(contrasena = valor, error = null) }
        }

        fun alternarContrasenaVisible() {
            _estado.update { it.copy(contrasenaVisible = !it.contrasenaVisible) }
        }

        fun ingresar() {
            val actual = _estado.value
            if (actual.cargando) {
                return
            }
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    iniciarSesion(actual.identificador, actual.contrasena)
                    _estado.update { it.copy(cargando = false) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }
    }
