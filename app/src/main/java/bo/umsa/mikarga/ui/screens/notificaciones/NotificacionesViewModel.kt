package bo.umsa.mikarga.ui.screens.notificaciones

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.usecase.MarcarNotificacionLeidaUseCase
import bo.umsa.mikarga.domain.usecase.ObservarNotificacionesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de la bandeja in-app de notificaciones. */
data class NotificacionesUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val notificaciones: List<NotificacionApp> = emptyList(),
)

/** Observa la bandeja y marca avisos como leidos al abrirlos. */
@HiltViewModel
class NotificacionesViewModel
    @Inject
    constructor(
        private val observarNotificaciones: ObservarNotificacionesUseCase,
        private val marcarNotificacionLeida: MarcarNotificacionLeidaUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(NotificacionesUiState())
        val estado: StateFlow<NotificacionesUiState> = _estado.asStateFlow()

        init {
            viewModelScope.launch {
                observarNotificaciones().collect { notificaciones ->
                    _estado.update {
                        it.copy(
                            notificaciones = notificaciones,
                            cargando = false,
                            error = null,
                        )
                    }
                }
            }
        }

        fun marcarLeida(id: String) {
            viewModelScope.launch {
                try {
                    val actualizada = marcarNotificacionLeida(id)
                    _estado.update { actual ->
                        actual.copy(
                            notificaciones =
                                actual.notificaciones.map {
                                    if (it.id == actualizada.id) actualizada else it
                                },
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(error = e.message) }
                }
            }
        }

        fun limpiarError() {
            _estado.update { it.copy(error = null) }
        }
    }
