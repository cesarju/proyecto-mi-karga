package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Posicion
import bo.umsa.mikarga.domain.model.ResultadoPosicion
import bo.umsa.mikarga.domain.model.ResultadoRecalculo
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.model.TipoNotificacion
import bo.umsa.mikarga.domain.model.Tramo
import bo.umsa.mikarga.domain.reglas.DetectorCambiosRelevantes
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.PosicionRepository
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.repository.SimulacionRepository
import bo.umsa.mikarga.domain.service.AnaliticaEventos
import bo.umsa.mikarga.domain.service.AnaliticaEventosVacio
import bo.umsa.mikarga.domain.service.EventosAnalitica
import bo.umsa.mikarga.domain.service.NotificationService
import bo.umsa.mikarga.domain.service.Reloj
import bo.umsa.mikarga.domain.service.RemoteRoutingService
import bo.umsa.mikarga.domain.service.RoutingService
import javax.inject.Inject

/** Calcula la ruta de una carga y la persiste; reutilizable en preview y recorrido. */
class CalcularRutaUseCase
    @Inject
    constructor(
        private val cargas: CargaRepository,
        private val pedidos: PedidoRepository,
        private val establecimientos: EstablecimientoRepository,
        private val routing: RoutingService,
        private val remoto: RemoteRoutingService,
        private val rutas: RutaRepository,
    ) {
        suspend operator fun invoke(
            cargaId: String,
            velocidadKmH: Double = ParametrosRuta.VELOCIDAD_URBANA_KMH,
        ): Ruta {
            val carga =
                cargas.obtener(cargaId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la carga.")
            // Si logistica ya guardo la ruta, el conductor la reutiliza: sus
            // paradas tienen los IDs reales que esperan posiciones y entregas.
            val guardada = rutas.obtener(cargaId)
            if (guardada != null && guardada.paradas.isNotEmpty()) {
                return guardada
            }
            val tiendas =
                pedidos
                    .listar()
                    .filter { it.id in carga.pedidoIds }
                    .map { it.storeId }
                    .distinct()
            val paradas =
                establecimientos
                    .listar()
                    .filter { it.id in tiendas }
                    .map { origen ->
                        SolicitudParada(
                            establecimientoId = origen.id,
                            nombre = origen.nombre,
                            direccion = origen.direccion,
                            coordenada = Coordenada(origen.latitud, origen.longitud),
                        )
                    }
            if (paradas.isEmpty()) {
                throw ErrorDominio(CodigoError.VALIDACION, "La carga no tiene establecimientos para visitar.")
            }
            // B3: el motor remoto tiene prioridad; sin red se mantiene el local.
            val calculada =
                remoto.optimizar(
                    planta = ParametrosRuta.PLANTA,
                    paradas = paradas,
                )
                    ?: routing.calcular(
                        planta = ParametrosRuta.PLANTA,
                        paradas = paradas,
                        velocidadKmH = velocidadKmH,
                    )
            return rutas.guardar(
                calculada.copy(cargaId = carga.id, conductorId = carga.conductorId.orEmpty()),
            )
        }
    }

/** Obtiene la ruta vigente de una carga. */
class ObtenerRutaUseCase
    @Inject
    constructor(
        private val rutas: RutaRepository,
    ) {
        suspend operator fun invoke(cargaId: String): Ruta? = rutas.obtener(cargaId)
    }

/** Inicia el recorrido: valida la asignacion, calcula la ruta y pasa a IN_TRANSIT. */
class IniciarRecorridoUseCase
    @Inject
    constructor(
        private val cargas: CargaRepository,
        private val calcularRuta: CalcularRutaUseCase,
        private val cambiarEstado: CambiarEstadoCargaUseCase,
        private val analitica: AnaliticaEventos = AnaliticaEventosVacio(),
    ) {
        suspend operator fun invoke(
            cargaId: String,
            conductorId: String,
        ): Ruta {
            val carga =
                cargas.obtener(cargaId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la carga.")
            validarAsignacion(carga, conductorId)
            val ruta = calcularRuta(cargaId)
            cambiarEstado(cargaId, EstadoCarga.IN_TRANSIT)
            analitica.registrarEvento(
                EventosAnalitica.RUTA_INICIADA,
                mapOf("carga_id" to cargaId, "conductor_id" to conductorId),
            )
            return ruta
        }

        private fun validarAsignacion(
            carga: Carga,
            conductorId: String,
        ) {
            if (carga.conductorId != conductorId) {
                throw ErrorDominio(CodigoError.SIN_PERMISO, "Esa carga no esta asignada a este conductor.")
            }
            if (carga.estado != EstadoCarga.ASSIGNED) {
                throw ErrorDominio(CodigoError.VALIDACION, "Solo puedes iniciar una carga asignada.")
            }
        }
    }

/** Marca una parada como entregada sin alterar el orden de las demas. */
class MarcarParadaEntregadaUseCase
    @Inject
    constructor(
        private val rutas: RutaRepository,
    ) {
        suspend operator fun invoke(
            rutaId: String,
            paradaId: String,
        ): Ruta {
            val ruta =
                rutas.obtenerPorId(rutaId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la ruta.")
            val actualizadas =
                ruta.paradas.map { parada ->
                    if (parada.id == paradaId) parada.copy(estado = EstadoParada.ENTREGADA) else parada
                }
            return rutas.guardar(ruta.copy(paradas = actualizadas))
        }
    }

/** Recalcula midiendo el tiempo de computo; la alternativa se calcula aparte. */
@Suppress("LongParameterList")
class RecalcularRutaUseCase
    @Inject
    constructor(
        private val routing: RoutingService,
        private val remoto: RemoteRoutingService,
        private val reloj: Reloj,
        private val notificador: NotificationService,
        private val analitica: AnaliticaEventos = AnaliticaEventosVacio(),
    ) {
        suspend operator fun invoke(
            ruta: Ruta,
            posicion: Coordenada,
            motivo: MotivoCambio,
            penalizacion: PenalizacionTrafico? = null,
            alternativa: Boolean = false,
            historial: List<Coordenada> = emptyList(),
            incidenciaGrave: Boolean = false,
            cargaModificada: Boolean = false,
        ): ResultadoRecalculo {
            val inicio = reloj.ahoraMillis()
            val recalculada =
                remoto
                    .recalcular(
                        ruta = ruta,
                        posicion = posicion,
                        penalizacion = penalizacion,
                        alternativa = alternativa,
                        historial = historial,
                        incidenciaGrave = incidenciaGrave,
                        cargaModificada = cargaModificada,
                    )
                    ?: routing.recalcular(
                        ruta = ruta,
                        posicion = posicion,
                        velocidadKmH = ParametrosRuta.VELOCIDAD_URBANA_KMH,
                        penalizacion = penalizacion,
                        alternativa = alternativa,
                    )
            val tiempoMs = reloj.ahoraMillis() - inicio
            val otra =
                if (penalizacion == null || alternativa) {
                    null
                } else {
                    remoto
                        .recalcular(
                            ruta = ruta,
                            posicion = posicion,
                            penalizacion = penalizacion,
                            alternativa = true,
                            historial = historial,
                            incidenciaGrave = incidenciaGrave,
                            cargaModificada = cargaModificada,
                        )
                        ?: routing.recalcular(
                            ruta = ruta,
                            posicion = posicion,
                            velocidadKmH = ParametrosRuta.VELOCIDAD_URBANA_KMH,
                            penalizacion = penalizacion,
                            alternativa = true,
                        )
                }
            val resultado =
                ResultadoRecalculo(
                    ruta = recalculada,
                    motivo = motivo,
                    tiempoMs = tiempoMs,
                    cumpleObjetivo = tiempoMs <= ParametrosRuta.OBJETIVO_RECALCULO_MS,
                    alternativa = otra,
                )
            notificador.mostrar(
                NotificacionApp(
                    id = "not-recal-${recalculada.id}-${recalculada.version}",
                    tipo = TipoNotificacion.RECALCULO_CRITICO,
                    titulo = "Ruta recalculada",
                    mensaje = "Motivo: ${etiquetaMotivo(motivo)}. Toca para ver el nuevo recorrido.",
                    pantalla = PantallaNotificacion.RUTA,
                    entidadId = recalculada.cargaId,
                    creadaEnEpochSegundos = reloj.ahoraEpochSegundos(),
                ),
            )
            analitica.registrarEvento(
                EventosAnalitica.RECALCULO_RECIBIDO,
                mapOf(
                    "ruta_id" to recalculada.id,
                    "motivo" to motivo.name,
                    "cumple_objetivo" to resultado.cumpleObjetivo.toString(),
                ),
            )
            return resultado
        }

        private fun etiquetaMotivo(motivo: MotivoCambio): String =
            when (motivo) {
                MotivoCambio.DESVIO -> "desvío del vehículo"
                MotivoCambio.INCIDENCIA_GRAVE -> "incidencia grave"
                MotivoCambio.CAMBIO_CARGA -> "cambio en la carga"
                MotivoCambio.TRAFICO -> "tráfico en la ruta"
                MotivoCambio.ELECCION_ALTERNATIVA -> "ruta alternativa elegida"
            }
    }

/** Registra una posicion, detecta cambios y recalcula si corresponde. */
class RegistrarPosicionUseCase
    @Inject
    constructor(
        private val posiciones: PosicionRepository,
        private val rutas: RutaRepository,
        private val recalcular: RecalcularRutaUseCase,
        private val reloj: Reloj,
    ) {
        suspend operator fun invoke(
            ruta: Ruta,
            posicion: Coordenada,
            estado: EstadoDeteccion,
            incidenciaGrave: Boolean = false,
            cargaModificada: Boolean = false,
        ): ResultadoPosicion {
            posiciones.guardar(
                Posicion(
                    cargaId = ruta.cargaId,
                    latitud = posicion.latitud,
                    longitud = posicion.longitud,
                    timestamp = reloj.ahoraEpochSegundos(),
                ),
            )
            val deteccion =
                DetectorCambiosRelevantes.evaluar(
                    posicion = posicion,
                    ruta = ruta,
                    estado = estado,
                    incidenciaGrave = incidenciaGrave,
                    cargaModificada = cargaModificada,
                )
            val motivo = deteccion.motivo
            if (!deteccion.hayCambio || motivo == null) {
                return ResultadoPosicion(estado = deteccion.estado, deteccion = deteccion)
            }
            val resultado =
                recalcular(
                    ruta = ruta,
                    posicion = posicion,
                    motivo = motivo,
                    historial = estado.posicionAnterior?.let(::listOf) ?: emptyList(),
                    incidenciaGrave = incidenciaGrave,
                    cargaModificada = cargaModificada,
                )
            rutas.guardar(resultado.ruta)
            return ResultadoPosicion(
                estado = deteccion.estado,
                deteccion = deteccion,
                recalculo = resultado,
            )
        }
    }

/** Simula trafico intenso en el tramo hacia la siguiente parada. */
class SimularTraficoUseCase
    @Inject
    constructor(
        private val rutas: RutaRepository,
        private val recalcular: RecalcularRutaUseCase,
    ) {
        suspend operator fun invoke(
            ruta: Ruta,
            posicion: Coordenada,
        ): ResultadoRecalculo {
            val siguiente =
                ruta.siguiente
                    ?: throw ErrorDominio(CodigoError.VALIDACION, "No hay paradas pendientes.")
            val penalizacion =
                PenalizacionTrafico(
                    tramo = Tramo(posicion, siguiente.coordenada),
                    minutosExtra = 15,
                )
            val resultado =
                recalcular(
                    ruta = ruta,
                    posicion = posicion,
                    motivo = MotivoCambio.TRAFICO,
                    penalizacion = penalizacion,
                )
            rutas.guardar(resultado.ruta)
            return resultado
        }
    }

/** Aplica la ruta alternativa elegida por el usuario. */
class ElegirRutaAlternativaUseCase
    @Inject
    constructor(
        private val rutas: RutaRepository,
    ) {
        suspend operator fun invoke(alternativa: Ruta): Ruta = rutas.guardar(alternativa)
    }

/** Lista las rutas con paradas pendientes, para supervision. */
class ListarRutasActivasUseCase
    @Inject
    constructor(
        private val rutas: RutaRepository,
    ) {
        suspend operator fun invoke(): List<Ruta> = rutas.listarActivas().filter { it.activa }
    }

/** Conmuta el estado de conexion simulado. */
class CambiarConexionUseCase
    @Inject
    constructor(
        private val simulacion: SimulacionRepository,
    ) {
        suspend operator fun invoke(conectado: Boolean) {
            if (conectado) simulacion.recuperarConexion() else simulacion.perderConexion()
        }
    }
