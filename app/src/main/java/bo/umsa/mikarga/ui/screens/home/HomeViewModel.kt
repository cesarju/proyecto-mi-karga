package bo.umsa.mikarga.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.ResumenInicio
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.usecase.ObtenerResumenInicioUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de la pantalla de inicio. [error] es el detalle del dominio (puede ser vacio) cuando falla la carga. */
data class InicioUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val resumen: ResumenInicio? = null,
)

/** Carga el resumen de inicio segun el rol del usuario autenticado. */
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val obtenerResumen: ObtenerResumenInicioUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(InicioUiState())
        val estado: StateFlow<InicioUiState> = _estado.asStateFlow()

        fun cargar(usuario: Usuario) {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val resumen = obtenerResumen(usuario)
                    _estado.update { InicioUiState(cargando = false, resumen = resumen) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message.orEmpty()) }
                }
            }
        }
    }
