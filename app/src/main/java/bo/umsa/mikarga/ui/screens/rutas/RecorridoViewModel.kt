package bo.umsa.mikarga.ui.screens.rutas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.ResultadoRecalculo
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.reglas.GeometriaRutas
import bo.umsa.mikarga.domain.reglas.InterpoladorRuta
import bo.umsa.mikarga.domain.repository.SimulacionRepository
import bo.umsa.mikarga.domain.service.NavegacionService
import bo.umsa.mikarga.domain.service.RoutingService
import bo.umsa.mikarga.domain.service.TemporizadorSimulacion
import bo.umsa.mikarga.domain.service.UbicacionDispositivo
import bo.umsa.mikarga.domain.usecase.CalcularRutaUseCase
import bo.umsa.mikarga.domain.usecase.CambiarConexionUseCase
import bo.umsa.mikarga.domain.usecase.ElegirRutaAlternativaUseCase
import bo.umsa.mikarga.domain.usecase.IniciarRecorridoUseCase
import bo.umsa.mikarga.domain.usecase.MarcarParadaEntregadaUseCase
import bo.umsa.mikarga.domain.usecase.MiCargaUseCase
import bo.umsa.mikarga.domain.usecase.ObtenerRutaUseCase
import bo.umsa.mikarga.domain.usecase.RegistrarPosicionUseCase
import bo.umsa.mikarga.domain.usecase.SimularTraficoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.ceil

/** Velocidades disponibles en el simulador de la demo. */
enum class VelocidadSimulacion(
    val factor: Int,
    val etiqueta: String,
) {
    X1(1, "x1"),
    X5(5, "x5"),
    X10(10, "x10"),
}

/** Estado de la pantalla de recorrido del conductor. */
data class RecorridoUiState(
    val carga: Carga? = null,
    val ruta: Ruta? = null,
    val conductorId: String = "",
    val posicion: Coordenada? = null,
    val distanciaRecorridaKm: Double = 0.0,
    val distanciaSiguienteKm: Double = 0.0,
    val etaSiguienteMinutos: Int = 0,
    val velocidad: VelocidadSimulacion = VelocidadSimulacion.X5,
    val estadoDeteccion: EstadoDeteccion = EstadoDeteccion(),
    val ultimoRecalculo: ResultadoRecalculo? = null,
    val alternativa: Ruta? = null,
    val conectado: Boolean = true,
    val registrosPendientes: Int = 0,
    val cargando: Boolean = true,
    val inicializado: Boolean = false,
    val enRecorrido: Boolean = false,
    val gpsVerificado: Boolean = false,
    val error: String? = null,
    val mensaje: String? = null,
) {
    val puedeIniciar: Boolean
        get() = carga?.estado == EstadoCarga.ASSIGNED && carga.conductorId == conductorId

    val siguiente: ParadaRuta? get() = ruta?.siguiente

    val trazadoSiguiente: List<Coordenada>
        get() {
            val rutaActual = ruta ?: return emptyList()
            val actual = posicion ?: return emptyList()
            val destino = siguiente?.coordenada ?: return emptyList()
            return GeometriaRutas.subtrazado(actual, destino, rutaActual.trazado)
        }
}

/** Recorrido del conductor: inicio, simulacion de movimiento y simulador demo. */
@Suppress("LongParameterList")
@HiltViewModel
class RecorridoViewModel
    @Inject
    constructor(
        private val miCarga: MiCargaUseCase,
        private val obtenerRuta: ObtenerRutaUseCase,
        private val calcularRuta: CalcularRutaUseCase,
        private val iniciarRecorrido: IniciarRecorridoUseCase,
        private val marcarParada: MarcarParadaEntregadaUseCase,
        private val registrarPosicion: RegistrarPosicionUseCase,
        private val simularTrafico: SimularTraficoUseCase,
        private val elegirAlternativa: ElegirRutaAlternativaUseCase,
        private val cambiarConexionUC: CambiarConexionUseCase,
        private val simulacion: SimulacionRepository,
        private val navegacion: NavegacionService,
        private val routing: RoutingService,
        private val temporizador: TemporizadorSimulacion,
        private val ubicacion: UbicacionDispositivo,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(RecorridoUiState())
        val estado: StateFlow<RecorridoUiState> = _estado.asStateFlow()

        private var bucle: Job? = null
        private var seguimiento: Job? = null

        init {
            viewModelScope.launch { simulacion.conectado.collect { conectado -> _estado.update { it.copy(conectado = conectado) } } }
            viewModelScope.launch {
                simulacion.registrosPendientes.collect { total -> _estado.update { it.copy(registrosPendientes = total) } }
            }
        }

        fun inicializar(conductorId: String) {
            val actual = _estado.value
            if (actual.inicializado && actual.conductorId == conductorId) return
            _estado.update { it.copy(conductorId = conductorId, inicializado = true, cargando = true) }
            viewModelScope.launch {
                try {
                    val carga = miCarga(conductorId)
                    val ruta = carga?.let { obtenerRuta(it.id) ?: calcularRuta(it.id) }
                    val inicio = ruta?.let { ubicacion.ultimaConocida() ?: it.planta }
                    val (distancia, eta) =
                        ruta?.let { distanciaYEta(it, inicio ?: it.planta) } ?: (0.0 to 0)
                    _estado.update { estado ->
                        estado.copy(
                            carga = carga,
                            ruta = ruta,
                            posicion = inicio,
                            distanciaSiguienteKm = distancia,
                            etaSiguienteMinutos = eta,
                            cargando = false,
                            enRecorrido = carga?.estado == EstadoCarga.IN_TRANSIT,
                        )
                    }
                    if (carga?.estado == EstadoCarga.IN_TRANSIT &&
                        (!ubicacion.esReal || _estado.value.gpsVerificado)
                    ) {
                        iniciarSeguimiento()
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        /** Repite la carga inicial tras un error (la UI ofrece el boton Reintentar). */
        fun reintentar() {
            _estado.update { it.copy(inicializado = false, error = null) }
            inicializar(_estado.value.conductorId)
        }

        /**
         * Verificacion previa al inicio. En demo se llama sin argumentos (todo simulado);
         * en full la pantalla pasa el estado real de permisos y GPS.
         */
        fun confirmarGps(gpsListo: Boolean = true) {
            _estado.update {
                if (gpsListo) {
                    it.copy(
                        gpsVerificado = true,
                        mensaje = "GPS y permisos verificados. Puedes iniciar el recorrido.",
                    )
                } else {
                    it.copy(
                        gpsVerificado = false,
                        mensaje = "Activa el GPS y concede los permisos de ubicacion para continuar.",
                    )
                }
            }
            if (gpsListo && _estado.value.enRecorrido) iniciarSeguimiento()
        }

        fun iniciarRecorrido() {
            val actual = _estado.value
            val cargaId = actual.carga?.id ?: return
            viewModelScope.launch {
                try {
                    val ruta = iniciarRecorrido(cargaId, actual.conductorId)
                    val actualizada = actual.carga?.copy(estado = EstadoCarga.IN_TRANSIT)
                    val inicio = ubicacion.ultimaConocida() ?: ruta.planta
                    val (distancia, eta) = distanciaYEta(ruta, inicio)
                    _estado.update {
                        it.copy(
                            carga = actualizada,
                            ruta = ruta,
                            posicion = inicio,
                            distanciaSiguienteKm = distancia,
                            etaSiguienteMinutos = eta,
                            enRecorrido = true,
                            mensaje =
                                if (ubicacion.esReal) {
                                    "Recorrido iniciado. Siguiendo la ubicación real del dispositivo."
                                } else {
                                    "Recorrido iniciado. El vehiculo se mueve de forma simulada."
                                },
                        )
                    }
                    iniciarSeguimiento()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(error = e.message) }
                }
            }
        }

        fun cambiarVelocidad(velocidad: VelocidadSimulacion) {
            _estado.update { it.copy(velocidad = velocidad) }
            if (_estado.value.enRecorrido && !ubicacion.esReal) iniciarBucle()
        }

        /** Un paso de la simulacion. Publico para poder probarlo sin coroutines. */
        fun avanzarPaso() {
            val actual = _estado.value
            val ruta = actual.ruta ?: return
            if (!actual.enRecorrido) return
            val totalMetros = InterpoladorRuta.distanciaTotalMetros(ruta)
            val avanceKm = PASO_BASE_METROS * actual.velocidad.factor / 1_000.0
            val distanciaKm = (actual.distanciaRecorridaKm + avanceKm).coerceAtMost(totalMetros / 1_000.0)
            val posicion = InterpoladorRuta.puntoEn(ruta, distanciaKm * 1_000.0)
            var rutaActual = ruta
            val siguiente = ruta.siguiente
            var distanciaSiguiente = 0.0
            if (siguiente != null) {
                distanciaSiguiente = routing.distanciaMetros(posicion, siguiente.coordenada) / 1_000.0
                if (distanciaSiguiente <= UMBRAL_ENTREGA_METROS / 1_000.0) {
                    val entregadas =
                        ruta.paradas.map { parada ->
                            if (parada.id == siguiente.id) parada.copy(estado = EstadoParada.ENTREGADA) else parada
                        }
                    rutaActual = ruta.copy(paradas = entregadas)
                    viewModelScope.launch { marcarParada(ruta.id, siguiente.id) }
                    distanciaSiguiente =
                        rutaActual.siguiente?.let { routing.distanciaMetros(posicion, it.coordenada) / 1_000.0 } ?: 0.0
                }
            }
            val eta = ceil(distanciaSiguiente / ParametrosRuta.VELOCIDAD_URBANA_KMH * 60.0).toInt()
            _estado.update {
                it.copy(
                    ruta = rutaActual,
                    posicion = posicion,
                    distanciaRecorridaKm = distanciaKm,
                    distanciaSiguienteKm = distanciaSiguiente,
                    etaSiguienteMinutos = eta,
                    mensaje =
                        if (siguiente != null && rutaActual.siguiente?.id != siguiente.id) {
                            "Parada entregada: ${siguiente.nombre}."
                        } else {
                            it.mensaje
                        },
                )
            }
            if (!actual.conectado) viewModelScope.launch { simulacion.registrarOffline() }
        }

        /** Dos posiciones consecutivas a mas de 300 m disparan el recalculo. */
        suspend fun simularDesvio() {
            val actual = _estado.value
            val ruta = actual.ruta ?: return
            val base = actual.posicion ?: ruta.planta
            val fuera = Coordenada(base.latitud + DESVIO_GRADOS, base.longitud + DESVIO_GRADOS)
            var estado = actual.estadoDeteccion
            var recalculo: ResultadoRecalculo? = null
            repeat(2) {
                val resultado = registrarPosicion(ruta, fuera, estado)
                estado = resultado.estado
                resultado.recalculo?.let { recalculo = it }
            }
            val distanciaKm =
                (routing.distanciaMetros(ruta.planta, fuera) / 1_000.0)
                    .coerceAtMost(InterpoladorRuta.distanciaTotalMetros(ruta) / 1_000.0)
            val rutaFinal = recalculo?.ruta ?: ruta
            val (distancia, eta) = distanciaYEta(rutaFinal, fuera)
            _estado.update {
                it.copy(
                    posicion = fuera,
                    distanciaRecorridaKm = distanciaKm,
                    distanciaSiguienteKm = distancia,
                    etaSiguienteMinutos = eta,
                    ruta = rutaFinal,
                    estadoDeteccion = estado,
                    ultimoRecalculo = recalculo,
                    mensaje =
                        recalculo?.let { "Desvio detectado. Ruta actualizada en ${it.tiempoMs} ms." }
                            ?: "Desvio simulado: se registraron dos posiciones fuera de ruta.",
                )
            }
        }

        /** Trafico simulado: aplica penalizacion y ofrece una alternativa punteada. */
        fun ejecutarDesvio() {
            viewModelScope.launch { simularDesvio() }
        }

        fun ejecutarTrafico() {
            viewModelScope.launch { simularTrafico() }
        }

        fun aplicarAlternativa() {
            viewModelScope.launch { elegirRutaAlternativa() }
        }

        suspend fun simularTrafico() {
            val actual = _estado.value
            val ruta = actual.ruta ?: return
            try {
                val resultado = simularTrafico(ruta, actual.posicion ?: ruta.planta)
                val (distancia, eta) = distanciaYEta(resultado.ruta, actual.posicion ?: ruta.planta)
                _estado.update {
                    it.copy(
                        ruta = resultado.ruta,
                        posicion = actual.posicion ?: ruta.planta,
                        distanciaSiguienteKm = distancia,
                        etaSiguienteMinutos = eta,
                        alternativa = resultado.alternativa,
                        ultimoRecalculo = resultado,
                        mensaje = "Trafico intenso simulado. Puedes elegir la ruta alternativa punteada.",
                    )
                }
            } catch (e: ErrorDominio) {
                _estado.update { it.copy(error = e.message) }
            }
        }

        suspend fun elegirRutaAlternativa() {
            val actual = _estado.value
            val alternativa = actual.alternativa ?: return
            val elegida = elegirAlternativa(alternativa)
            val (distancia, eta) = distanciaYEta(elegida, actual.posicion ?: elegida.planta)
            _estado.update {
                it.copy(
                    ruta = elegida,
                    posicion = actual.posicion ?: elegida.planta,
                    distanciaSiguienteKm = distancia,
                    etaSiguienteMinutos = eta,
                    alternativa = null,
                    ultimoRecalculo =
                        ResultadoRecalculo(
                            ruta = elegida,
                            motivo = MotivoCambio.ELECCION_ALTERNATIVA,
                            tiempoMs = 0L,
                            cumpleObjetivo = true,
                        ),
                    mensaje = "Ruta alternativa aplicada.",
                )
            }
        }

        fun cambiarConexion(conectado: Boolean) {
            viewModelScope.launch {
                try {
                    cambiarConexionUC(conectado)
                    _estado.update {
                        it.copy(
                            mensaje =
                                if (conectado) {
                                    "Conexión reactivada. Registros pendientes sincronizados."
                                } else {
                                    "Sin conexión, guardando localmente."
                                },
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(error = e.message) }
                }
            }
        }

        /** URI para abrir la ruta completa en Google Maps. */
        fun uriRutaCompleta(): String? {
            val ruta = _estado.value.ruta ?: return null
            if (ruta.pendientes.isEmpty()) return null
            val origen = _estado.value.posicion ?: ruta.planta
            return navegacion.uriGoogleMaps(ruta, origen)
        }

        fun consumirMensaje() = _estado.update { it.copy(error = null, mensaje = null) }

        override fun onCleared() {
            bucle?.cancel()
            seguimiento?.cancel()
            super.onCleared()
        }

        /** Actualiza el marcador con una lectura real del GPS. */
        private fun actualizarConUbicacion(coordenada: Coordenada) {
            val rutaInicial = _estado.value.ruta ?: return
            var rutaActual = rutaInicial
            val siguiente = rutaInicial.siguiente
            var distancia = 0.0
            if (siguiente != null) {
                distancia = routing.distanciaMetros(coordenada, siguiente.coordenada) / 1_000.0
                if (distancia <= UMBRAL_ENTREGA_METROS / 1_000.0) {
                    val entregadas =
                        rutaInicial.paradas.map { parada ->
                            if (parada.id == siguiente.id) parada.copy(estado = EstadoParada.ENTREGADA) else parada
                        }
                    rutaActual = rutaInicial.copy(paradas = entregadas)
                    viewModelScope.launch { marcarParada(rutaInicial.id, siguiente.id) }
                    distancia =
                        rutaActual.siguiente?.let { routing.distanciaMetros(coordenada, it.coordenada) / 1_000.0 } ?: 0.0
                }
            }
            val eta = ceil(distancia / ParametrosRuta.VELOCIDAD_URBANA_KMH * 60.0).toInt()
            _estado.update {
                it.copy(
                    ruta = rutaActual,
                    posicion = coordenada,
                    distanciaSiguienteKm = distancia,
                    etaSiguienteMinutos = eta,
                    mensaje =
                        if (siguiente != null && rutaActual.siguiente?.id != siguiente.id) {
                            "Parada entregada: ${siguiente.nombre}."
                        } else {
                            it.mensaje
                        },
                )
            }
        }

        private fun iniciarSeguimiento() {
            if (!_estado.value.enRecorrido) return
            if (!ubicacion.esReal) {
                iniciarBucle()
                return
            }
            if (seguimiento?.isActive == true) return
            bucle?.cancel()
            seguimiento =
                viewModelScope.launch {
                    ubicacion.observar().collect { actualizarConUbicacion(it) }
                }
        }

        private fun distanciaYEta(
            ruta: Ruta,
            posicion: Coordenada,
        ): Pair<Double, Int> {
            val siguiente = ruta.siguiente ?: return 0.0 to 0
            val distancia = routing.distanciaMetros(posicion, siguiente.coordenada) / 1_000.0
            val eta = ceil(distancia / ParametrosRuta.VELOCIDAD_URBANA_KMH * 60.0).toInt()
            return distancia to eta
        }

        private fun iniciarBucle() {
            bucle?.cancel()
            bucle =
                viewModelScope.launch {
                    temporizador
                        .ticks { INTERVALO_BASE_MS / _estado.value.velocidad.factor }
                        .collect { avanzarPaso() }
                }
        }

        private companion object {
            const val PASO_BASE_METROS = 80.0
            const val INTERVALO_BASE_MS = 400L
            const val UMBRAL_ENTREGA_METROS = 60.0
            const val DESVIO_GRADOS = 0.01
        }
    }
