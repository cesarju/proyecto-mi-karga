package bo.umsa.mikarga.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Cola offline de confirmaciones de entrega esperando sincronizacion. */
@Entity(
    tableName = "entregas_pendientes",
    indices = [Index(value = ["client_id"], unique = true)],
)
data class EntregaPendienteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "client_id")
    val clientId: String,
    @ColumnInfo(name = "carga_id")
    val cargaId: String,
    @ColumnInfo(name = "parada_id")
    val paradaId: String,
    @ColumnInfo(name = "establecimiento_id")
    val establecimientoId: String,
    val resultado: String,
    val receptor: String,
    @ColumnInfo(name = "cantidades_json")
    val cantidadesJson: String,
    @ColumnInfo(name = "evidencias_json")
    val evidenciasJson: String,
    @ColumnInfo(name = "firma_json")
    val firmaJson: String?,
    @ColumnInfo(name = "incidencia_json")
    val incidenciaJson: String?,
    val estado: String = "pendiente",
    val intentos: Int = 0,
    @ColumnInfo(name = "creado_en")
    val creadoEn: Long = System.currentTimeMillis(),
)
