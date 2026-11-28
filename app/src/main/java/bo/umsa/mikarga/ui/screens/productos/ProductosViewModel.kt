package bo.umsa.mikarga.ui.screens.productos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.usecase.CambiarActivoProductoUseCase
import bo.umsa.mikarga.domain.usecase.GuardarProductoUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Formulario de alta y edicion de productos. */
data class FormularioProducto(
    val id: String = "",
    val nombre: String = "",
    val categoria: CategoriaProducto = CategoriaProducto.LECHE,
    val unidad: String = "unidad",
    val peso: String = "",
    val precio: String = "",
) {
    val esEdicion: Boolean get() = id.isNotBlank()
}

data class ConfirmacionProducto(
    val producto: Producto,
    val activo: Boolean,
)

/** Estado de la pantalla de catalogo. */
data class ProductosUiState(
    val productos: List<Producto> = emptyList(),
    val busqueda: String = "",
    val categoria: CategoriaProducto? = null,
    val cargando: Boolean = true,
    val error: String? = null,
    val mensaje: String? = null,
    val formulario: FormularioProducto? = null,
    val errorFormulario: String? = null,
    val guardando: Boolean = false,
    val confirmacion: ConfirmacionProducto? = null,
)

/** Lista, busca, crea, edita y habilita productos (admin gestiona). */
@HiltViewModel
class ProductosViewModel
    @Inject
    constructor(
        private val listar: ListarProductosUseCase,
        private val guardar: GuardarProductoUseCase,
        private val cambiarActivo: CambiarActivoProductoUseCase,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(ProductosUiState())
        val estado: StateFlow<ProductosUiState> = _estado.asStateFlow()

        init {
            cargar()
        }

        fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    _estado.update { it.copy(productos = listar(), cargando = false) }
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(cargando = false, error = e.message) }
                }
            }
        }

        fun cambiarBusqueda(valor: String) = _estado.update { it.copy(busqueda = valor) }

        fun cambiarFiltroCategoria(valor: CategoriaProducto?) = _estado.update { it.copy(categoria = valor) }

        fun abrirCrear() =
            _estado.update {
                it.copy(formulario = FormularioProducto(), errorFormulario = null, mensaje = null)
            }

        fun abrirEditar(producto: Producto) =
            _estado.update {
                it.copy(
                    formulario =
                        FormularioProducto(
                            id = producto.id,
                            nombre = producto.nombre,
                            categoria = producto.categoria,
                            unidad = producto.unidad,
                            peso = producto.pesoKg.toString(),
                            precio = producto.precioBs.toString(),
                        ),
                    errorFormulario = null,
                    mensaje = null,
                )
            }

        fun cerrarFormulario() = _estado.update { it.copy(formulario = null, errorFormulario = null) }

        fun cambiarNombre(valor: String) = actualizarFormulario { it.copy(nombre = valor) }

        fun cambiarCategoriaFormulario(valor: CategoriaProducto) = actualizarFormulario { it.copy(categoria = valor) }

        fun cambiarUnidad(valor: String) = actualizarFormulario { it.copy(unidad = valor) }

        fun cambiarPeso(valor: String) = actualizarFormulario { it.copy(peso = valor) }

        fun cambiarPrecio(valor: String) = actualizarFormulario { it.copy(precio = valor) }

        fun guardar() {
            val formulario = _estado.value.formulario ?: return
            if (_estado.value.guardando) {
                return
            }
            viewModelScope.launch {
                _estado.update { it.copy(guardando = true, errorFormulario = null) }
                try {
                    guardar(
                        Producto(
                            id = formulario.id,
                            nombre = formulario.nombre,
                            categoria = formulario.categoria,
                            unidad = formulario.unidad,
                            pesoKg = formulario.peso.toDoubleOrNull() ?: 0.0,
                            precioBs = formulario.precio.toDoubleOrNull() ?: 0.0,
                        ),
                    )
                    _estado.update {
                        it.copy(
                            guardando = false,
                            formulario = null,
                            mensaje = if (formulario.esEdicion) "Producto actualizado." else "Producto creado.",
                        )
                    }
                    refrescar()
                } catch (e: ErrorDominio) {
                    _estado.update { it.copy(guardando = false, errorFormulario = e.message) }
                }
            }
        }

        fun solicitarCambioActivo(
            producto: Producto,
            activo: Boolean,
        ) = _estado.update { it.copy(confirmacion = ConfirmacionProducto(producto, activo)) }

        fun cancelarCambioActivo() = _estado.update { it.copy(confirmacion = null) }

        fun confirmarCambioActivo() {
            val confirmacion = _estado.value.confirmacion ?: return
            viewModelScope.launch {
                try {
                    val actualizado = cambiarActivo(confirmacion.producto.id, confirmacion.activo)
                    _estado.update { actual ->
                        actual.copy(
                            productos =
                                actual.productos.map { if (it.id == actualizado.id) actualizado else it },
                            confirmacion = null,
                            mensaje = if (confirmacion.activo) "Producto habilitado." else "Producto deshabilitado.",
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
                _estado.update { it.copy(productos = listar()) }
            } catch (e: ErrorDominio) {
                _estado.update { it.copy(error = e.message) }
            }
        }

        private inline fun actualizarFormulario(transform: (FormularioProducto) -> FormularioProducto) {
            _estado.update { actual ->
                val formulario = actual.formulario ?: return@update actual
                actual.copy(formulario = transform(formulario), errorFormulario = null)
            }
        }
    }
