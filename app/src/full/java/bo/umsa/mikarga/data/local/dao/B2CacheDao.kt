package bo.umsa.mikarga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import bo.umsa.mikarga.data.local.entity.B2CacheEntity

/** Acceso a la caché local de catalogos y cargas del flavor full. */
@Dao
interface B2CacheDao {
    @Query("SELECT json FROM b2_cache WHERE tipo = :tipo ORDER BY id ASC")
    suspend fun listar(tipo: String): List<String>

    @Query("SELECT json FROM b2_cache WHERE tipo = :tipo AND id = :id")
    suspend fun obtener(
        tipo: String,
        id: String,
    ): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(entrada: B2CacheEntity)

    @Query("DELETE FROM b2_cache WHERE tipo = :tipo")
    suspend fun limpiar(tipo: String)
}
