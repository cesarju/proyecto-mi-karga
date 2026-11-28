package bo.umsa.mikarga.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.data.local.MiKargaDatabase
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

    @Provides
    @Singleton
    fun proporcionarBaseDatos(
        @ApplicationContext contexto: Context,
    ): MiKargaDatabase =
        Room
            .databaseBuilder(contexto, MiKargaDatabase::class.java, AppConstants.DATABASE_NAME)
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun proporcionarPosicionDao(baseDatos: MiKargaDatabase): PosicionDao = baseDatos.posicionDao()
}
