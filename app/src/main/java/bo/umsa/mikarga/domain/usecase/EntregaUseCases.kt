package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.Entrega
import bo.umsa.mikarga.domain.model.EntregaResumen
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoSincronizacion
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.ResultadoRegistroEntrega
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.reglas.ValidadorEntrega
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.EntregaRepository
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.service.AnaliticaEventos
import bo.umsa.mikarga.domain.service.AnaliticaEventosVacio
import bo.umsa.mikarga.domain.service.EntregaRemota
import bo.umsa.mikarga.domain.service.EventosAnalitica
import bo.umsa.mikarga.domain.service.HistorialEntregasRemoto
import bo.umsa.mikarga.domain.service.HistorialEntregasRemotoVacio
import bo.umsa.mikarga.domain.service.Reloj
import javax.inject.Inject

/** Entregas registradas, util para reportes y bandeja de la tienda. */
class ListarEntregasUseCase
    @Inject
    constructor(
        private val repositorio: EntregaRepository,
    ) {
        suspend operator fun invoke(): List<Entrega> = repositorio.listar()
    }

/** Entregas de una carga concreta. */
class ListarEntregasPorCargaUseCase
    @Inject
    constructor(
        private val repositorio: EntregaRepository,
    ) {
        suspend operator fun invoke(cargaId: String): List<Entrega> = repositorio.listarPorCarga(cargaId)
    }

/** Filtros disponibles en el historial de logistica y administracion. */
data class FiltrosHistorialEntregas(
    val estado: ResultadoEntrega? = null,
    val conductorId: String? = null,
    val desdeEpochSegundos: Long? = null,
    val hastaEpochSegundos: Long? = null,
)

/** Historial enriquecido y filtrable por estado, conductor y fecha. */
@Suppress("LongParameterList")
class ListarHistorialEntregasUseCase
    @Inject
    constructor(
        private val entregas: EntregaRepository,
        private val cargas: CargaRepository,
        private val usuarios: UserRepository,
        private val establecimientos: EstablecimientoRepository,
        private val historialRemoto: HistorialEntregasRemoto = HistorialEntregasRemotoVacio,
    ) {
        suspend operator fun invoke(filtros: FiltrosHistorialEntregas = FiltrosHistorialEntregas()): List<EntregaResumen> {
            val cargaPorId = cargas.listar().associateBy { it.id }
            val usuarioPorId = usuarios.listarUsuarios().associateBy { it.id }
            val tiendaPorId = establecimientos.listar().associateBy { it.id }
            val remotas = historialRemoto.listar().associateBy { it.id }
            val locales = entregas.listar().filterNot { it.id in remotas }
            return (locales + remotas.values.map { it.aEntrega() })
                .distinctBy { it.id }
                .filter { entrega -> filtros.estado == null || entrega.resultado == filtros.estado }
                .filter { entrega ->
                    filtros.conductorId == null ||
                        cargaPorId[entrega.cargaId]?.conductorId == filtros.conductorId
                }.filter { entrega ->
                    (filtros.desdeEpochSegundos == null || entrega.confirmadaEnEpochSegundos >= filtros.desdeEpochSegundos) &&
                        (filtros.hastaEpochSegundos == null || entrega.confirmadaEnEpochSegundos <= filtros.hastaEpochSegundos)
                }.map { entrega ->
                    val carga = cargaPorId[entrega.cargaId]
                    val usuario = carga?.conductorId?.let { usuarioPorId[it] }
                    EntregaResumen(
                        entrega = entrega,
                        conductorId = carga?.conductorId.orEmpty(),
                        conductorNombre = usuario?.nombre ?: "Conductor no asignado",
                        establecimientoNombre =
                            tiendaPorId[entrega.establecimientoId]?.nombre ?: entrega.establecimientoId,
                    )
                }.sortedByDescending { it.entrega.confirmadaEnEpochSegundos }
        }

        private fun EntregaRemota.aEntrega() =
            Entrega(
                id = id,
                cargaId = cargaId.orEmpty(),
                paradaId = "",
                establecimientoId = establecimientoId.orEmpty(),
                resultado = resultado,
                cantidades = emptyList(),
                evidencias = emptyList(),
                firma = null,
                confirmadaEnEpochSegundos = creadaEnEpochSegundos ?: 0L,
                estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
                evidenciasUrl = evidenciasUrl,
            )
    }

/**
 * Cierra una parada con resultado, cantidades, evidencia e incidencia.
 * Toda transicion de parada, pedido y carga se decide aqui, nunca en la UI.
 */
@Suppress("LongParameterList")
class RegistrarEntregaUseCase
    @Inject
    constructor(
        private val rutas: RutaRepository,
        private val cargas: CargaRepository,
        private val pedidos: PedidoRepository,
        private val entregas: EntregaRepository,
        private val registrarIncidencia: RegistrarIncidenciaUseCase,
        private val cambiarEstadoCarga: CambiarEstadoCargaUseCase,
        private val reloj: Reloj,
        private val analitica: AnaliticaEventos = AnaliticaEventosVacio(),
    ) {
        suspend operator fun invoke(
            conductorId: String,
            rutaId: String,
            paradaId: String,
            solicitud: SolicitudRegistroEntrega,
        ): ResultadoRegistroEntrega {
            val contexto = contexto(conductorId, rutaId, paradaId)
            val ruta = contexto.ruta
            val parada = contexto.parada
            val carga = contexto.carga
            val pedido = contexto.pedido
            val resultado =
                solicitud.resultado
                    ?: throw ErrorDominio(CodigoError.VALIDACION, "Registra el resultado de la entrega.")
            val cantidades = resolverCantidades(resultado, solicitud.cantidades, pedido.items)
            val solicitudNormalizada = solicitud.copy(cantidades = cantidades, incidencia = null)
            ValidadorEntrega.ejecutar(pedido, pedido.items, solicitudNormalizada)

            val rutaMarcada =
                rutas.guardar(
                    ruta.copy(paradas = marcarEntregada(ruta.paradas, parada.id)),
                )
            // Unico punto de emision de parada_completada: la simulacion de GPS
            // marca paradas sin pasar por el cierre formal de la entrega.
            analitica.registrarEvento(
                EventosAnalitica.PARADA_COMPLETADA,
                mapOf(
                    "carga_id" to carga.id,
                    "ruta_id" to ruta.id,
                    "parada_id" to parada.id,
                    "resultado" to resultado.name,
                ),
            )

            val resultadoIncidencia =
                solicitud.incidencia?.let { incidencia ->
                    registrarIncidencia(
                        cargaId = carga.id,
                        paradaId = parada.id,
                        tipo = incidencia.tipo,
                        severidad = incidencia.severidad,
                        descripcion = incidencia.descripcion,
                        reportadaPor = conductorId,
                        rutaId = ruta.id,
                    )
                }

            val rutaEntregada =
                resultadoIncidencia?.recalculo?.ruta?.let { rutas.guardar(it) } ?: rutaMarcada
            val ahora = reloj.ahoraEpochSegundos()
            val entrega =
                entregas.guardar(
                    Entrega(
                        id = "ent-${carga.id}-${parada.id}",
                        cargaId = carga.id,
                        paradaId = parada.id,
                        establecimientoId = parada.establecimientoId,
                        resultado = resultado,
                        cantidades = cantidades,
                        evidencias = solicitud.evidencias,
                        firma = solicitud.firma,
                        incidenciaId = resultadoIncidencia?.incidencia?.id,
                        confirmadaEnEpochSegundos = ahora,
                    ),
                )
            pedidos.actualizar(pedido.copy(estado = estadoPedido(resultado)))
            val cargaCompletada = rutaEntregada.pendientes.isEmpty()
            if (cargaCompletada) {
                cambiarEstadoCarga(carga.id, EstadoCarga.COMPLETED)
                analitica.registrarEvento(
                    EventosAnalitica.RUTA_FINALIZADA,
                    mapOf("carga_id" to carga.id, "ruta_id" to ruta.id),
                )
            }
            return ResultadoRegistroEntrega(
                entrega = entrega,
                ruta = rutaEntregada,
                cargaCompletada = cargaCompletada,
                recalculo = resultadoIncidencia?.recalculo,
            )
        }

        private suspend fun contexto(
            conductorId: String,
            rutaId: String,
            paradaId: String,
        ): ContextoEntrega {
            val ruta =
                rutas.obtenerPorId(rutaId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la ruta.")
            validarConductor(ruta, conductorId)
            val parada = paradaDe(ruta, paradaId)
            val carga =
                cargas.obtener(ruta.cargaId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la carga.")
            validarRecorrido(carga)
            val pedido = pedidoDe(carga, parada)
            return ContextoEntrega(ruta, parada, carga, pedido)
        }

        private fun validarConductor(
            ruta: Ruta,
            conductorId: String,
        ) {
            if (ruta.conductorId != conductorId) {
                throw ErrorDominio(CodigoError.SIN_PERMISO, "Esa ruta no pertenece a este conductor.")
            }
        }

        private fun paradaDe(
            ruta: Ruta,
            paradaId: String,
        ): ParadaRuta {
            val parada =
                ruta.paradas.firstOrNull { it.id == paradaId }
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la parada.")
            if (parada.estado == EstadoParada.ENTREGADA) {
                throw ErrorDominio(CodigoError.VALIDACION, "Esta parada ya fue entregada.")
            }
            return parada
        }

        private fun validarRecorrido(carga: Carga) {
            if (carga.estado != EstadoCarga.IN_TRANSIT) {
                throw ErrorDominio(CodigoError.VALIDACION, "El recorrido no esta en curso.")
            }
        }

        private suspend fun pedidoDe(
            carga: Carga,
            parada: ParadaRuta,
        ): Pedido =
            pedidos
                .listar()
                .firstOrNull { it.id in carga.pedidoIds && it.storeId == parada.establecimientoId }
                ?: throw ErrorDominio(
                    CodigoError.NO_ENCONTRADO,
                    "No se encontro el pedido de esta parada.",
                )

        private data class ContextoEntrega(
            val ruta: Ruta,
            val parada: ParadaRuta,
            val carga: Carga,
            val pedido: Pedido,
        )

        private fun resolverCantidades(
            resultado: ResultadoEntrega,
            cantidades: List<CantidadEntregada>,
            items: List<ItemPedido>,
        ): List<CantidadEntregada> =
            when {
                cantidades.isNotEmpty() -> cantidades
                resultado == ResultadoEntrega.COMPLETA -> ValidadorEntrega.cantidadesCompletas(items)
                resultado == ResultadoEntrega.FALLIDA -> ValidadorEntrega.cantidadesFallidas(items)
                else -> emptyList()
            }

        private fun marcarEntregada(
            paradas: List<ParadaRuta>,
            paradaId: String,
        ): List<ParadaRuta> =
            paradas.map { parada ->
                if (parada.id == paradaId) parada.copy(estado = EstadoParada.ENTREGADA) else parada
            }

        private fun estadoPedido(resultado: ResultadoEntrega): EstadoPedido =
            when (resultado) {
                ResultadoEntrega.COMPLETA -> EstadoPedido.ENTREGADO
                ResultadoEntrega.PARCIAL -> EstadoPedido.ENTREGADO_PARCIAL
                ResultadoEntrega.FALLIDA -> EstadoPedido.ENTREGADO_FALLIDO
            }
    }
