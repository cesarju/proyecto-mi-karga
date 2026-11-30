package bo.umsa.mikarga

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import bo.umsa.mikarga.ui.navigation.MiKargaNavHost
import bo.umsa.mikarga.ui.screens.tema.TemaViewModel
import bo.umsa.mikarga.ui.theme.MiKargaTheme
import dagger.hilt.android.AndroidEntryPoint

/** Actividad principal: hospeda el grafo de navegacion Compose. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val temaViewModel: TemaViewModel by viewModels()

    private val solicitarNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pedirPermisoNotificaciones()
        setContent {
            val modo by temaViewModel.modo.collectAsState()
            val sistemaOscuro = isSystemInDarkTheme()
            MiKargaTheme(darkTheme = modo.esOscuro(sistemaOscuro)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MiKargaNavHost()
                }
            }
        }
    }

    private fun pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return
        }
        val permitido =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (!permitido) {
            solicitarNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
