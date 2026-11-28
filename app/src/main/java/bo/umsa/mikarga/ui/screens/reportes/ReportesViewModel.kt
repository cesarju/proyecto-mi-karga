package bo.umsa.mikarga.ui.screens.reportes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.ReporteGeneral
import bo.umsa.mikarga.domain.usecase.GenerarReporteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de la pantalla de reportes de gestion. */
data class ReportesUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val reporte: ReporteGeneral? = null,
)

/** Genera el reporte agregado de entregas, recorridos y conductores. */
@HiltViewModel
class ReportesViewModel
    @Inject
    constructor(
        private val generarReporte: GenerarReporteUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(ReportesUiState())
        val estado: StateFlow<ReportesUiState> = _estado.asStateFlow()

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val reporte = generarReporte()
                    _estado.update { it.copy(cargando = false, reporte = reporte, error = null) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun limpiarError() {
            _estado.update { it.copy(error = null) }
        }
    }
