package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.local.dao.B2CacheDao
import bo.umsa.mikarga.data.local.entity.B2CacheEntity
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.domain.model.Sesion
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockWebServer
import retrofit2.Retrofit

internal val jsonPruebas =
    Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

/** Construye el contrato Retrofit apuntando al servidor de pruebas. */
internal fun crearApi(servidor: MockWebServer): MiKargaApi =
    Retrofit
        .Builder()
        .baseUrl(servidor.url("/").toString())
        .addConverterFactory(jsonPruebas.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(MiKargaApi::class.java)

/** DAO de caché en memoria para pruebas unitarias sin instrumentacion Android. */
internal class B2CacheDaoMemoria : B2CacheDao {
    private val entradas = LinkedHashMap<Pair<String, String>, B2CacheEntity>()

    override suspend fun listar(tipo: String): List<String> =
        entradas.values
            .filter { it.tipo == tipo }
            .map { it.json }

    override suspend fun obtener(
        tipo: String,
        id: String,
    ): String? = entradas[tipo to id]?.json

    override suspend fun guardar(entrada: B2CacheEntity) {
        entradas[entrada.tipo to entrada.id] = entrada
    }

    override suspend fun limpiar(tipo: String) {
        val aBorrar = entradas.filterKeys { it.first == tipo }.keys
        aBorrar.forEach { entradas.remove(it) }
    }
}

/** Sesion en memoria para probar decisiones de rol en los repositorios. */
internal class SesionMemoria : SessionStore {
    private val _sesion = MutableStateFlow<Sesion?>(null)
    override val sesion: StateFlow<Sesion?> = _sesion

    override fun leer(): Sesion? = _sesion.value

    override fun guardar(sesion: Sesion) {
        _sesion.value = sesion
    }

    override fun limpiar() {
        _sesion.value = null
    }
}
