package bo.umsa.mikarga.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import bo.umsa.mikarga.domain.model.Sesion
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sesion persistida con EncryptedSharedPreferences (AES-256-GCM para valores,
 * AES-256-SIV para claves). La clave maestra vive en el Android Keystore.
 */
@Singleton
class EncryptedSessionStore
    private constructor(
        private val crearPreferencias: () -> SharedPreferences,
        private val json: Json,
    ) : SessionStore {
        @Inject
        constructor(
            @ApplicationContext context: Context,
            json: Json,
        ) : this({ crearPreferenciasAndroid(context.applicationContext) }, json)

        // Costura de prueba: SharedPreferences en memoria sin Android Keystore.
        internal constructor(
            preferencias: SharedPreferences,
            json: Json,
        ) : this({ preferencias }, json)

        private val preferencias: SharedPreferences by lazy { crearPreferencias() }

        @Volatile
        private var cache: Sesion? = null

        @Volatile
        private var cargado: Boolean = false

        private val _sesion = MutableStateFlow<Sesion?>(null)
        override val sesion: StateFlow<Sesion?> = _sesion.asStateFlow()

        @Synchronized
        override fun leer(): Sesion? {
            if (!cargado) {
                cache = leerDeDisco()
                cargado = true
            }
            return cache
        }

        @Synchronized
        override fun guardar(sesion: Sesion) {
            preferencias.edit().putString(CLAVE_SESION, json.encodeToString(Sesion.serializer(), sesion)).apply()
            cache = sesion
            cargado = true
            _sesion.value = sesion
        }

        @Synchronized
        override fun limpiar() {
            preferencias.edit().remove(CLAVE_SESION).apply()
            cache = null
            cargado = true
            _sesion.value = null
        }

        private fun leerDeDisco(): Sesion? {
            val crudo = preferencias.getString(CLAVE_SESION, null) ?: return null
            return try {
                json.decodeFromString(Sesion.serializer(), crudo)
            } catch (_: SerializationException) {
                null
            }
        }

        private companion object {
            const val NOMBRE_ARCHIVO = "mikarga_sesion_cifrada"
            const val CLAVE_SESION = "sesion"

            fun crearPreferenciasAndroid(contexto: Context): SharedPreferences =
                try {
                    val masterKey =
                        MasterKey
                            .Builder(contexto)
                            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                            .build()
                    EncryptedSharedPreferences.create(
                        contexto,
                        NOMBRE_ARCHIVO,
                        masterKey,
                        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                    )
                } catch (e: GeneralSecurityException) {
                    Timber.e(e, "No se pudo abrir el almacenamiento cifrado de sesion")
                    throw e
                } catch (e: IOException) {
                    Timber.e(e, "No se pudo abrir el almacenamiento cifrado de sesion")
                    throw e
                }
        }
    }
