package bo.umsa.mikarga.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import bo.umsa.mikarga.ui.screens.home.HomeScreen

/** Grafo de navegacion principal de MiKarga. */
@Composable
fun MiKargaNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Destinos.HOME,
    ) {
        composable(Destinos.HOME) {
            HomeScreen()
        }
    }
}
