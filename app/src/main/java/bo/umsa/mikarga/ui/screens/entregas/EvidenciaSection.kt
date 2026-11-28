package bo.umsa.mikarga.ui.screens.entregas

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.EvidenciaEntrega

/** Adjuntos de la entrega: camara, galeria o imagen de ejemplo del flavor demo. */
@Composable
fun EvidenciaSection(
    evidencias: List<EvidenciaEntrega>,
    alAgregarCamara: () -> Unit,
    alAgregarImagen: (Uri) -> Unit,
    alAgregarEjemplo: () -> Unit,
    alQuitar: (Int) -> Unit,
    modifier: Modifier = Modifier,
    alAgregarCamaraRef: (String) -> Unit = {},
    alAgregarImagenRef: (String) -> Unit = {},
) {
    var camaraNoDisponible by remember { mutableStateOf(false) }
    val camara =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap != null) {
                camaraNoDisponible = false
                alAgregarCamara()
                alAgregarCamaraRef("camera://evidence/${System.currentTimeMillis()}")
            } else {
                camaraNoDisponible = true
            }
        }
    val galeria =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                alAgregarImagen(uri)
                alAgregarImagenRef(uri.toString())
            }
        }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Evidencias", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { camara.launch(null) },
                modifier = Modifier.weight(1f),
            ) { Text("Tomar foto") }
            Button(
                onClick = { galeria.launch(TIPO_IMAGEN) },
                modifier = Modifier.weight(1f),
            ) { Text("Elegir imagen") }
        }
        TextButton(onClick = alAgregarEjemplo) { Text("Usar imagen de ejemplo") }
        if (camaraNoDisponible) {
            Text(
                text = "La cámara no está disponible; usa una imagen de ejemplo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        evidencias.forEachIndexed { indice, evidencia ->
            Card(
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(evidencia.tipo.etiqueta, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = evidencia.referencia,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = UNA_LINEA,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { alQuitar(indice) }) { Text("Quitar") }
                }
            }
        }
    }
}

private const val TIPO_IMAGEN = "image/*"
private const val UNA_LINEA = 1
