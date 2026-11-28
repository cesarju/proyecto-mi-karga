package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.model.Vehiculo

/** Datos iniciales del flavor demo, inspirados en el seed de Supabase. */
object DemoDatos {
    const val ADMIN_ID = "uid_admin_001"
    const val LOGISTICS_ID = "uid_logistics_001"
    const val DRIVER_ID = "uid_driver_001"
    const val DRIVER_NOMBRE = "Juan Quispe"
    const val STORE_ID = "10000000-0000-4000-8000-000000000001"
    const val STORE_USER_ID = "uid_store_001"
    const val STORE_USER_NOMBRE = "Responsable Sopocachi"

    val productos: List<Producto> =
        listOf(
            Producto("20000000-0000-4000-8000-000000000001", "Leche Entera 1 L", CategoriaProducto.LECHE, "litro", 1.03, 8.5),
            Producto("20000000-0000-4000-8000-000000000002", "Leche Descremada 1 L", CategoriaProducto.LECHE, "litro", 1.03, 8.2),
            Producto("20000000-0000-4000-8000-000000000003", "Yogurt Natural 1 kg", CategoriaProducto.YOGUR, "kg", 1.0, 12.0),
            Producto("20000000-0000-4000-8000-000000000004", "Yogurt de Frutilla 500 g", CategoriaProducto.YOGUR, "unidad", 0.52, 6.5),
            Producto("20000000-0000-4000-8000-000000000005", "Queso Fresco 500 g", CategoriaProducto.QUESO, "unidad", 0.55, 15.0),
            Producto("20000000-0000-4000-8000-000000000006", "Queso Andino 1 kg", CategoriaProducto.QUESO, "kg", 1.05, 28.0),
            Producto("20000000-0000-4000-8000-000000000007", "Mantequilla 250 g", CategoriaProducto.MANTEQUILLA, "unidad", 0.26, 9.0),
            Producto(
                "20000000-0000-4000-8000-000000000008",
                "Crema de Leche 200 ml",
                CategoriaProducto.CREMA,
                "unidad",
                0.21,
                4.5,
                activo = false,
            ),
        )

    val establecimientos: List<Establecimiento> =
        listOf(
            Establecimiento(
                "10000000-0000-4000-8000-000000000001",
                "Tienda Sopocachi",
                TipoEstablecimiento.TIENDA,
                "Av. 20 de Octubre, Sopocachi, La Paz",
                -16.5085,
                -68.129,
            ),
            Establecimiento(
                "10000000-0000-4000-8000-000000000002",
                "Supermercado Miraflores",
                TipoEstablecimiento.SUPERMERCADO,
                "Av. Saavedra, Miraflores, La Paz",
                -16.499,
                -68.117,
            ),
            Establecimiento(
                "10000000-0000-4000-8000-000000000003",
                "Tienda San Pedro",
                TipoEstablecimiento.TIENDA,
                "Calle 6 de Agosto, San Pedro, La Paz",
                -16.503,
                -68.143,
            ),
            Establecimiento(
                "10000000-0000-4000-8000-000000000004",
                "Distribuidora Satelite",
                TipoEstablecimiento.DISTRIBUIDORA,
                "Av. Satelite, Ciudad Satelite, El Alto",
                -16.522,
                -68.17,
            ),
            Establecimiento(
                "10000000-0000-4000-8000-000000000005",
                "Supermercado Rio Seco",
                TipoEstablecimiento.SUPERMERCADO,
                "Av. Rio Seco, El Alto",
                -16.52,
                -68.21,
            ),
        )

    val tiendas: List<Tienda> = establecimientos.map { Tienda(it.id, it.nombre) }

    val vehiculos: List<Vehiculo> =
        listOf(
            Vehiculo("30000000-0000-4000-8000-000000000001", "1234-ABC", "Mitsubishi Fuso Canter", 1500.0),
            Vehiculo("30000000-0000-4000-8000-000000000002", "5678-DEF", "Isuzu NPR", 2500.0),
            Vehiculo("30000000-0000-4000-8000-000000000003", "9012-GHI", "Hino 300", 3500.0),
        )

    val usuarios: List<Usuario> =
        listOf(
            Usuario(ADMIN_ID, "Administrador MiKarga", "admin", "admin@mikarga.bo", Rol.ADMIN),
            Usuario(LOGISTICS_ID, "Logistica PIL Andina", "logistica", "logistica@mikarga.bo", Rol.LOGISTICS),
            Usuario(DRIVER_ID, DRIVER_NOMBRE, "jquispe", "juan.quispe@mikarga.bo", Rol.DRIVER),
            Usuario("uid_driver_002", "Maria Choque", "mchoque", "maria.choque@mikarga.bo", Rol.DRIVER),
            Usuario("uid_driver_003", "Carlos Mamani", "cmamani", "carlos.mamani@mikarga.bo", Rol.DRIVER),
            Usuario(STORE_USER_ID, STORE_USER_NOMBRE, "tienda_sopocachi", "sopocachi@mikarga.bo", Rol.STORE, STORE_ID),
            Usuario(
                "uid_store_002",
                "Responsable Miraflores",
                "tienda_miraflores",
                "miraflores@mikarga.bo",
                Rol.STORE,
                "10000000-0000-4000-8000-000000000002",
            ),
            Usuario(
                "uid_store_003",
                "Responsable San Pedro",
                "tienda_san_pedro",
                "sanpedro@mikarga.bo",
                Rol.STORE,
                "10000000-0000-4000-8000-000000000003",
            ),
        )

    val pedidos: List<Pedido> =
        listOf(
            Pedido(
                id = "ped-demo-001",
                storeId = STORE_ID,
                items =
                    listOf(
                        item(productos[0], 40),
                        item(productos[4], 20),
                    ),
                estado = EstadoPedido.APROBADO,
                creadoEnEpochSegundos = 1_760_000_000L,
                aprobadoEnEpochSegundos = 1_760_000_600L,
            ),
            Pedido(
                id = "ped-demo-002",
                storeId = STORE_ID,
                items = listOf(item(productos[2], 30)),
                estado = EstadoPedido.SOLICITUD,
                creadoEnEpochSegundos = 1_760_010_000L,
            ),
            Pedido(
                id = "ped-demo-003",
                storeId = "10000000-0000-4000-8000-000000000002",
                items = listOf(item(productos[1], 25)),
                estado = EstadoPedido.SOLICITUD,
                creadoEnEpochSegundos = 1_760_020_000L,
            ),
        )

    private fun item(
        producto: Producto,
        cantidad: Int,
    ): ItemPedido =
        ItemPedido(
            productoId = producto.id,
            nombreProducto = producto.nombre,
            cantidad = cantidad,
            pesoUnitarioKg = producto.pesoKg,
        )
}
