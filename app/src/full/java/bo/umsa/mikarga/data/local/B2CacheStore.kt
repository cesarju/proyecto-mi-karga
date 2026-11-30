package bo.umsa.mikarga.data.local

import bo.umsa.mikarga.data.local.dao.B2CacheDao
import bo.umsa.mikarga.data.local.entity.B2CacheEntity
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Serializa y deserializa los JSON guardados en la caché B2 de Room. */
@Singleton
class B2CacheStore
    @Inject
    constructor(
        private val dao: B2CacheDao,
        private val json: Json,
    ) {
        suspend fun <T> leerCatalogo(
            tipo: String,
            serializer: KSerializer<T>,
        ): List<T>? {
            val fila = dao.obtener(tipo, CATALOGO_ID) ?: return null
            return json.decodeFromString(ListSerializer(serializer), fila)
        }

        suspend fun <T> guardarCatalogo(
            tipo: String,
            serializer: KSerializer<T>,
            items: List<T>,
        ) {
            dao.limpiar(tipo)
            val contenido = json.encodeToString(ListSerializer(serializer), items)
            dao.guardar(B2CacheEntity(tipo, CATALOGO_ID, contenido, System.currentTimeMillis()))
        }

        suspend fun <T> leerItems(
            tipo: String,
            serializer: KSerializer<T>,
        ): List<T>? {
            val filas = dao.listar(tipo)
            if (filas.isEmpty()) {
                return null
            }
            return filas.map { json.decodeFromString(serializer, it) }
        }

        suspend fun <T> guardarItems(
            tipo: String,
            serializer: KSerializer<T>,
            items: List<T>,
            idDe: (T) -> String,
        ) {
            dao.limpiar(tipo)
            val ahora = System.currentTimeMillis()
            items.forEach { item ->
                val contenido = json.encodeToString(serializer, item)
                dao.guardar(B2CacheEntity(tipo, idDe(item), contenido, ahora))
            }
        }

        suspend fun <T> leerItem(
            tipo: String,
            id: String,
            serializer: KSerializer<T>,
        ): T? {
            val fila = dao.obtener(tipo, id) ?: return null
            return json.decodeFromString(serializer, fila)
        }

        suspend fun <T> guardarItem(
            tipo: String,
            id: String,
            serializer: KSerializer<T>,
            item: T,
        ) {
            val contenido = json.encodeToString(serializer, item)
            dao.guardar(B2CacheEntity(tipo, id, contenido, System.currentTimeMillis()))
        }

        companion object {
            const val TIPO_PRODUCTOS = "productos"
            const val TIPO_ESTABLECIMIENTOS = "establecimientos"
            const val TIPO_VEHICULOS = "vehiculos"
            const val TIPO_CARGAS = "cargas"
            const val TIPO_RUTAS = "rutas"
            private const val CATALOGO_ID = "catalogo"
        }
    }
