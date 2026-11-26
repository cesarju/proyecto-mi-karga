package bo.umsa.mikarga.ui.screens.home

import androidx.lifecycle.ViewModel
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.usecase.ObtenerRolesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Estado de la pantalla de inicio. */
data class HomeUiState(
    val roles: List<Rol> = emptyList(),
    val rolSeleccionado: Rol = Rol.ADMIN,
)

/** ViewModel de la pantalla de inicio. */
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val obtenerRoles: ObtenerRolesUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(HomeUiState())
        val estado: StateFlow<HomeUiState> = _estado.asStateFlow()

        init {
            _estado.value = HomeUiState(roles = obtenerRoles())
        }

        fun seleccionarRol(rol: Rol) {
            _estado.value = _estado.value.copy(rolSeleccionado = rol)
        }
    }
