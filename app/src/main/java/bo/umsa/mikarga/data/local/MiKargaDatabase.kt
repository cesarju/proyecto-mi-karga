package bo.umsa.mikarga.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import bo.umsa.mikarga.data.local.dao.PosicionDao
import bo.umsa.mikarga.data.local.entity.PosicionEntity

/** Base de datos local Room de MiKarga (offline-first). */
@Database(
    entities = [PosicionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class MiKargaDatabase : RoomDatabase() {
    abstract fun posicionDao(): PosicionDao
}
