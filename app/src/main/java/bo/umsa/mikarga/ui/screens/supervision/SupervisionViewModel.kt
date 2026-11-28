package bo.umsa.mikarga.ui.screens.supervision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ConductorActivo
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.reglas.InterpoladorRuta
import bo.umsa.mikarga.domain.service.RoutingService
import bo.umsa.mikarga.domain.service.SupervisionRemota
import bo.umsa.mikarga.domain.service.SupervisionRemotaVacia
import bo.umsa.mikarga.domain.service.TemporizadorSimulacion
import bo.umsa.mikarga.domain.usecase.ListarConductoresUseCase
import bo.umsa.mikarga.domain.usecase.ListarRutasActivasUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.ceil

/** Un conductor activo con su posicion simulada y su ruta vigente. */
data class ConductorSupervision(
    val conductorId: String,
    val nombre: String,
    val ruta: Ruta,
    val posicion: Coordenada,
    val distanciaRecorridaKm: Double,
    val distanciaSiguienteKm: Double,
    val etaMinutos: Int,
    val cargaId: String = "",
    val etaRemota: String? = null,
    val siguienteParadaRemotaId: String = "",
) {
    val siguiente: ParadaRuta? get() = ruta.siguiente

    val entregadas: Int get() = ruta.paradas.count { it.estado == EstadoParada.ENTREGADA }

    val estadoRuta: String
        get() =
            when {
                ruta.pendientes.isEmpty() -> "Finalizada"
                ruta.paradas.any { it.estado == EstadoParada.EN_CURSO } -> "En curso"
                else -> "Planificada"
            }
}

/** Estado de la pantalla de supervision logistica. */
data class SupervisionUiState(
    val conductores: List<ConductorSupervision> = emptyList(),
    val seleccionadoId: String? = null,
    val cargando: Boolean = true,
    val error: String? = null,
) {
    val seleccionado: ConductorSupervision?
        get() = conductores.firstOrNull { it.conductorId == seleccionadoId }

    val activos: Int get() = conductores.size
}

/** Supervisor de rutas activas: tres conductores moviendose a la vez en la demo. */
@HiltViewModel
class SupervisionViewModel
    @Inject
    constructor(
        private val listarRutas: ListarRutasActivasUseCase,
        private val listarConductores: ListarConductoresUseCase,
        private val routing: RoutingService,
        private val temporizador: TemporizadorSimulacion,
        private val supervisionRemota: SupervisionRemota = SupervisionRemotaVacia,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(SupervisionUiState())
        val estado: StateFlow<SupervisionUiState> = _estado.asStateFlow()

        private var bucle: Job? = null
        private var bucleRemoto: Job? = null
        private var rutasConocidas: List<Ruta> = emptyList()

        fun inicializar() {
            if (bucle != null) return
            viewModelScope.launch {
                try {
                    val nombres =
                        listarConductores()
                            .associate { it.id to it.nombre }
                    val rutas = listarRutas()
                    rutasConocidas = rutas
                    val activos =
                        rutas.map { ruta ->
                            val posicion = ruta.planta
                            construir(ruta, posicion, 0.0, nombres[ruta.conductorId].orEmpty())
                        }
                    val remotos = supervisionRemota.conductoresActivos()
                    val visibles = if (remotos.isEmpty()) activos else remotos.aSupervision(rutas)
                    _estado.update { it.copy(conductores = visibles, cargando = false) }
                    iniciarBucle()
                    if (remotos.isNotEmpty()) iniciarBucleRemoto()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        /**
         * Polling corto: cada 15 s se refrescan carga, parada y ETA del backend.
         * Solo se usa cuando el flavor full devuelve conductores reales.
         */
        private fun iniciarBucleRemoto() {
            bucleRemoto?.cancel()
            bucleRemoto =
                viewModelScope.launch {
                    temporizador.ticks { SupervisionRemota.INTERVALO_MS }.collect {
                        val remotos = supervisionRemota.conductoresActivos()
                        if (remotos.isNotEmpty()) {
                            _estado.update { it.copy(conductores = remotos.aSupervision(rutasConocidas)) }
                        }
                    }
                }
        }

        private fun List<ConductorActivo>.aSupervision(rutas: List<Ruta>): List<ConductorSupervision> =
            map { activo ->
                val ruta =
                    rutas.firstOrNull { it.id == activo.rutaId || it.cargaId == activo.cargaId }
                        ?: rutas.firstOrNull { it.conductorId == activo.conductorId }
                if (ruta === null) {
                    ConductorSupervision(
                        conductorId = activo.conductorId,
                        nombre = activo.nombre.ifBlank { activo.conductorId },
                        ruta =
                            Ruta(
                                id = activo.rutaId,
                                cargaId = activo.cargaId,
                                conductorId = activo.conductorId,
                                planta = Coordenada(0.0, 0.0),
                                paradas = emptyList(),
                                distanciaTotalKm = 0.0,
                                etaTotalMinutos = 0,
                                trazado = emptyList(),
                                actualizadaEnEpochSegundos = 0L,
                                version = activo.version,
                            ),
                        posicion = Coordenada(0.0, 0.0),
                        distanciaRecorridaKm = 0.0,
                        distanciaSiguienteKm = 0.0,
                        etaMinutos = 0,
                        cargaId = activo.cargaId,
                        etaRemota = activo.eta,
                        siguienteParadaRemotaId = activo.siguienteParadaId,
                    )
                } else {
                    val base = construir(ruta, ruta.planta, 0.0, activo.nombre)
                    base.copy(
                        ruta = base.ruta.copy(version = activo.version),
                        cargaId = activo.cargaId.ifBlank { ruta.cargaId },
                        etaRemota = activo.eta,
                        siguienteParadaRemotaId = activo.siguienteParadaId,
                    )
                }
            }

        /** Avanza un paso de todos los conductores activos a la vez. */
        fun avanzarPaso() {
            _estado.update { estado ->
                estado.copy(
                    conductores =
                        estado.conductores
                            .map { conductor ->
                                val totalMetros = InterpoladorRuta.distanciaTotalMetros(conductor.ruta)
                                val distanciaKm =
                                    (conductor.distanciaRecorridaKm + PASO_METROS / 1_000.0)
                                        .coerceAtMost(totalMetros / 1_000.0)
                                val posicion = InterpoladorRuta.puntoEn(conductor.ruta, distanciaKm * 1_000.0)
                                val ruta = entregarSiCorresponde(conductor.ruta, posicion)
                                construir(ruta, posicion, distanciaKm, conductor.nombre)
                            }.filter { it.ruta.activa },
                )
            }
        }

        fun seleccionar(conductorId: String) = _estado.update { it.copy(seleccionadoId = conductorId) }

        fun consumirError() = _estado.update { it.copy(error = null) }

        override fun onCleared() {
            bucle?.cancel()
            bucleRemoto?.cancel()
            super.onCleared()
        }

        private fun entregarSiCorresponde(
            ruta: Ruta,
            posicion: Coordenada,
        ): Ruta {
            val siguiente = ruta.siguiente ?: return ruta
            if (routing.distanciaMetros(posicion, siguiente.coordenada) > UMBRAL_ENTREGA_METROS) return ruta
            return ruta.copy(
                paradas =
                    ruta.paradas.map { parada ->
                        if (parada.id == siguiente.id) parada.copy(estado = EstadoParada.ENTREGADA) else parada
                    },
            )
        }

        private fun construir(
            ruta: Ruta,
            posicion: Coordenada,
            distanciaKm: Double,
            nombre: String,
        ): ConductorSupervision {
            val siguiente = ruta.siguiente
            val distancia = siguiente?.let { routing.distanciaMetros(posicion, it.coordenada) / 1_000.0 } ?: 0.0
            val eta = ceil(distancia / ParametrosRuta.VELOCIDAD_URBANA_KMH * 60.0).toInt()
            return ConductorSupervision(
                conductorId = ruta.conductorId,
                nombre = nombre.ifBlank { ruta.conductorId },
                ruta = ruta,
                posicion = posicion,
                distanciaRecorridaKm = distanciaKm,
                distanciaSiguienteKm = distancia,
                etaMinutos = eta,
            )
        }

        private fun iniciarBucle() {
            bucle?.cancel()
            bucle =
                viewModelScope.launch {
                    temporizador.ticks { INTERVALO_MS }.collect { avanzarPaso() }
                }
        }

        private companion object {
            const val PASO_METROS = 60.0
            const val INTERVALO_MS = 500L
            const val UMBRAL_ENTREGA_METROS = 60.0
        }
    }
