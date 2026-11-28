package bo.umsa.mikarga.data.local.entity

import androidx.room.Entity

/** Entrada generica de caché B2: un JSON por tipo y identificador. */
@Entity(
    tableName = "b2_cache",
    primaryKeys = ["tipo", "id"],
)
data class B2CacheEntity(
    val tipo: String,
    val id: String,
    val json: String,
    val actualizadoEn: Long,
)
