package bo.umsa.mikarga.ui.screens.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.usecase.CerrarSesionUseCase
import bo.umsa.mikarga.domain.usecase.ObservarSesionUseCase
import bo.umsa.mikarga.domain.usecase.RestaurarSesionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado global de sesion que decide que grafo mostrar. */
sealed interface EstadoSesion {
    data object Inicializando : EstadoSesion

    data object SinSesion : EstadoSesion

    data class ConSesion(
        val sesion: Sesion,
    ) : EstadoSesion
}

@HiltViewModel
class SessionViewModel
    @Inject
    constructor(
        private val restaurarSesion: RestaurarSesionUseCase,
        private val observarSesion: ObservarSesionUseCase,
        private val cerrarSesion: CerrarSesionUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow<EstadoSesion>(EstadoSesion.Inicializando)
        val estado: StateFlow<EstadoSesion> = _estado.asStateFlow()

        init {
            viewModelScope.launch {
                val restaurada =
                    try {
                        restaurarSesion()
                    } catch (_: ErrorDominio) {
                        null
                    }
                _estado.value =
                    if (restaurada != null) {
                        EstadoSesion.ConSesion(restaurada)
                    } else {
                        EstadoSesion.SinSesion
                    }

                observarSesion().collect { sesion ->
                    _estado.value =
                        if (sesion != null) {
                            EstadoSesion.ConSesion(sesion)
                        } else {
                            EstadoSesion.SinSesion
                        }
                }
            }
        }

        fun cerrarSesion() {
            viewModelScope.launch { cerrarSesion.invoke() }
        }
    }
