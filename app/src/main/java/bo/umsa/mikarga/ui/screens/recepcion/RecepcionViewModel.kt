package bo.umsa.mikarga.ui.screens.recepcion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.usecase.ConfirmarRecepcionUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosEntregadosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Bandeja de la tienda con los pedidos ya entregados por el conductor. */
data class RecepcionUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val pedidos: List<Pedido> = emptyList(),
    val confirmandoId: String? = null,
)

/** Confirma la recepcion solo sobre pedidos propios y ya entregados. */
@HiltViewModel
class RecepcionViewModel
    @Inject
    constructor(
        private val listarPedidosEntregados: ListarPedidosEntregadosUseCase,
        private val confirmarRecepcion: ConfirmarRecepcionUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(RecepcionUiState())
        val estado: StateFlow<RecepcionUiState> = _estado.asStateFlow()

        fun cargar(storeId: String) {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val pedidos = listarPedidosEntregados(storeId)
                    _estado.update { it.copy(pedidos = pedidos, cargando = false) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun solicitarConfirmacion(pedidoId: String) = _estado.update { it.copy(confirmandoId = pedidoId, error = null) }

        fun confirmar(
            pedidoId: String,
            storeId: String,
        ) {
            viewModelScope.launch {
                _estado.update { it.copy(confirmandoId = pedidoId, error = null) }
                try {
                    val confirmado = confirmarRecepcion(pedidoId, storeId)
                    _estado.update { actual ->
                        actual.copy(
                            pedidos =
                                actual.pedidos.map { pedido ->
                                    if (pedido.id == confirmado.id) confirmado else pedido
                                },
                            confirmandoId = null,
                            mensaje = "Recepción confirmada.",
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(confirmandoId = null, error = e.message) }
                }
            }
        }

        fun cancelarConfirmacion() = _estado.update { it.copy(confirmandoId = null) }

        fun limpiarMensajes() = _estado.update { it.copy(error = null, mensaje = null) }
    }
