package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.ConteoEntregas
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ReporteConductor
import bo.umsa.mikarga.domain.model.ReporteGeneral
import bo.umsa.mikarga.domain.model.ReporteRecorrido
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.EntregaRepository
import bo.umsa.mikarga.domain.repository.IncidenciaRepository
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.service.Reloj
import javax.inject.Inject

/** Agrega entregas, incidencias, rutas y usuarios en un reporte de gestion. */
@Suppress("LongParameterList")
class GenerarReporteUseCase
    @Inject
    constructor(
        private val entregas: EntregaRepository,
        private val incidencias: IncidenciaRepository,
        private val cargas: CargaRepository,
        private val pedidos: PedidoRepository,
        private val usuarios: UserRepository,
        private val rutas: RutaRepository,
        private val reloj: Reloj,
    ) {
        suspend operator fun invoke(): ReporteGeneral {
            val entregasActuales = entregas.listar()
            val incidenciasActuales = incidencias.listar()
            val cargasActuales = cargas.listar()
            val pedidosActuales = pedidos.listar()
            val usuariosPorId = usuarios.listarUsuarios().associateBy { it.id }
            val rutasPorCarga =
                cargasActuales
                    .mapNotNull { carga ->
                        rutas.obtener(carga.id)?.let { carga.id to it }
                    }.toMap()

            val conteos =
                ConteoEntregas(
                    completadas = entregasActuales.count { it.resultado == ResultadoEntrega.COMPLETA },
                    parciales = entregasActuales.count { it.resultado == ResultadoEntrega.PARCIAL },
                    fallidas = entregasActuales.count { it.resultado == ResultadoEntrega.FALLIDA },
                    pendientes =
                        calcularPendientes(
                            rutasPorCarga.values.toList(),
                            cargasActuales,
                            pedidosActuales,
                        ),
                )

            val recorridos =
                cargasActuales.map { carga ->
                    val ruta = rutasPorCarga[carga.id]
                    val nombre = carga.conductorId?.let { usuariosPorId[it]?.nombre }
                    ReporteRecorrido(
                        cargaId = carga.id,
                        conductorId = carga.conductorId.orEmpty(),
                        conductorNombre = nombre.takeUnless { it.isNullOrBlank() } ?: "Sin asignar",
                        distanciaKm = ruta?.distanciaTotalKm ?: 0.0,
                        duracionMinutos = ruta?.etaTotalMinutos ?: 0,
                        entregadas = entregasActuales.count { it.cargaId == carga.id },
                        totalParadas = ruta?.paradas?.size ?: carga.pedidoIds.size,
                    )
                }

            val conductores =
                recorridos
                    .groupBy { it.conductorId }
                    .map { (conductorId, items) ->
                        val cargaIds = items.map { it.cargaId }.toSet()
                        ReporteConductor(
                            conductorId = conductorId,
                            nombre = usuariosPorId[conductorId]?.nombre ?: items.first().conductorNombre,
                            completadas =
                                entregasActuales.count {
                                    it.cargaId in cargaIds && it.resultado == ResultadoEntrega.COMPLETA
                                },
                            parciales =
                                entregasActuales.count {
                                    it.cargaId in cargaIds && it.resultado == ResultadoEntrega.PARCIAL
                                },
                            incidencias = incidenciasActuales.count { it.cargaId in cargaIds },
                            distanciaKm = items.sumOf { it.distanciaKm },
                            duracionMinutos = items.sumOf { it.duracionMinutos },
                        )
                    }.sortedByDescending { it.completadas }

            return ReporteGeneral(
                conteos = conteos,
                recorridos = recorridos,
                conductores = conductores,
                distanciaTotalKm = recorridos.sumOf { it.distanciaKm },
                tiempoTotalMinutos = recorridos.sumOf { it.duracionMinutos },
                generadoEnEpochSegundos = reloj.ahoraEpochSegundos(),
            )
        }

        private fun calcularPendientes(
            rutas: List<Ruta>,
            cargas: List<Carga>,
            pedidos: List<Pedido>,
        ): Int {
            val enCarga = cargas.flatMap { it.pedidoIds }.toSet()
            val sinRuta = pedidos.count { it.estado == EstadoPedido.APROBADO && it.id !in enCarga }
            return rutas.sumOf { it.pendientes.size } + sinRuta
        }
    }
