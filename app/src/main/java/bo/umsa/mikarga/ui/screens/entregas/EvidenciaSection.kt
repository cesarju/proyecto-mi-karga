package bo.umsa.mikarga.ui.screens.entregas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.ui.theme.Dimens

/** Adjuntos de la entrega: camara, galeria o imagen de ejemplo del flavor demo. */
@Composable
fun EvidenciaSection(
    evidencias: List<EvidenciaEntrega>,
    alAgregar: (EvidenciaEntrega) -> Unit,
    alQuitar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var camaraNoDisponible by remember { mutableStateOf(false) }
    val camara =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            camaraNoDisponible = bitmap == null
            if (bitmap != null) {
                alAgregar(EvidenciaEntrega(TipoEvidencia.FOTO_CAMARA, "camera://evidence/${System.currentTimeMillis()}"))
            }
        }
    val galeria =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                alAgregar(EvidenciaEntrega(TipoEvidencia.IMAGEN, uri.toString()))
            }
        }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.S)) {
        Text(stringResource(R.string.entrega_evidencias_titulo), style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.S)) {
            Button(onClick = { camara.launch(null) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(Dimens.Icono))
                Text(stringResource(R.string.entrega_tomar_foto), modifier = Modifier.padding(start = Dimens.S))
            }
            OutlinedButton(onClick = { galeria.launch(TIPO_IMAGEN) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(Dimens.Icono))
                Text(stringResource(R.string.entrega_elegir_imagen), modifier = Modifier.padding(start = Dimens.S))
            }
        }
        TextButton(
            onClick = {
                alAgregar(EvidenciaEntrega(TipoEvidencia.IMAGEN_EJEMPLO, "ejemplo://entrega/${System.currentTimeMillis()}"))
            },
        ) { Text(stringResource(R.string.entrega_imagen_ejemplo)) }
        if (camaraNoDisponible) {
            Text(
                text = stringResource(R.string.entrega_camara_no_disponible),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        evidencias.forEachIndexed { indice, evidencia ->
            FilaEvidencia(evidencia) { alQuitar(indice) }
        }
    }
}

@Composable
private fun FilaEvidencia(
    evidencia: EvidenciaEntrega,
    alQuitar: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.S),
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.AreaTactil),
    ) {
        Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Dimens.Icono),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(evidencia.tipo.etiqueta, style = MaterialTheme.typography.titleSmall)
            Text(
                text = evidencia.referencia,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = alQuitar) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.entrega_quitar_evidencia))
        }
    }
}

private const val TIPO_IMAGEN = "image/*"
