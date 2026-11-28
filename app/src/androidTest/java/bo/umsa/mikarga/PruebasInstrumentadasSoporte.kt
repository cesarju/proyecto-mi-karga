package bo.umsa.mikarga

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.repository.CargaRepository

/** Datos explicitos para no depender de clases exclusivas del flavor demo. */
internal const val USUARIO_ADMIN = "admin"
internal const val USUARIO_LOGISTICA = "logistica"
internal const val USUARIO_CONDUCTOR = "jquispe"
internal const val USUARIO_TIENDA = "tienda_sopocachi"
internal const val NOMBRE_ADMIN = "Administrador MiKarga"
internal const val NOMBRE_LOGISTICA = "Logistica PIL Andina"
internal const val NOMBRE_CONDUCTOR = "Juan Quispe"
internal const val NOMBRE_TIENDA = "Responsable Sopocachi"
internal const val CLAVE_DEMO = "demo123"

internal const val CONDUCTOR_ID = "uid_driver_001"
internal const val CARGA_ID = "car-demo-supervision-1"
internal const val PEDIDO_ID = "ped-demo-001"
internal const val VEHICULO_ID = "30000000-0000-4000-8000-000000000001"
internal const val PLACA_DEMO = "1234-ABC"

/** Carga asignada al conductor de la ruta sembrada, lista para iniciar recorrido. */
internal fun cargaAsignadaDemo(): Carga =
    Carga(
        id = CARGA_ID,
        pedidoIds = listOf(PEDIDO_ID),
        vehiculoId = VEHICULO_ID,
        conductorId = CONDUCTOR_ID,
        estado = EstadoCarga.ASSIGNED,
        creadaEnEpochSegundos = System.currentTimeMillis() / MILIS_SEGUNDO,
    )

internal suspend fun asegurarCargaAsignada(repositorio: CargaRepository) {
    if (repositorio.obtener(CARGA_ID) == null) {
        repositorio.crear(cargaAsignadaDemo())
    }
}

private const val MILIS_SEGUNDO = 1_000L
