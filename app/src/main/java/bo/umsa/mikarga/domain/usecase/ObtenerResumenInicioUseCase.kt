package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ResumenInicio
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.model.esActiva
import javax.inject.Inject

/** Arma el resumen de la pantalla de inicio con los casos de uso existentes (solo lectura). */
class ObtenerResumenInicioUseCase
    @Inject
    constructor(
        private val miCarga: MiCargaUseCase,
        private val obtenerRuta: ObtenerRutaUseCase,
        private val listarPedidos: ListarPedidosUseCase,
        private val listarMisPedidos: ListarMisPedidosUseCase,
        private val listarCargas: ListarCargasUseCase,
        private val listarRutasActivas: ListarRutasActivasUseCase,
    ) {
        suspend operator fun invoke(usuario: Usuario): ResumenInicio =
            when (usuario.rol) {
                Rol.DRIVER -> resumenConductor(usuario)
                Rol.STORE -> resumenTienda(usuario)
                Rol.ADMIN, Rol.LOGISTICS -> resumenOperacion()
            }

        private suspend fun resumenConductor(usuario: Usuario): ResumenInicio.Conductor {
            val carga = miCarga(usuario.id)
            val ruta = carga?.let { obtenerRuta(it.id) }
            val total = ruta?.paradas?.size ?: 0
            return ResumenInicio.Conductor(
                carga = carga,
                paradasTotal = total,
                paradasEntregadas = total - (ruta?.pendientes?.size ?: 0),
                siguienteParada = ruta?.siguiente?.nombre,
            )
        }

        private suspend fun resumenOperacion(): ResumenInicio.Operacion =
            ResumenInicio.Operacion(
                pedidosPorAprobar = listarPedidos().count { it.estado == EstadoPedido.SOLICITUD },
                cargasActivas = listarCargas().count { it.estado.esActiva },
                rutasEnCurso = listarRutasActivas().size,
            )

        private suspend fun resumenTienda(usuario: Usuario): ResumenInicio.Tienda {
            val pedidos = usuario.storeId?.let { listarMisPedidos(it) }.orEmpty()
            return ResumenInicio.Tienda(
                ultimoPedido = pedidos.maxByOrNull { it.creadoEnEpochSegundos },
                pedidosEnCurso = pedidos.count { it.estado in ESTADOS_EN_CURSO },
                porConfirmar = pedidos.count { it.estado in ListarPedidosEntregadosUseCase.ESTADOS_ENTREGADOS },
            )
        }

        private companion object {
            val ESTADOS_EN_CURSO = setOf(EstadoPedido.SOLICITUD, EstadoPedido.APROBADO)
        }
    }
