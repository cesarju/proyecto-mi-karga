package bo.umsa.mikarga.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import bo.umsa.mikarga.data.local.dao.B2CacheDao
import bo.umsa.mikarga.data.local.entity.B2CacheEntity

/**
 * Base de datos de caché B2, separada de la base offline existente para no
 * modificar el flavor demo. Solo se inicializa en el flavor full.
 */
@Database(
    entities = [B2CacheEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class B2CacheDatabase : RoomDatabase() {
    abstract fun b2CacheDao(): B2CacheDao
}
