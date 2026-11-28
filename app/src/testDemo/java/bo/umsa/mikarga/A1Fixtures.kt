package bo.umsa.mikarga

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EventoCarga
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import bo.umsa.mikarga.domain.model.Vehiculo

/** Datos compartidos por las pruebas de la fase A1. */
object A1Fixtures {
    const val PRODUCTO_ID = "prod-leche"
    const val VEHICULO_ID = "veh-001"
    const val PEDIDO_ID = "ped-001"
    const val CONDUCTOR_ID = "uid_driver_001"

    val leche =
        Producto(
            id = PRODUCTO_ID,
            nombre = "Leche Entera 1 L",
            categoria = CategoriaProducto.LECHE,
            unidad = "litro",
            pesoKg = 1.0,
            precioBs = 8.5,
        )

    val yogurt =
        Producto(
            id = "prod-yogur",
            nombre = "Yogurt Natural 1 kg",
            categoria = CategoriaProducto.YOGUR,
            unidad = "kg",
            pesoKg = 1.0,
            precioBs = 12.0,
        )

    val lecheInactiva = leche.copy(id = "prod-inactivo", nombre = "Crema de Leche", activo = false)

    val tienda =
        Establecimiento(
            id = Fixtures.TIENDA_ID,
            nombre = "Tienda Sopocachi",
            tipo = TipoEstablecimiento.TIENDA,
            direccion = "Av. 20 de Octubre",
            latitud = -16.5085,
            longitud = -68.129,
        )

    val vehiculo =
        Vehiculo(
            id = VEHICULO_ID,
            placa = "1234-ABC",
            modelo = "Mitsubishi Canter",
            capacidadKg = 100.0,
        )

    val pedidoAprobado =
        Pedido(
            id = PEDIDO_ID,
            storeId = Fixtures.TIENDA_ID,
            items = listOf(ItemPedido(PRODUCTO_ID, leche.nombre, 10, leche.pesoKg)),
            estado = EstadoPedido.APROBADO,
            creadoEnEpochSegundos = 1_000L,
            aprobadoEnEpochSegundos = 1_010L,
        )

    val pedidoSolicitud =
        pedidoAprobado.copy(
            estado = EstadoPedido.SOLICITUD,
            aprobadoEnEpochSegundos = null,
        )

    fun carga(
        id: String = "car-001",
        estado: EstadoCarga = EstadoCarga.ASSIGNED,
        pedidoIds: List<String> = listOf(PEDIDO_ID),
        vehiculoId: String? = VEHICULO_ID,
        conductorId: String? = CONDUCTOR_ID,
        creadaEnEpochSegundos: Long = 2_000L,
    ): Carga =
        Carga(
            id = id,
            pedidoIds = pedidoIds,
            vehiculoId = vehiculoId,
            conductorId = conductorId,
            estado = estado,
            creadaEnEpochSegundos = creadaEnEpochSegundos,
            historial = listOf(EventoCarga(estado, creadaEnEpochSegundos, "Prueba")),
        )
}
