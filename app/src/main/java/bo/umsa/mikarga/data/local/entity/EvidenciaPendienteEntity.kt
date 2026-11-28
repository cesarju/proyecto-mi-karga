package bo.umsa.mikarga.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Evidencia comprimida en disco y esperando subida al bucket privado. La ruta
 * remota es `<uid>/<entrega_client_id>/<archivo>`.
 */
@Entity(
    tableName = "evidencias_pendientes",
    indices = [
        Index(value = ["client_id"], unique = true),
        Index(value = ["entrega_client_id"]),
    ],
)
data class EvidenciaPendienteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "client_id")
    val clientId: String,
    @ColumnInfo(name = "entrega_client_id")
    val entregaClientId: String,
    val tipo: String,
    @ColumnInfo(name = "uri_local")
    val uriLocal: String,
    @ColumnInfo(name = "ruta_remota")
    val rutaRemota: String? = null,
    val estado: String = "pendiente",
    val intentos: Int = 0,
    @ColumnInfo(name = "creado_en")
    val creadoEn: Long = System.currentTimeMillis(),
)
