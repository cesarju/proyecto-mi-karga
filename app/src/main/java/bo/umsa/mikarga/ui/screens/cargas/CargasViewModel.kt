package bo.umsa.mikarga.ui.screens.cargas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.domain.reglas.CalculadoraPeso
import bo.umsa.mikarga.domain.reglas.MaquinaEstadosCarga
import bo.umsa.mikarga.domain.usecase.CalcularRutaUseCase
import bo.umsa.mikarga.domain.usecase.CambiarEstadoCargaUseCase
import bo.umsa.mikarga.domain.usecase.CrearCargaUseCase
import bo.umsa.mikarga.domain.usecase.ListarCargasUseCase
import bo.umsa.mikarga.domain.usecase.ListarConductoresUseCase
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
import bo.umsa.mikarga.domain.usecase.ListarVehiculosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Seleccion temporal para crear una carga. */
data class FormularioCarga(
    val pedidoIds: Set<String> = emptySet(),
    val vehiculoId: String? = null,
    val conductorId: String? = null,
)

data class ConfirmacionCarga(
    val cargaId: String,
    val destino: EstadoCarga,
)

/** Estado de lista, detalle y formulario de cargas. */
data class CargasUiState(
    val cargas: List<Carga> = emptyList(),
    val pedidos: List<Pedido> = emptyList(),
    val establecimientos: List<Establecimiento> = emptyList(),
    val productos: List<Producto> = emptyList(),
    val vehiculos: List<Vehiculo> = emptyList(),
    val conductores: List<Usuario> = emptyList(),
    val filtro: EstadoCarga? = null,
    val detalleId: String? = null,
    val formulario: FormularioCarga? = null,
    val confirmacion: ConfirmacionCarga? = null,
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val error: String? = null,
    val mensaje: String? = null,
    val inicializado: Boolean = false,
) {
    val detalle: Carga? get() = cargas.firstOrNull { it.id == detalleId }
}

/** Logistica agrupa pedidos aprobados, asigna recursos y mueve estados. */
@HiltViewModel
class CargasViewModel
    @Inject
    constructor(
        private val listarCargas: ListarCargasUseCase,
        private val listarPedidos: ListarPedidosUseCase,
        private val listarEstablecimientos: ListarEstablecimientosUseCase,
        private val listarProductos: ListarProductosUseCase,
        private val listarVehiculos: ListarVehiculosUseCase,
        private val listarConductores: ListarConductoresUseCase,
        private val crearCarga: CrearCargaUseCase,
        private val cambiarEstado: CambiarEstadoCargaUseCase,
        private val calcularRuta: CalcularRutaUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(CargasUiState())
        val estado: StateFlow<CargasUiState> = _estado.asStateFlow()

        fun inicializar() {
            if (_estado.value.inicializado) {
                return
            }
            _estado.update { it.copy(inicializado = true) }
            cargar()
        }

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                val errores = mutableListOf<String>()
                _estado.update { actual ->
                    actual.copy(
                        cargas = cargarCatalogo(actual.cargas, errores) { listarCargas() },
                        pedidos = cargarCatalogo(actual.pedidos, errores) { listarPedidos() },
                        establecimientos =
                            cargarCatalogo(actual.establecimientos, errores) { listarEstablecimientos() },
                        productos = cargarCatalogo(actual.productos, errores) { listarProductos() },
                        vehiculos = cargarCatalogo(actual.vehiculos, errores) { listarVehiculos() },
                        conductores = cargarCatalogo(actual.conductores, errores) { listarConductores() },
                        cargando = false,
                        error = errores.firstOrNull(),
                    )
                }
            }
        }

        /** Un catalogo que falla no debe ocultar el resto (ej. pedidos aprobados). */
        private suspend fun <T> cargarCatalogo(
            valorAnterior: T,
            errores: MutableList<String>,
            bloque: suspend () -> T,
        ): T =
            try {
                bloque()
            } catch (e: ErrorDominio) {
                errores += e.message.orEmpty()
                valorAnterior
            }

        fun cambiarFiltro(valor: EstadoCarga?) = _estado.update { it.copy(filtro = valor) }

        fun abrirCrear() =
            _estado.update {
                it.copy(formulario = FormularioCarga(), mensaje = null, error = null)
            }

        fun cerrarFormulario() = _estado.update { it.copy(formulario = null) }

        fun alternarPedido(pedidoId: String) =
            _estado.update { actual ->
                val formulario = actual.formulario ?: return@update actual
                val ids =
                    if (pedidoId in formulario.pedidoIds) {
                        formulario.pedidoIds - pedidoId
                    } else {
                        formulario.pedidoIds + pedidoId
                    }
                actual.copy(formulario = formulario.copy(pedidoIds = ids))
            }

        fun seleccionarVehiculo(vehiculoId: String) =
            _estado.update { actual ->
                val formulario = actual.formulario ?: return@update actual
                actual.copy(formulario = formulario.copy(vehiculoId = vehiculoId))
            }

        fun seleccionarConductor(conductorId: String) =
            _estado.update { actual ->
                val formulario = actual.formulario ?: return@update actual
                actual.copy(formulario = formulario.copy(conductorId = conductorId))
            }

        /** Peso en tiempo real mientras se seleccionan pedidos. */
        fun pesoFormulario(): Double =
            pesoDe(
                _estado.value.formulario
                    ?.pedidoIds
                    .orEmpty(),
            )

        fun capacidadFormulario(): Double {
            val id = _estado.value.formulario?.vehiculoId
            return _estado.value.vehiculos
                .firstOrNull { it.id == id }
                ?.capacidadKg ?: 0.0
        }

        fun progresoFormulario(): Float = progreso(pesoFormulario(), capacidadFormulario())

        fun guardar() {
            val formulario = _estado.value.formulario ?: return
            if (_estado.value.guardando) {
                return
            }
            viewModelScope.launch {
                _estado.update { it.copy(guardando = true, error = null) }
                try {
                    val carga =
                        crearCarga(
                            pedidoIds = formulario.pedidoIds.toList(),
                            vehiculoId = formulario.vehiculoId.orEmpty(),
                            conductorId = formulario.conductorId.orEmpty(),
                        )
                    // La ruta se planifica desde logistica: asi el conductor la
                    // encuentra persistida con IDs reales de parada al iniciar.
                    var rutaLista = true
                    try {
                        calcularRuta(carga.id)
                    } catch (_: ErrorDominio) {
                        rutaLista = false
                    }
                    _estado.update {
                        it.copy(
                            guardando = false,
                            formulario = null,
                            mensaje =
                                if (rutaLista) {
                                    "Carga creada y asignada. Ruta calculada."
                                } else {
                                    "Carga creada y asignada. La ruta se calculara al iniciar el recorrido."
                                },
                        )
                    }
                    cargar()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(guardando = false, error = e.message) }
                }
            }
        }

        fun abrirDetalle(id: String) = _estado.update { it.copy(detalleId = id, mensaje = null) }

        fun cerrarDetalle() = _estado.update { it.copy(detalleId = null, confirmacion = null) }

        fun pesoDetalle(): Double =
            pesoDe(
                _estado.value.detalle
                    ?.pedidoIds
                    .orEmpty(),
            )

        fun capacidadDetalle(): Double {
            val id = _estado.value.detalle?.vehiculoId
            return _estado.value.vehiculos
                .firstOrNull { it.id == id }
                ?.capacidadKg ?: 0.0
        }

        fun progresoDetalle(): Float = progreso(pesoDetalle(), capacidadDetalle())

        fun destinosDetalle(): Set<EstadoCarga> =
            _estado.value.detalle
                ?.estado
                ?.let { MaquinaEstadosCarga.destinosPermitidos(it) }
                ?: emptySet()

        fun solicitarCambioEstado(destino: EstadoCarga) {
            val id = _estado.value.detalleId ?: return
            _estado.update { it.copy(confirmacion = ConfirmacionCarga(id, destino)) }
        }

        fun cancelarCambioEstado() = _estado.update { it.copy(confirmacion = null) }

        fun confirmarCambioEstado() {
            val confirmacion = _estado.value.confirmacion ?: return
            viewModelScope.launch {
                try {
                    val actualizada = cambiarEstado(confirmacion.cargaId, confirmacion.destino)
                    _estado.update {
                        it.copy(
                            cargas = it.cargas.map { carga -> if (carga.id == actualizada.id) actualizada else carga },
                            confirmacion = null,
                            mensaje = "Carga ${actualizada.estado.etiqueta.lowercase()}.",
                        )
                    }
                    cargar()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(confirmacion = null, error = e.message) }
                }
            }
        }

        fun consumirMensaje() = _estado.update { it.copy(mensaje = null, error = null) }

        private fun pesoDe(pedidoIds: Collection<String>): Double {
            val actual = _estado.value
            return CalculadoraPeso.pesoPedidos(
                actual.pedidos.filter { it.id in pedidoIds },
                actual.productos,
            )
        }

        private fun progreso(
            peso: Double,
            capacidad: Double,
        ): Float =
            if (capacidad <= 0.0) {
                0f
            } else {
                (peso / capacidad).coerceIn(0.0, 1.0).toFloat()
            }
    }
