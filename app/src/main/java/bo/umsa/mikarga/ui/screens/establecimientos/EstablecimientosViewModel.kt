package bo.umsa.mikarga.ui.screens.establecimientos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import bo.umsa.mikarga.domain.usecase.CambiarActivoEstablecimientoUseCase
import bo.umsa.mikarga.domain.usecase.GuardarEstablecimientoUseCase
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Formulario con campos de texto para coordenadas y selector de mapa. */
data class FormularioEstablecimiento(
    val id: String = "",
    val nombre: String = "",
    val tipo: TipoEstablecimiento = TipoEstablecimiento.TIENDA,
    val direccion: String = "",
    val latitud: String = "-16.5000",
    val longitud: String = "-68.1500",
) {
    val esEdicion: Boolean get() = id.isNotBlank()
}

data class ConfirmacionEstablecimiento(
    val establecimiento: Establecimiento,
    val activo: Boolean,
)

data class EstablecimientosUiState(
    val establecimientos: List<Establecimiento> = emptyList(),
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val formulario: FormularioEstablecimiento? = null,
    val errorFormulario: String? = null,
    val guardando: Boolean = false,
    val confirmacion: ConfirmacionEstablecimiento? = null,
)

/** Admin y logistica gestionan establecimientos con direccion y coordenadas. */
@HiltViewModel
class EstablecimientosViewModel
    @Inject
    constructor(
        private val listar: ListarEstablecimientosUseCase,
        private val guardar: GuardarEstablecimientoUseCase,
        private val cambiarActivo: CambiarActivoEstablecimientoUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(EstablecimientosUiState())
        val estado: StateFlow<EstablecimientosUiState> = _estado.asStateFlow()

        init {
            cargar()
        }

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    _estado.update { it.copy(establecimientos = listar(), cargando = false) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun abrirCrear() =
            _estado.update {
                it.copy(formulario = FormularioEstablecimiento(), errorFormulario = null, mensaje = null)
            }

        fun abrirEditar(establecimiento: Establecimiento) =
            _estado.update {
                it.copy(
                    formulario =
                        FormularioEstablecimiento(
                            id = establecimiento.id,
                            nombre = establecimiento.nombre,
                            tipo = establecimiento.tipo,
                            direccion = establecimiento.direccion,
                            latitud = establecimiento.latitud.toString(),
                            longitud = establecimiento.longitud.toString(),
                        ),
                    errorFormulario = null,
                    mensaje = null,
                )
            }

        fun cerrarFormulario() = _estado.update { it.copy(formulario = null, errorFormulario = null) }

        fun cambiarNombre(valor: String) = actualizarFormulario { it.copy(nombre = valor) }

        fun cambiarTipo(valor: TipoEstablecimiento) = actualizarFormulario { it.copy(tipo = valor) }

        fun cambiarDireccion(valor: String) = actualizarFormulario { it.copy(direccion = valor) }

        fun cambiarLatitud(valor: String) = actualizarFormulario { it.copy(latitud = valor) }

        fun cambiarLongitud(valor: String) = actualizarFormulario { it.copy(longitud = valor) }

        fun elegirCoordenadas(
            latitud: Double,
            longitud: Double,
        ) = actualizarFormulario {
            it.copy(latitud = "%.6f".format(latitud), longitud = "%.6f".format(longitud))
        }

        fun guardar() {
            val formulario = _estado.value.formulario ?: return
            if (_estado.value.guardando) {
                return
            }
            viewModelScope.launch {
                _estado.update { it.copy(guardando = true, errorFormulario = null) }
                try {
                    guardar(
                        Establecimiento(
                            id = formulario.id,
                            nombre = formulario.nombre,
                            tipo = formulario.tipo,
                            direccion = formulario.direccion,
                            latitud = formulario.latitud.toDoubleOrNull() ?: Double.NaN,
                            longitud = formulario.longitud.toDoubleOrNull() ?: Double.NaN,
                        ),
                    )
                    _estado.update {
                        it.copy(
                            guardando = false,
                            formulario = null,
                            mensaje =
                                if (formulario.esEdicion) {
                                    "Establecimiento actualizado."
                                } else {
                                    "Establecimiento creado."
                                },
                        )
                    }
                    refrescar()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(guardando = false, errorFormulario = e.message) }
                }
            }
        }

        fun solicitarCambioActivo(
            establecimiento: Establecimiento,
            activo: Boolean,
        ) = _estado.update { it.copy(confirmacion = ConfirmacionEstablecimiento(establecimiento, activo)) }

        fun cancelarCambioActivo() = _estado.update { it.copy(confirmacion = null) }

        fun confirmarCambioActivo() {
            val confirmacion = _estado.value.confirmacion ?: return
            viewModelScope.launch {
                try {
                    val actualizado = cambiarActivo(confirmacion.establecimiento.id, confirmacion.activo)
                    _estado.update { actual ->
                        actual.copy(
                            establecimientos =
                                actual.establecimientos.map { if (it.id == actualizado.id) actualizado else it },
                            confirmacion = null,
                            mensaje = if (confirmacion.activo) "Establecimiento activado." else "Establecimiento desactivado.",
                        )
                    }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(confirmacion = null, error = e.message) }
                }
            }
        }

        fun consumirMensaje() = _estado.update { it.copy(mensaje = null, error = null, errorFormulario = null) }

        private suspend fun refrescar() {
            try {
                _estado.update { it.copy(establecimientos = listar()) }
            } catch (e: ErrorDominio) {
                _estado.update { it.copy(error = e.message) }
            }
        }

        private inline fun actualizarFormulario(transform: (FormularioEstablecimiento) -> FormularioEstablecimiento) {
            _estado.update { actual ->
                val formulario = actual.formulario ?: return@update actual
                actual.copy(formulario = transform(formulario), errorFormulario = null)
            }
        }
    }
