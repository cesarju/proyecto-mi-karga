package bo.umsa.mikarga.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.data.local.MiKargaDatabase
import bo.umsa.mikarga.data.local.dao.EntregaPendienteDao
import bo.umsa.mikarga.data.local.dao.EvidenciaPendienteDao
import bo.umsa.mikarga.data.local.dao.IncidenciaPendienteDao
import bo.umsa.mikarga.data.local.dao.PosicionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Modulo Hilt de persistencia local (Room). */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    /** v2: client_id UUID por posicion para garantizar idempotencia en el servidor. */
    val MIGRATION_1_2 =
        object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE posiciones ADD COLUMN client_id TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE posiciones SET client_id = " +
                        "lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-4' || " +
                        "substr(lower(hex(randomblob(2))), 2) || '-a' || " +
                        "substr(lower(hex(randomblob(2))), 2) || '-' || lower(hex(randomblob(6)))",
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_posiciones_client_id ON posiciones (client_id)")
            }
        }

    /** v3: colas offline de entregas, evidencias e incidencias (FASE B4). */
    val MIGRATION_2_3 =
        object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS entregas_pendientes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        client_id TEXT NOT NULL,
                        carga_id TEXT NOT NULL,
                        parada_id TEXT NOT NULL,
                        establecimiento_id TEXT NOT NULL,
                        resultado TEXT NOT NULL,
                        receptor TEXT NOT NULL,
                        cantidades_json TEXT NOT NULL,
                        evidencias_json TEXT NOT NULL,
                        firma_json TEXT,
                        incidencia_json TEXT,
                        estado TEXT NOT NULL,
                        intentos INTEGER NOT NULL,
                        creado_en INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_entregas_pendientes_client_id " +
                        "ON entregas_pendientes (client_id)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS evidencias_pendientes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        client_id TEXT NOT NULL,
                        entrega_client_id TEXT NOT NULL,
                        tipo TEXT NOT NULL,
                        uri_local TEXT NOT NULL,
                        ruta_remota TEXT,
                        estado TEXT NOT NULL,
                        intentos INTEGER NOT NULL,
                        creado_en INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_evidencias_pendientes_client_id " +
                        "ON evidencias_pendientes (client_id)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_evidencias_pendientes_entrega_client_id " +
                        "ON evidencias_pendientes (entrega_client_id)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS incidencias_pendientes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        client_id TEXT NOT NULL,
                        carga_id TEXT NOT NULL DEFAULT '',
                        ruta_id TEXT NOT NULL,
                        tipo TEXT NOT NULL,
                        severidad TEXT NOT NULL,
                        descripcion TEXT NOT NULL,
                        latitud REAL,
                        longitud REAL,
                        estado TEXT NOT NULL,
                        intentos INTEGER NOT NULL,
                        creado_en INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_incidencias_pendientes_client_id " +
                        "ON incidencias_pendientes (client_id)",
                )
            }
        }

    @Provides
    @Singleton
    fun proporcionarBaseDatos(
        @ApplicationContext contexto: Context,
    ): MiKargaDatabase =
        Room
            .databaseBuilder(contexto, MiKargaDatabase::class.java, AppConstants.DATABASE_NAME)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun proporcionarPosicionDao(baseDatos: MiKargaDatabase): PosicionDao = baseDatos.posicionDao()

    @Provides
    fun proporcionarEntregaPendienteDao(baseDatos: MiKargaDatabase): EntregaPendienteDao = baseDatos.entregaPendienteDao()

    @Provides
    fun proporcionarEvidenciaPendienteDao(baseDatos: MiKargaDatabase): EvidenciaPendienteDao = baseDatos.evidenciaPendienteDao()

    @Provides
    fun proporcionarIncidenciaPendienteDao(baseDatos: MiKargaDatabase): IncidenciaPendienteDao = baseDatos.incidenciaPendienteDao()
}
