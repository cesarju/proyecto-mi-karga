package bo.umsa.mikarga.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Entidad Room que representa una posicion GPS almacenada localmente. */
@Entity(tableName = "posiciones")
data class PosicionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cargaId: String,
    val latitud: Double,
    val longitud: Double,
    val timestamp: Long,
    val sincronizada: Boolean = false,
)
