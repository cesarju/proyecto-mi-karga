package bo.umsa.mikarga.ui.screens.rutas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.service.EstadoGps
import bo.umsa.mikarga.domain.service.RastreoGps
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de permisos/GPS para la pantalla explicativa previa al recorrido. */
@HiltViewModel
class GpsViewModel
    @Inject
    constructor(
        private val rastreo: RastreoGps,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(rastreo.estado())
        val estado: StateFlow<EstadoGps> = _estado.asStateFlow()

        fun permisos(): List<String> = rastreo.permisosNecesarios()

        fun refrescar() {
            _estado.value = rastreo.estado()
        }

        fun onResultadoPermisos(concedidos: Boolean) {
            rastreo.onResultadoPermisos(concedidos)
            refrescar()
        }

        /** No se inicia el servicio si el GPS esta apagado o faltan permisos. */
        fun iniciar(cargaId: String) {
            viewModelScope.launch {
                refrescar()
                if (_estado.value.listo) rastreo.iniciar(cargaId)
            }
        }

        fun detener() = rastreo.detener()
    }
