package bo.umsa.mikarga.ui.screens.rutas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.usecase.CalcularRutaUseCase
import bo.umsa.mikarga.domain.usecase.ListarCargasUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de la previsualizacion de la ruta de una carga. */
data class PreviewRutaUiState(
    val cargas: List<Carga> = emptyList(),
    val cargaId: String? = null,
    val ruta: Ruta? = null,
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val inicializado: Boolean = false,
)

/** Logistica calcula y visualiza el orden de visita antes del recorrido. */
@HiltViewModel
class PreviewRutaViewModel
    @Inject
    constructor(
        private val listarCargas: ListarCargasUseCase,
        private val calcularRuta: CalcularRutaUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(PreviewRutaUiState())
        val estado: StateFlow<PreviewRutaUiState> = _estado.asStateFlow()

        fun inicializar() {
            if (_estado.value.inicializado) return
            _estado.update { it.copy(inicializado = true) }
            viewModelScope.launch {
                try {
                    val visibles =
                        listarCargas().filter {
                            it.estado == EstadoCarga.ASSIGNED || it.estado == EstadoCarga.IN_TRANSIT
                        }
                    _estado.update { it.copy(cargas = visibles, cargando = false) }
                    visibles.firstOrNull()?.let { seleccionarCarga(it.id) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun seleccionarCarga(cargaId: String) {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val ruta = calcularRuta(cargaId)
                    _estado.update {
                        it.copy(
                            cargaId = cargaId,
                            ruta = ruta,
                            cargando = false,
                            mensaje = "Ruta calculada con Vecino Mas Cercano.",
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun consumirMensaje() = _estado.update { it.copy(error = null, mensaje = null) }
    }
