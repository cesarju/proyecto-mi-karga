package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.EventoCarga
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.domain.model.esActiva
import bo.umsa.mikarga.domain.reglas.CalculadoraPeso
import bo.umsa.mikarga.domain.reglas.MaquinaEstadosCarga
import bo.umsa.mikarga.domain.reglas.ValidarCapacidad
import bo.umsa.mikarga.domain.reglas.ValidarDobleAsignacion
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import javax.inject.Inject

/** Lista cargas para el filtro por estado. */
class ListarCargasUseCase
    @Inject
    constructor(
        private val repositorio: CargaRepository,
    ) {
        suspend operator fun invoke(): List<Carga> = repositorio.listar()
    }

/** Detalle de una carga del historial. */
class ObtenerCargaUseCase
    @Inject
    constructor(
        private val repositorio: CargaRepository,
    ) {
        suspend operator fun invoke(id: String): Carga? = repositorio.obtener(id)
    }

/** Conductores disponibles para asignar una carga. */
class ListarConductoresUseCase
    @Inject
    constructor(
        private val repositorio: UserRepository,
    ) {
        suspend operator fun invoke(): List<Usuario> =
            repositorio
                .listarUsuarios()
                .filter { it.rol == Rol.DRIVER && it.activo }
    }

/**
 * Crea una carga a partir de pedidos aprobados, valida capacidad y doble
 * asignacion, y recorre PENDING -> PREPARED -> ASSIGNED antes de guardarla.
 */
class CrearCargaUseCase
    @Inject
    constructor(
        private val cargas: CargaRepository,
        private val pedidos: PedidoRepository,
        private val productos: ProductoRepository,
        private val vehiculos: VehiculoRepository,
        private val usuarios: UserRepository,
        private val notificarAsignacion: NotificarAsignacionCargaUseCase,
    ) {
        suspend operator fun invoke(
            pedidoIds: List<String>,
            vehiculoId: String,
            conductorId: String,
        ): Carga {
            val seleccionados = validarSeleccion(pedidoIds, vehiculoId, conductorId)
            val pedidosElegidos = resolverPedidos(seleccionados)
            val vehiculo = resolverVehiculo(vehiculoId)
            val conductor = resolverConductor(conductorId)
            validarRecursos(pedidosElegidos, vehiculo, conductor.id)

            val ahora = ahoraEpochSegundos()
            val inicial =
                Carga(
                    id = nuevoId("car"),
                    pedidoIds = seleccionados,
                    vehiculoId = vehiculo.id,
                    conductorId = conductor.id,
                    estado = EstadoCarga.PENDING,
                    creadaEnEpochSegundos = ahora,
                    historial =
                        listOf(
                            EventoCarga(
                                EstadoCarga.PENDING,
                                ahora,
                                "Carga creada con ${seleccionados.size} pedidos aprobados.",
                            ),
                        ),
                )
            val preparada = avanzar(inicial, EstadoCarga.PREPARED, ahora, "Pedidos preparados.")
            val asignada =
                avanzar(
                    preparada,
                    EstadoCarga.ASSIGNED,
                    ahora,
                    "Vehiculo ${vehiculo.placa} y conductor ${conductor.nombre} asignados.",
                )
            val guardada = cargas.crear(asignada)
            vehiculos.actualizar(vehiculo.copy(estado = EstadoVehiculo.ASIGNADO))
            notificarAsignacion(guardada, conductor.nombre)
            return guardada
        }

        private fun validarSeleccion(
            pedidoIds: List<String>,
            vehiculoId: String,
            conductorId: String,
        ): List<String> {
            val seleccionados = pedidoIds.distinct()
            if (seleccionados.isEmpty()) {
                throw ErrorDominio(CodigoError.VALIDACION, "Selecciona al menos un pedido aprobado.")
            }
            if (vehiculoId.isBlank() || conductorId.isBlank()) {
                throw ErrorDominio(CodigoError.VALIDACION, "Selecciona un vehiculo y un conductor.")
            }
            return seleccionados
        }

        private suspend fun resolverPedidos(seleccionados: List<String>): List<Pedido> {
            val porId = pedidos.listar().associateBy { it.id }
            val elegidos =
                seleccionados.map { id ->
                    porId[id]
                        ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "Uno de los pedidos seleccionados no existe.")
                }
            if (elegidos.any { it.estado != EstadoPedido.APROBADO }) {
                throw ErrorDominio(CodigoError.VALIDACION, "Solo se pueden agrupar pedidos aprobados.")
            }
            return elegidos
        }

        private suspend fun resolverVehiculo(vehiculoId: String): Vehiculo {
            val vehiculo =
                vehiculos.listar().firstOrNull { it.id == vehiculoId }
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "El vehiculo seleccionado no existe.")
            if (vehiculo.estado == EstadoVehiculo.FUERA_DE_SERVICIO) {
                throw ErrorDominio(CodigoError.VALIDACION, "El vehiculo esta fuera de servicio.")
            }
            return vehiculo
        }

        private suspend fun resolverConductor(conductorId: String): Usuario =
            usuarios.listarUsuarios().firstOrNull { it.id == conductorId && it.rol == Rol.DRIVER && it.activo }
                ?: throw ErrorDominio(CodigoError.VALIDACION, "Selecciona un conductor activo.")

        private suspend fun validarRecursos(
            pedidosElegidos: List<Pedido>,
            vehiculo: Vehiculo,
            conductorId: String,
        ) {
            val peso = CalculadoraPeso.pesoPedidos(pedidosElegidos, productos.listar())
            ValidarCapacidad.ejecutar(peso, vehiculo.capacidadKg)
            ValidarDobleAsignacion.ejecutar(cargas.listar(), vehiculo.id, conductorId)
        }

        private fun avanzar(
            carga: Carga,
            destino: EstadoCarga,
            ahora: Long,
            detalle: String,
        ): Carga {
            MaquinaEstadosCarga.validar(carga.estado, destino)
            return carga.copy(
                estado = destino,
                historial = carga.historial + EventoCarga(destino, ahora, detalle),
            )
        }
    }

/** Mueve una carga por la maquina de estados y libera el vehiculo al cerrarla. */
class CambiarEstadoCargaUseCase
    @Inject
    constructor(
        private val cargas: CargaRepository,
        private val vehiculos: VehiculoRepository,
    ) {
        suspend operator fun invoke(
            cargaId: String,
            destino: EstadoCarga,
        ): Carga {
            val carga =
                cargas.obtener(cargaId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la carga.")
            MaquinaEstadosCarga.validar(carga.estado, destino)
            val ahora = ahoraEpochSegundos()
            val actualizada =
                carga.copy(
                    estado = destino,
                    historial =
                        carga.historial +
                            EventoCarga(destino, ahora, "Estado cambiado a ${destino.etiqueta}."),
                )
            val guardada = cargas.actualizar(actualizada)
            if (destino == EstadoCarga.COMPLETED || destino == EstadoCarga.CANCELLED) {
                liberarVehiculo(carga.vehiculoId)
            }
            return guardada
        }

        private suspend fun liberarVehiculo(vehiculoId: String?) {
            if (vehiculoId == null) {
                return
            }
            val vehiculo = vehiculos.listar().firstOrNull { it.id == vehiculoId } ?: return
            vehiculos.actualizar(vehiculo.copy(estado = EstadoVehiculo.DISPONIBLE))
        }
    }

/** Carga activa asignada al conductor autenticado (solo lectura). */
class MiCargaUseCase
    @Inject
    constructor(
        private val repositorio: CargaRepository,
    ) {
        suspend operator fun invoke(conductorId: String): Carga? =
            repositorio
                .listar()
                .filter { it.conductorId == conductorId && it.estado.esActiva }
                .maxByOrNull { it.creadaEnEpochSegundos }
    }
