package bo.umsa.mikarga.core

/** Constantes globales de la aplicacion. */
object AppConstants {
    /** Intervalo de sincronizacion de datos pendientes (minutos). */
    const val SYNC_INTERVAL_MINUTES = 15L

    /** Intervalo de envio de posiciones GPS durante un recorrido activo (segundos). */
    const val GPS_INTERVAL_SECONDS = 30L

    /** Desvio en metros que se considera un cambio relevante de recorrido. */
    const val ROUTE_DEVIATION_METERS = 300.0

    /** Nombre de la base de datos local Room. */
    const val DATABASE_NAME = "mikarga.db"

    /** URL de respaldo cuando no hay SUPABASE_URL configurada en local.properties. */
    const val FALLBACK_BASE_URL = "https://example.supabase.co/"
}
