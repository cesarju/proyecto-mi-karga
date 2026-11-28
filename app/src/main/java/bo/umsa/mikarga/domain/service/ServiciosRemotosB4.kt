package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.ResultadoEntrega

/** Entrega del historial remoto con evidencias ya firmadas. */
data class EntregaRemota(
    val id: String,
    val cargaId: String?,
    val resultado: ResultadoEntrega,
    val creadaEnEpochSegundos: Long? = null,
    val establecimientoId: String? = null,
    val evidenciasUrl: List<String> = emptyList(),
)

/** Historial con URLs firmadas; la demo usa solo las entregas locales. */
interface HistorialEntregasRemoto {
    suspend fun listar(cargaId: String? = null): List<EntregaRemota>
}

object HistorialEntregasRemotoVacio : HistorialEntregasRemoto {
    override suspend fun listar(cargaId: String?): List<EntregaRemota> = emptyList()
}

/** Imagen comprimida lista para subir al bucket privado de evidencias. */
data class EvidenciaComprimida(
    val rutaLocal: String,
    val bytes: ByteArray,
    val mimeType: String = "image/jpeg",
)

/** Compresion previa a la subida; la demo no procesa archivos. */
interface CompresorEvidencias {
    suspend fun comprimir(uriLocal: String): EvidenciaComprimida?
}

/** Implementacion inerte del flavor demo. */
object CompresorEvidenciasVacio : CompresorEvidencias {
    override suspend fun comprimir(uriLocal: String): EvidenciaComprimida? = null
}

/**
 * Calcula el muestreo para no decodificar images mas grandes que el limite.
 * Funcion pura para poder verificarla con pruebas JVM sin Android.
 */
object MuestreoImagen {
    fun calcularInSampleSize(
        ancho: Int,
        alto: Int,
        limite: Int,
    ): Int {
        var muestra = 1
        val mayor = maxOf(ancho, alto)
        while (mayor / muestra > limite) {
            muestra *= 2
        }
        return muestra.coerceAtLeast(1)
    }
}
