package bo.umsa.mikarga.ui.screens.historial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.EntregaResumen
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.usecase.FiltrosHistorialEntregas
import bo.umsa.mikarga.domain.usecase.ListarConductoresUseCase
import bo.umsa.mikarga.domain.usecase.ListarHistorialEntregasUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado del historial con los filtros activos y los datos disponibles. */
data class HistorialUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val entregas: List<EntregaResumen> = emptyList(),
    val resultadosDisponibles: List<ResultadoEntrega> = ResultadoEntrega.entries,
    val conductores: List<Pair<String, String>> = emptyList(),
    val filtroResultado: ResultadoEntrega? = null,
    val filtroConductorId: String? = null,
    val filtroDesde: Long? = null,
    val filtroHasta: Long? = null,
)

/** Historial de entregas filtrable por resultado, conductor y rango de fechas. */
@HiltViewModel
class HistorialEntregasViewModel
    @Inject
    constructor(
        private val listarHistorial: ListarHistorialEntregasUseCase,
        private val listarConductores: ListarConductoresUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(HistorialUiState())
        val estado: StateFlow<HistorialUiState> = _estado.asStateFlow()

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val conductores =
                        listarConductores().map { conductor -> conductor.id to conductor.nombre }
                    val actual = _estado.value
                    val entregas =
                        listarHistorial(
                            FiltrosHistorialEntregas(
                                estado = actual.filtroResultado,
                                conductorId = actual.filtroConductorId,
                                desdeEpochSegundos = actual.filtroDesde,
                                hastaEpochSegundos = actual.filtroHasta,
                            ),
                        )
                    _estado.update {
                        it.copy(
                            conductores = conductores,
                            entregas = entregas,
                            cargando = false,
                            error = null,
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun filtrarResultado(resultado: ResultadoEntrega?) {
            _estado.update { it.copy(filtroResultado = resultado) }
            cargar()
        }

        fun filtrarConductor(id: String?) {
            _estado.update { it.copy(filtroConductorId = id) }
            cargar()
        }

        fun filtrarFechas(
            desde: Long?,
            hasta: Long?,
        ) {
            _estado.update { it.copy(filtroDesde = desde, filtroHasta = hasta) }
            cargar()
        }

        fun limpiarFiltros() {
            _estado.update {
                it.copy(
                    filtroResultado = null,
                    filtroConductorId = null,
                    filtroDesde = null,
                    filtroHasta = null,
                )
            }
            cargar()
        }

        fun reportarError(mensaje: String) {
            _estado.update { it.copy(error = mensaje) }
        }

        fun limpiarError() {
            _estado.update { it.copy(error = null) }
        }
    }
