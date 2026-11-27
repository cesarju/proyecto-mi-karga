package bo.umsa.mikarga.ui.screens.forgot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.usecase.RecuperarContrasenaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ForgotPasswordUiState(
    val email: String = "",
    val cargando: Boolean = false,
    val mensaje: String? = null,
    val error: String? = null,
)

@HiltViewModel
class ForgotPasswordViewModel
    @Inject
    constructor(
        private val recuperarContrasena: RecuperarContrasenaUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(ForgotPasswordUiState())
        val estado: StateFlow<ForgotPasswordUiState> = _estado.asStateFlow()

        fun cambiarEmail(valor: String) {
            _estado.update { it.copy(email = valor, error = null, mensaje = null) }
        }

        fun enviar() {
            val actual = _estado.value
            if (actual.cargando) {
                return
            }
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null, mensaje = null) }
                try {
                    recuperarContrasena(actual.email)
                    _estado.update {
                        it.copy(
                            cargando = false,
                            mensaje = "Si el correo esta registrado, recibiras un enlace de recuperacion.",
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }
    }
