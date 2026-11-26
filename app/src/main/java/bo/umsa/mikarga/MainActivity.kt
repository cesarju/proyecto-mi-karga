package bo.umsa.mikarga

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import bo.umsa.mikarga.ui.navigation.MiKargaNavHost
import bo.umsa.mikarga.ui.theme.MiKargaTheme
import dagger.hilt.android.AndroidEntryPoint

/** Actividad principal: hospeda el grafo de navegacion Compose. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MiKargaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MiKargaNavHost()
                }
            }
        }
    }
}
