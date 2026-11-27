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

    /** Base de Firebase Auth (Identity Toolkit). */
    const val FIREBASE_IDENTITY_BASE_URL = "https://identitytoolkit.googleapis.com/"

    /** Endpoint de refresco de tokens de Firebase. */
    const val FIREBASE_TOKEN_BASE_URL = "https://securetoken.googleapis.com/v1/token"

    /** Columnas del perfil que se leen de Supabase. */
    const val PERFIL_SELECT = "id,name,username,email,role,store_id,active"
}
