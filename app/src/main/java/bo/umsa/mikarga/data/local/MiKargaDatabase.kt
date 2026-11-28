package bo.umsa.mikarga.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import bo.umsa.mikarga.data.local.dao.EntregaPendienteDao
import bo.umsa.mikarga.data.local.dao.EvidenciaPendienteDao
import bo.umsa.mikarga.data.local.dao.IncidenciaPendienteDao
import bo.umsa.mikarga.data.local.dao.PosicionDao
import bo.umsa.mikarga.data.local.entity.EntregaPendienteEntity
import bo.umsa.mikarga.data.local.entity.EvidenciaPendienteEntity
import bo.umsa.mikarga.data.local.entity.IncidenciaPendienteEntity
import bo.umsa.mikarga.data.local.entity.PosicionEntity

/** Base de datos local Room de MiKarga (offline-first). */
@Database(
    entities = [
        PosicionEntity::class,
        EntregaPendienteEntity::class,
        EvidenciaPendienteEntity::class,
        IncidenciaPendienteEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class MiKargaDatabase : RoomDatabase() {
    abstract fun posicionDao(): PosicionDao

    abstract fun entregaPendienteDao(): EntregaPendienteDao

    abstract fun evidenciaPendienteDao(): EvidenciaPendienteDao

    abstract fun incidenciaPendienteDao(): IncidenciaPendienteDao
}
