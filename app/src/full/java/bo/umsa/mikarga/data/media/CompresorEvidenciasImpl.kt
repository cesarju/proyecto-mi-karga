package bo.umsa.mikarga.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import bo.umsa.mikarga.domain.service.CompresorEvidencias
import bo.umsa.mikarga.domain.service.EvidenciaComprimida
import bo.umsa.mikarga.domain.service.MuestreoImagen
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Comprime cada evidencia a JPEG antes de encolarla. El archivo resultante vive
 * en cache y se sube al bucket privado cuando WorkManager detecta conexion.
 */
@Singleton
class CompresorEvidenciasImpl
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : CompresorEvidencias {
        override suspend fun comprimir(uriLocal: String): EvidenciaComprimida? =
            withContext(Dispatchers.IO) {
                val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                abrir(uriLocal)?.use { BitmapFactory.decodeStream(it, null, limites) }
                if (limites.outWidth <= 0 || limites.outHeight <= 0) {
                    return@withContext null
                }
                val opciones =
                    BitmapFactory.Options().apply {
                        inSampleSize =
                            MuestreoImagen.calcularInSampleSize(limites.outWidth, limites.outHeight, LADO_MAXIMO)
                    }
                val bitmap = abrir(uriLocal)?.use { BitmapFactory.decodeStream(it, null, opciones) } ?: return@withContext null
                val bytes =
                    ByteArrayOutputStream().use { flujo ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPEG, flujo)
                        flujo.toByteArray()
                    }
                bitmap.recycle()
                val carpeta = File(context.cacheDir, "evidencias").apply { mkdirs() }
                val archivo = File(carpeta, "${UUID.randomUUID()}.jpg")
                archivo.writeBytes(bytes)
                EvidenciaComprimida(rutaLocal = archivo.absolutePath, bytes = bytes)
            }

        private fun abrir(uriLocal: String) =
            runCatching {
                val uri = Uri.parse(uriLocal)
                if (uri.scheme === null) File(uriLocal).inputStream() else context.contentResolver.openInputStream(uri)
            }.getOrNull()

        private companion object {
            const val LADO_MAXIMO = 1280
            const val CALIDAD_JPEG = 80
        }
    }
