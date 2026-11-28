package bo.umsa.mikarga.ui.screens.pedidos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ItemPedidoNuevo
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.usecase.AjustarCantidadPedidoUseCase
import bo.umsa.mikarga.domain.usecase.AprobarPedidoUseCase
import bo.umsa.mikarga.domain.usecase.CrearPedidoUseCase
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
import bo.umsa.mikarga.domain.usecase.ListarMisPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado compartido por la vista de logistica y "Mis pedidos" de tienda. */
data class PedidosUiState(
    val pedidos: List<Pedido> = emptyList(),
    val productos: List<Producto> = emptyList(),
    val establecimientos: List<Establecimiento> = emptyList(),
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val storeId: String? = null,
    val esTienda: Boolean = false,
    val inicializado: Boolean = false,
    val filtro: EstadoPedido? = null,
    val formularioAbierto: Boolean = false,
    val cantidadesNuevas: Map<String, Int> = emptyMap(),
    val editandoId: String? = null,
    val cantidadesEdicion: Map<String, Int> = emptyMap(),
    val aprobacionPendiente: Pedido? = null,
    val guardando: Boolean = false,
)

/** Crea solicitudes (tienda) y revisa, ajusta y aprueba pedidos (logistica). */
@HiltViewModel
class PedidosViewModel
    @Inject
    constructor(
        private val listarPedidos: ListarPedidosUseCase,
        private val listarMisPedidos: ListarMisPedidosUseCase,
        private val listarProductos: ListarProductosUseCase,
        private val listarEstablecimientos: ListarEstablecimientosUseCase,
        private val crearPedido: CrearPedidoUseCase,
        private val ajustarCantidad: AjustarCantidadPedidoUseCase,
        private val aprobarPedido: AprobarPedidoUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(PedidosUiState())
        val estado: StateFlow<PedidosUiState> = _estado.asStateFlow()

        /** Se llama desde la pantalla con la tienda de la sesion. */
        fun inicializar(
            storeId: String?,
            esTienda: Boolean,
        ) {
            if (_estado.value.inicializado) {
                return
            }
            _estado.update { it.copy(storeId = storeId, esTienda = esTienda, inicializado = true) }
            cargar()
        }

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val actual = _estado.value
                    val pedidos =
                        if (actual.esTienda && actual.storeId != null) {
                            listarMisPedidos(actual.storeId)
                        } else {
                            listarPedidos()
                        }
                    _estado.update {
                        it.copy(
                            pedidos = pedidos,
                            productos = listarProductos(),
                            establecimientos = listarEstablecimientos(),
                            cargando = false,
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun cambiarFiltro(valor: EstadoPedido?) = _estado.update { it.copy(filtro = valor) }

        fun abrirCrear() =
            _estado.update {
                it.copy(formularioAbierto = true, cantidadesNuevas = emptyMap(), mensaje = null)
            }

        fun cerrarFormulario() =
            _estado.update {
                it.copy(formularioAbierto = false, editandoId = null, cantidadesEdicion = emptyMap())
            }

        fun cambiarCantidadNueva(
            productoId: String,
            cantidad: Int,
        ) = _estado.update {
            it.copy(cantidadesNuevas = it.cantidadesNuevas + (productoId to cantidad.coerceAtLeast(0)))
        }

        fun guardarNuevo() {
            val tienda = _estado.value.storeId
            if (tienda == null) {
                _estado.update { it.copy(mensaje = "La sesion no tiene una tienda asociada.") }
                return
            }
            val items =
                _estado.value.cantidadesNuevas
                    .filterValues { it > 0 }
                    .map { (productoId, cantidad) -> ItemPedidoNuevo(productoId, cantidad) }
            viewModelScope.launch {
                _estado.update { it.copy(guardando = true, error = null) }
                try {
                    crearPedido(tienda, items)
                    _estado.update {
                        it.copy(
                            guardando = false,
                            formularioAbierto = false,
                            cantidadesNuevas = emptyMap(),
                            mensaje = "Pedido enviado a logistica.",
                        )
                    }
                    cargar()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(guardando = false, error = e.message) }
                }
            }
        }

        fun abrirAjustar(pedido: Pedido) =
            _estado.update {
                it.copy(
                    editandoId = pedido.id,
                    cantidadesEdicion = pedido.items.associate { item -> item.productoId to item.cantidad },
                    mensaje = null,
                )
            }

        fun cambiarCantidadEdicion(
            productoId: String,
            cantidad: Int,
        ) = _estado.update {
            it.copy(cantidadesEdicion = it.cantidadesEdicion + (productoId to cantidad.coerceAtLeast(0)))
        }

        fun guardarAjustes() {
            val pedidoId = _estado.value.editandoId ?: return
            viewModelScope.launch {
                _estado.update { it.copy(guardando = true, error = null) }
                try {
                    _estado.value.cantidadesEdicion.forEach { (productoId, cantidad) ->
                        ajustarCantidad(pedidoId, productoId, cantidad)
                    }
                    _estado.update {
                        it.copy(guardando = false, editandoId = null, mensaje = "Cantidades ajustadas.")
                    }
                    cargar()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(guardando = false, error = e.message) }
                }
            }
        }

        fun solicitarAprobacion(pedido: Pedido) = _estado.update { it.copy(aprobacionPendiente = pedido) }

        fun cancelarAprobacion() = _estado.update { it.copy(aprobacionPendiente = null) }

        fun confirmarAprobacion() {
            val pedido = _estado.value.aprobacionPendiente ?: return
            viewModelScope.launch {
                try {
                    val aprobado = aprobarPedido(pedido.id)
                    _estado.update { actual ->
                        actual.copy(
                            pedidos = actual.pedidos.map { if (it.id == aprobado.id) aprobado else it },
                            aprobacionPendiente = null,
                            mensaje = "Pedido aprobado. Ya puede entrar en una carga.",
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(aprobacionPendiente = null, error = e.message) }
                }
            }
        }

        fun consumirMensaje() = _estado.update { it.copy(mensaje = null, error = null) }
    }
