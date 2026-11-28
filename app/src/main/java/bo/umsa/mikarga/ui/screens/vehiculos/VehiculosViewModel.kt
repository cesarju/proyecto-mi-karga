package bo.umsa.mikarga.ui.screens.vehiculos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.domain.usecase.CambiarEstadoVehiculoUseCase
import bo.umsa.mikarga.domain.usecase.GuardarVehiculoUseCase
import bo.umsa.mikarga.domain.usecase.ListarVehiculosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Formulario de vehiculos; capacidad se captura como texto. */
data class FormularioVehiculo(
    val id: String = "",
    val placa: String = "",
    val modelo: String = "",
    val capacidad: String = "",
    val estado: EstadoVehiculo = EstadoVehiculo.DISPONIBLE,
) {
    val esEdicion: Boolean get() = id.isNotBlank()
}

data class ConfirmacionVehiculo(
    val vehiculo: Vehiculo,
    val estado: EstadoVehiculo,
)

data class VehiculosUiState(
    val vehiculos: List<Vehiculo> = emptyList(),
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val formulario: FormularioVehiculo? = null,
    val errorFormulario: String? = null,
    val guardando: Boolean = false,
    val confirmacion: ConfirmacionVehiculo? = null,
)

/** Admin y logistica gestionan la flota; el conductor solo consulta. */
@HiltViewModel
class VehiculosViewModel
    @Inject
    constructor(
        private val listar: ListarVehiculosUseCase,
        private val guardar: GuardarVehiculoUseCase,
        private val cambiarEstado: CambiarEstadoVehiculoUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(VehiculosUiState())
        val estado: StateFlow<VehiculosUiState> = _estado.asStateFlow()

        init {
            cargar()
        }

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    _estado.update { it.copy(vehiculos = listar(), cargando = false) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun abrirCrear() =
            _estado.update {
                it.copy(formulario = FormularioVehiculo(), errorFormulario = null, mensaje = null)
            }

        fun abrirEditar(vehiculo: Vehiculo) =
            _estado.update {
                it.copy(
                    formulario =
                        FormularioVehiculo(
                            id = vehiculo.id,
                            placa = vehiculo.placa,
                            modelo = vehiculo.modelo,
                            capacidad = vehiculo.capacidadKg.toString(),
                            estado = vehiculo.estado,
                        ),
                    errorFormulario = null,
                    mensaje = null,
                )
            }

        fun cerrarFormulario() = _estado.update { it.copy(formulario = null, errorFormulario = null) }

        fun cambiarPlaca(valor: String) = actualizarFormulario { it.copy(placa = valor) }

        fun cambiarModelo(valor: String) = actualizarFormulario { it.copy(modelo = valor) }

        fun cambiarCapacidad(valor: String) = actualizarFormulario { it.copy(capacidad = valor) }

        fun cambiarEstadoFormulario(valor: EstadoVehiculo) = actualizarFormulario { it.copy(estado = valor) }

        fun guardar() {
            val formulario = _estado.value.formulario ?: return
            if (_estado.value.guardando) {
                return
            }
            viewModelScope.launch {
                _estado.update { it.copy(guardando = true, errorFormulario = null) }
                try {
                    guardar(
                        Vehiculo(
                            id = formulario.id,
                            placa = formulario.placa,
                            modelo = formulario.modelo,
                            capacidadKg = formulario.capacidad.toDoubleOrNull() ?: 0.0,
                            estado = formulario.estado,
                        ),
                    )
                    _estado.update {
                        it.copy(
                            guardando = false,
                            formulario = null,
                            mensaje = if (formulario.esEdicion) "Vehiculo actualizado." else "Vehiculo creado.",
                        )
                    }
                    refrescar()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(guardando = false, errorFormulario = e.message) }
                }
            }
        }

        fun solicitarCambioEstado(
            vehiculo: Vehiculo,
            estado: EstadoVehiculo,
        ) = _estado.update { it.copy(confirmacion = ConfirmacionVehiculo(vehiculo, estado)) }

        fun cancelarCambioEstado() = _estado.update { it.copy(confirmacion = null) }

        fun confirmarCambioEstado() {
            val confirmacion = _estado.value.confirmacion ?: return
            viewModelScope.launch {
                try {
                    val actualizado = cambiarEstado(confirmacion.vehiculo.id, confirmacion.estado)
                    _estado.update { actual ->
                        actual.copy(
                            vehiculos = actual.vehiculos.map { if (it.id == actualizado.id) actualizado else it },
                            confirmacion = null,
                            mensaje = "Estado del vehiculo actualizado.",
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
                _estado.update { it.copy(vehiculos = listar()) }
            } catch (e: ErrorDominio) {
                _estado.update { it.copy(error = e.message) }
            }
        }

        private inline fun actualizarFormulario(transform: (FormularioVehiculo) -> FormularioVehiculo) {
            _estado.update { actual ->
                val formulario = actual.formulario ?: return@update actual
                actual.copy(formulario = transform(formulario), errorFormulario = null)
            }
        }
    }
