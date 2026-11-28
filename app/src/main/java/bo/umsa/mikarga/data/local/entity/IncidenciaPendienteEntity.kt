package bo.umsa.mikarga.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Cola offline de incidencias reportadas por el conductor. */
@Entity(
    tableName = "incidencias_pendientes",
    indices = [Index(value = ["client_id"], unique = true)],
)
data class IncidenciaPendienteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "client_id")
    val clientId: String,
    @ColumnInfo(name = "carga_id")
    val cargaId: String = "",
    @ColumnInfo(name = "ruta_id")
    val rutaId: String,
    val tipo: String,
    val severidad: String,
    val descripcion: String,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val estado: String = "pendiente",
    val intentos: Int = 0,
    @ColumnInfo(name = "creado_en")
    val creadoEn: Long = System.currentTimeMillis(),
)
