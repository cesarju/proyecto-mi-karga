package bo.umsa.mikarga.ui.screens.entregas

import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.usecase.ListarPedidosUseCase
import bo.umsa.mikarga.domain.usecase.MiCargaUseCase
import bo.umsa.mikarga.domain.usecase.ObtenerRutaUseCase
import bo.umsa.mikarga.domain.usecase.RegistrarEntregaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Formulario de cierre de una parada: cantidades, evidencia, firma e incidencia. */
data class EntregaUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val ruta: Ruta? = null,
    val parada: ParadaRuta? = null,
    val pedido: Pedido? = null,
    val productos: List<ItemPedido> = emptyList(),
    val resultado: ResultadoEntrega? = null,
    val nombreReceptor: String = "",
    val cantidades: Map<String, Pair<Int, Int>> = emptyMap(),
    val evidencias: List<EvidenciaEntrega> = emptyList(),
    val trazosFirma: List<List<Offset>> = emptyList(),
    val incidenciaTipo: TipoIncidencia? = null,
    val incidenciaSeveridad: SeveridadIncidencia? = null,
    val incidenciaDescripcion: String = "",
    val guardando: Boolean = false,
    val registrado: Boolean = false,
) {
    /** Hace falta el resultado y quien recibe; no se confirma dos veces mientras guarda. */
    val puedeConfirmar: Boolean
        get() = !guardando && resultado != null && nombreReceptor.isNotBlank()
}

/** Prepara la solicitud y delega las reglas y transiciones en el dominio. */
@HiltViewModel
class EntregaViewModel
    @Inject
    constructor(
        private val obtenerRutaPorCarga: ObtenerRutaUseCase,
        private val miCarga: MiCargaUseCase,
        private val listarPedidos: ListarPedidosUseCase,
        private val registrarEntrega: RegistrarEntregaUseCase,
        private val rutaRepository: RutaRepository,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(EntregaUiState())
        val estado: StateFlow<EntregaUiState> = _estado.asStateFlow()

        private var conductorActual: String = ""
        private var rutaActual: String = ""
        private var paradaActual: String = ""

        fun cargar(
            conductorId: String,
            rutaId: String,
            paradaId: String,
        ) {
            conductorActual = conductorId
            rutaActual = rutaId
            paradaActual = paradaId
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val contexto = contexto(conductorId, rutaId, paradaId)
                    val ruta = contexto.ruta
                    val parada = contexto.parada
                    val pedido = contexto.pedido
                    _estado.update {
                        it.copy(
                            ruta = ruta,
                            parada = parada,
                            pedido = pedido,
                            productos = pedido.items,
                            cantidades =
                                pedido.items.associate { item ->
                                    item.productoId to (item.cantidad to CERO)
                                },
                            cargando = false,
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        private suspend fun contexto(
            conductorId: String,
            rutaId: String,
            paradaId: String,
        ): ContextoEntrega {
            val carga =
                miCarga(conductorId)
                    ?: throw ErrorDominio(
                        CodigoError.NO_ENCONTRADO,
                        "No tienes una carga activa.",
                    )
            val ruta =
                rutaRepository.obtenerPorId(rutaId)
                    ?: obtenerRutaPorCarga(carga.id)?.takeIf { it.id == rutaId }
                    ?: throw ErrorDominio(
                        CodigoError.NO_ENCONTRADO,
                        "No se encontro la ruta.",
                    )
            validarConductor(ruta, conductorId)
            val parada = paradaDe(ruta, paradaId)
            val pedido = pedidoDe(carga, parada)
            return ContextoEntrega(ruta, parada, pedido)
        }

        private fun validarConductor(
            ruta: Ruta,
            conductorId: String,
        ) {
            if (ruta.conductorId != conductorId) {
                throw ErrorDominio(
                    CodigoError.SIN_PERMISO,
                    "Esa ruta no pertenece a este conductor.",
                )
            }
        }

        private fun paradaDe(
            ruta: Ruta,
            paradaId: String,
        ): ParadaRuta =
            ruta.paradas.firstOrNull { it.id == paradaId }
                ?: throw ErrorDominio(
                    CodigoError.NO_ENCONTRADO,
                    "No se encontro la parada.",
                )

        private suspend fun pedidoDe(
            carga: Carga,
            parada: ParadaRuta,
        ): Pedido =
            listarPedidos().firstOrNull {
                it.id in carga.pedidoIds && it.storeId == parada.establecimientoId
            }
                ?: throw ErrorDominio(
                    CodigoError.NO_ENCONTRADO,
                    "No se encontro el pedido de esta parada.",
                )

        private data class ContextoEntrega(
            val ruta: Ruta,
            val parada: ParadaRuta,
            val pedido: Pedido,
        )

        fun seleccionarResultado(resultado: ResultadoEntrega) =
            _estado.update { actual ->
                val cantidades =
                    actual.productos.associate { item ->
                        val valores =
                            when (resultado) {
                                ResultadoEntrega.COMPLETA -> item.cantidad to CERO
                                ResultadoEntrega.FALLIDA -> CERO to item.cantidad
                                ResultadoEntrega.PARCIAL ->
                                    actual.cantidades[item.productoId] ?: (CERO to item.cantidad)
                            }
                        item.productoId to valores
                    }
                actual.copy(resultado = resultado, cantidades = cantidades)
            }

        fun cambiarNombreReceptor(nombre: String) = _estado.update { it.copy(nombreReceptor = nombre) }

        /** Entregada y pendiente siempre suman la cantidad esperada del pedido. */
        fun cambiarCantidad(
            productoId: String,
            entregada: Int,
            pendiente: Int,
        ) = _estado.update { actual ->
            val esperada =
                actual.productos.firstOrNull { it.productoId == productoId }?.cantidad
                    ?: return@update actual
            val pendienteRecibido = pendiente.coerceIn(CERO, esperada)
            val entregadaFinal = entregada.coerceIn(CERO, esperada - pendienteRecibido)
            val pendienteFinal = esperada - entregadaFinal
            actual.copy(
                cantidades = actual.cantidades + (productoId to (entregadaFinal to pendienteFinal)),
            )
        }

        fun agregarEvidencia(evidencia: EvidenciaEntrega) = _estado.update { it.copy(evidencias = it.evidencias + evidencia) }

        fun quitarEvidencia(indice: Int) =
            _estado.update { actual ->
                if (indice in actual.evidencias.indices) {
                    actual.copy(
                        evidencias = actual.evidencias.filterIndexed { i, _ -> i != indice },
                    )
                } else {
                    actual
                }
            }

        fun cambiarFirma(trazos: List<List<Offset>>) = _estado.update { it.copy(trazosFirma = trazos) }

        fun configurarIncidencia(
            tipo: TipoIncidencia?,
            severidad: SeveridadIncidencia?,
            descripcion: String,
        ) = _estado.update {
            it.copy(
                incidenciaTipo = tipo,
                incidenciaSeveridad = severidad,
                incidenciaDescripcion = descripcion,
            )
        }

        suspend fun registrar() {
            _estado.update { it.copy(guardando = true, error = null) }
            try {
                val actual = _estado.value
                val ruta =
                    actual.ruta
                        ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la ruta.")
                val resultado =
                    actual.resultado
                        ?: throw ErrorDominio(
                            CodigoError.VALIDACION,
                            "Registra el resultado de la entrega.",
                        )
                val cantidades =
                    actual.productos.map { item ->
                        val (entregada, pendiente) =
                            actual.cantidades[item.productoId] ?: (item.cantidad to CERO)
                        CantidadEntregada(
                            productoId = item.productoId,
                            nombreProducto = item.nombreProducto,
                            esperada = item.cantidad,
                            entregada = entregada,
                            pendiente = pendiente,
                        )
                    }
                val firma =
                    if (actual.trazosFirma.isEmpty()) {
                        null
                    } else {
                        FirmaReceptor(
                            nombre = actual.nombreReceptor.trim(),
                            trazos =
                                actual.trazosFirma.map { trazo ->
                                    trazo.map { punto -> punto.x to punto.y }
                                },
                        )
                    }
                val incidencia =
                    if (
                        actual.incidenciaTipo != null &&
                        actual.incidenciaSeveridad != null &&
                        actual.incidenciaDescripcion.isNotBlank()
                    ) {
                        Incidencia(
                            id = "",
                            cargaId = ruta.cargaId,
                            paradaId = paradaActual,
                            tipo = actual.incidenciaTipo,
                            severidad = actual.incidenciaSeveridad,
                            descripcion = actual.incidenciaDescripcion.trim(),
                            reportadaPor = conductorActual,
                            creadaEnEpochSegundos = 0L,
                        )
                    } else {
                        null
                    }
                val solicitud =
                    SolicitudRegistroEntrega(
                        resultado = resultado,
                        nombreReceptor = actual.nombreReceptor.trim(),
                        cantidades = cantidades,
                        evidencias = actual.evidencias,
                        firma = firma,
                        incidencia = incidencia,
                    )
                val registrado =
                    registrarEntrega(conductorActual, rutaActual, paradaActual, solicitud)
                val detalle =
                    if (registrado.cargaCompletada) {
                        "Carga completada."
                    } else {
                        "Quedan paradas pendientes."
                    }
                var texto = "Entrega ${resultado.etiqueta.lowercase()} registrada. $detalle"
                if (registrado.recalculo != null) texto += " La ruta fue recalculada."
                _estado.update {
                    it.copy(guardando = false, registrado = true, mensaje = texto, error = null)
                }
            } catch (e: ErrorDominio) {
                _estado.update { it.copy(guardando = false, error = e.message) }
            }
        }

        fun limpiarMensajes() = _estado.update { it.copy(error = null, mensaje = null) }
    }

private const val CERO = 0
