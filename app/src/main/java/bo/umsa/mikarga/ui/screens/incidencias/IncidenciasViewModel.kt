package bo.umsa.mikarga.ui.screens.incidencias

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.usecase.ListarCargasUseCase
import bo.umsa.mikarga.domain.usecase.ListarIncidenciasUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de solo lectura de la bandeja de incidencias. */
data class IncidenciasUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val incidencias: List<Incidencia> = emptyList(),
    val cargasPorId: Map<String, String> = emptyMap(),
)

/** Lista incidencias y el estado de la carga asociada a cada una. */
@HiltViewModel
class IncidenciasViewModel
    @Inject
    constructor(
        private val listarIncidencias: ListarIncidenciasUseCase,
        private val listarCargas: ListarCargasUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(IncidenciasUiState())
        val estado: StateFlow<IncidenciasUiState> = _estado.asStateFlow()

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val incidencias = listarIncidencias()
                    val cargasPorId =
                        listarCargas().associate { carga -> carga.id to carga.estado.etiqueta }
                    _estado.update {
                        it.copy(
                            incidencias = incidencias,
                            cargasPorId = cargasPorId,
                            cargando = false,
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun limpiarMensajes() = _estado.update { it.copy(error = null) }
    }
