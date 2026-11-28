package bo.umsa.mikarga.ui.screens.micarga

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.reglas.CalculadoraPeso
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
import bo.umsa.mikarga.domain.usecase.ListarVehiculosUseCase
import bo.umsa.mikarga.domain.usecase.MiCargaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Pedido agrupado por establecimiento dentro de la carga del conductor. */
data class PedidoMiCarga(
    val pedidoId: String,
    val establecimiento: String,
    val direccion: String,
    val items: List<ItemPedido>,
)

data class MiCargaUiState(
    val carga: Carga? = null,
    val pedidos: List<PedidoMiCarga> = emptyList(),
    val pesoKg: Double = 0.0,
    val vehiculoPlaca: String = "",
    val cargando: Boolean = true,
    val error: String? = null,
)

/** Pantalla de solo lectura con los detalles de la carga asignada. */
@HiltViewModel
class MiCargaViewModel
    @Inject
    constructor(
        private val miCarga: MiCargaUseCase,
        private val listarPedidos: ListarPedidosUseCase,
        private val listarProductos: ListarProductosUseCase,
        private val listarEstablecimientos: ListarEstablecimientosUseCase,
        private val listarVehiculos: ListarVehiculosUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(MiCargaUiState())
        val estado: StateFlow<MiCargaUiState> = _estado.asStateFlow()

        fun cargar(conductorId: String) {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val carga = miCarga(conductorId)
                    if (carga == null) {
                        _estado.update { it.copy(carga = null, pedidos = emptyList(), cargando = false) }
                        return@launch
                    }
                    val pedidos = listarPedidos().filter { it.id in carga.pedidoIds }
                    val establecimientos = listarEstablecimientos().associateBy { it.id }
                    _estado.update {
                        it.copy(
                            carga = carga,
                            pedidos =
                                pedidos.map { pedido ->
                                    val establecimiento = establecimientos[pedido.storeId]
                                    PedidoMiCarga(
                                        pedidoId = pedido.id,
                                        establecimiento = establecimiento?.nombre ?: "Establecimiento",
                                        direccion = establecimiento?.direccion.orEmpty(),
                                        items = pedido.items,
                                    )
                                },
                            pesoKg =
                                CalculadoraPeso.pesoPedidos(
                                    pedidos,
                                    listarProductos(),
                                ),
                            vehiculoPlaca =
                                listarVehiculos()
                                    .firstOrNull { it.id == carga.vehiculoId }
                                    ?.placa
                                    .orEmpty(),
                            cargando = false,
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun consumirMensaje() = _estado.update { it.copy(error = null) }
    }
