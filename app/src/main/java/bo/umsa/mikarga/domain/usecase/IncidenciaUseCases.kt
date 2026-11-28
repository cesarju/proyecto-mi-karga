package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.ResultadoRegistroIncidencia
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.model.TipoNotificacion
import bo.umsa.mikarga.domain.repository.IncidenciaRepository
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.service.AnaliticaEventos
import bo.umsa.mikarga.domain.service.AnaliticaEventosVacio
import bo.umsa.mikarga.domain.service.EventosAnalitica
import bo.umsa.mikarga.domain.service.NotificationService
import bo.umsa.mikarga.domain.service.Reloj
import javax.inject.Inject

/** Lista de incidencias para supervisión. */
class ListarIncidenciasUseCase
    @Inject
    constructor(
        private val repositorio: IncidenciaRepository,
    ) {
        suspend operator fun invoke(): List<Incidencia> = repositorio.listar()
    }

/** Incidencias de una carga concreta. */
class ListarIncidenciasPorCargaUseCase
    @Inject
    constructor(
        private val repositorio: IncidenciaRepository,
    ) {
        suspend operator fun invoke(cargaId: String): List<Incidencia> = repositorio.listarPorCarga(cargaId)
    }

/** Guarda una incidencia, avisa a logistica y recalcula si es grave. */
@Suppress("LongParameterList")
class RegistrarIncidenciaUseCase
    @Inject
    constructor(
        private val incidencias: IncidenciaRepository,
        private val rutas: RutaRepository,
        private val recalcular: RecalcularRutaUseCase,
        private val notificador: NotificationService,
        private val reloj: Reloj,
        private val analitica: AnaliticaEventos = AnaliticaEventosVacio(),
    ) {
        suspend operator fun invoke(
            cargaId: String,
            paradaId: String?,
            tipo: TipoIncidencia,
            severidad: SeveridadIncidencia,
            descripcion: String,
            reportadaPor: String,
            rutaId: String? = null,
        ): ResultadoRegistroIncidencia {
            val texto = descripcion.trim()
            if (texto.isEmpty()) {
                throw ErrorDominio(CodigoError.VALIDACION, "Describe la incidencia reportada.")
            }
            val ahora = reloj.ahoraEpochSegundos()
            val ruta = rutas.obtener(cargaId)
            val posicion =
                ruta?.paradas?.firstOrNull { it.id == paradaId }?.coordenada
                    ?: ruta?.siguiente?.coordenada
                    ?: ruta?.planta
            val incidencia =
                Incidencia(
                    id = "inc-$cargaId-$ahora",
                    cargaId = cargaId,
                    paradaId = paradaId,
                    tipo = tipo,
                    severidad = severidad,
                    descripcion = texto,
                    reportadaPor = reportadaPor,
                    creadaEnEpochSegundos = ahora,
                    rutaId = rutaId ?: ruta?.id.orEmpty(),
                    latitud = posicion?.latitud,
                    longitud = posicion?.longitud,
                )
            val guardada = incidencias.guardar(incidencia)
            analitica.registrarEvento(
                EventosAnalitica.INCIDENCIA_REGISTRADA,
                mapOf(
                    "incidencia_id" to guardada.id,
                    "carga_id" to cargaId,
                    "tipo" to tipo.name,
                    "severidad" to severidad.name,
                ),
            )
            notificador.mostrar(
                NotificacionApp(
                    id = "not-inc-${guardada.id}",
                    tipo = TipoNotificacion.INCIDENCIA,
                    titulo = "Incidencia reportada",
                    mensaje = "${tipo.etiqueta} (${severidad.etiqueta}): $texto",
                    pantalla = PantallaNotificacion.INCIDENCIAS,
                    entidadId = guardada.id,
                    creadaEnEpochSegundos = ahora,
                ),
            )
            if (!guardada.esGrave) {
                return ResultadoRegistroIncidencia(guardada)
            }
            val rutaGrave = ruta ?: return ResultadoRegistroIncidencia(guardada)
            val posicionGrave = posicion ?: return ResultadoRegistroIncidencia(guardada)
            val recalculo =
                recalcular(
                    ruta = rutaGrave,
                    posicion = posicionGrave,
                    motivo = MotivoCambio.INCIDENCIA_GRAVE,
                    incidenciaGrave = true,
                )
            rutas.guardar(recalculo.ruta)
            return ResultadoRegistroIncidencia(guardada, recalculo)
        }
    }
