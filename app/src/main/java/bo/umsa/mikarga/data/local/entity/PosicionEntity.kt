package bo.umsa.mikarga.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Entidad Room que representa una posicion GPS almacenada localmente. */
@Entity(
    tableName = "posiciones",
    indices = [Index(value = ["client_id"], unique = true)],
)
data class PosicionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cargaId: String,
    val latitud: Double,
    val longitud: Double,
    val timestamp: Long,
    @ColumnInfo(name = "client_id")
    val clientId: String,
    val sincronizada: Boolean = false,
)
