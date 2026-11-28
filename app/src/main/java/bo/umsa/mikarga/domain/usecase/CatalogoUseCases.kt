package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import javax.inject.Inject

/** Lista el catalogo completo (incluye deshabilitados para administracion). */
class ListarProductosUseCase
    @Inject
    constructor(
        private val repositorio: ProductoRepository,
    ) {
        suspend operator fun invoke(): List<Producto> = repositorio.listar()
    }

/** Crea o actualiza un producto validando peso, precio y datos obligatorios. */
class GuardarProductoUseCase
    @Inject
    constructor(
        private val repositorio: ProductoRepository,
    ) {
        suspend operator fun invoke(producto: Producto): Producto {
            val nombre = validarTexto(producto.nombre, "El nombre del producto")
            val unidad = validarTexto(producto.unidad, "La unidad")
            if (producto.pesoKg <= 0.0) {
                throw ErrorDominio(CodigoError.VALIDACION, "El peso por unidad debe ser mayor a cero.")
            }
            if (producto.precioBs < 0.0) {
                throw ErrorDominio(CodigoError.VALIDACION, "El precio no puede ser negativo.")
            }
            val normalizado = producto.copy(nombre = nombre, unidad = unidad)
            return if (producto.id.isBlank()) {
                repositorio.crear(normalizado.copy(id = nuevoId("prod")))
            } else {
                repositorio.actualizar(normalizado)
            }
        }
    }

/** Habilita o deshabilita un producto del catalogo. */
class CambiarActivoProductoUseCase
    @Inject
    constructor(
        private val repositorio: ProductoRepository,
    ) {
        suspend operator fun invoke(
            id: String,
            activo: Boolean,
        ): Producto = repositorio.cambiarActivo(id, activo)
    }

/** Lista los establecimientos. */
class ListarEstablecimientosUseCase
    @Inject
    constructor(
        private val repositorio: EstablecimientoRepository,
    ) {
        suspend operator fun invoke(): List<Establecimiento> = repositorio.listar()
    }

/** Crea o actualiza un establecimiento validando direccion y coordenadas. */
class GuardarEstablecimientoUseCase
    @Inject
    constructor(
        private val repositorio: EstablecimientoRepository,
    ) {
        suspend operator fun invoke(establecimiento: Establecimiento): Establecimiento {
            val nombre = validarTexto(establecimiento.nombre, "El nombre del establecimiento")
            val direccion = validarTexto(establecimiento.direccion, "La direccion")
            if (establecimiento.latitud !in LATITUD_MIN..LATITUD_MAX) {
                throw ErrorDominio(CodigoError.VALIDACION, "La latitud debe estar entre -90 y 90.")
            }
            if (establecimiento.longitud !in LONGITUD_MIN..LONGITUD_MAX) {
                throw ErrorDominio(CodigoError.VALIDACION, "La longitud debe estar entre -180 y 180.")
            }
            val normalizado = establecimiento.copy(nombre = nombre, direccion = direccion)
            return if (establecimiento.id.isBlank()) {
                repositorio.crear(normalizado.copy(id = nuevoId("est")))
            } else {
                repositorio.actualizar(normalizado)
            }
        }
    }

/** Activa o desactiva un establecimiento. */
class CambiarActivoEstablecimientoUseCase
    @Inject
    constructor(
        private val repositorio: EstablecimientoRepository,
    ) {
        suspend operator fun invoke(
            id: String,
            activo: Boolean,
        ): Establecimiento = repositorio.cambiarActivo(id, activo)
    }

/** Lista la flota. */
class ListarVehiculosUseCase
    @Inject
    constructor(
        private val repositorio: VehiculoRepository,
    ) {
        suspend operator fun invoke(): List<Vehiculo> = repositorio.listar()
    }

/** Crea o actualiza un vehiculo. La placa no se repite. */
class GuardarVehiculoUseCase
    @Inject
    constructor(
        private val repositorio: VehiculoRepository,
    ) {
        suspend operator fun invoke(vehiculo: Vehiculo): Vehiculo {
            val placa = validarTexto(vehiculo.placa, "La placa").uppercase()
            val modelo = validarTexto(vehiculo.modelo, "El modelo")
            if (vehiculo.capacidadKg <= 0.0) {
                throw ErrorDominio(CodigoError.VALIDACION, "La capacidad debe ser mayor a cero kilogramos.")
            }
            val duplicado =
                repositorio
                    .listar()
                    .any { it.placa.equals(placa, ignoreCase = true) && it.id != vehiculo.id }
            if (duplicado) {
                throw ErrorDominio(CodigoError.VALIDACION, "La placa $placa ya esta registrada.")
            }
            val normalizado = vehiculo.copy(placa = placa, modelo = modelo)
            return if (vehiculo.id.isBlank()) {
                repositorio.crear(normalizado.copy(id = nuevoId("veh")))
            } else {
                repositorio.actualizar(normalizado)
            }
        }
    }

/** Cambia el estado operativo de un vehiculo. */
class CambiarEstadoVehiculoUseCase
    @Inject
    constructor(
        private val repositorio: VehiculoRepository,
    ) {
        suspend operator fun invoke(
            id: String,
            estado: EstadoVehiculo,
        ): Vehiculo = repositorio.cambiarEstado(id, estado)
    }

internal fun validarTexto(
    valor: String,
    etiqueta: String,
): String {
    val limpio = valor.trim()
    if (limpio.isBlank()) {
        throw ErrorDominio(CodigoError.VALIDACION, "$etiqueta no puede estar vacio.")
    }
    return limpio
}

internal fun nuevoId(prefijo: String): String = "$prefijo-${System.currentTimeMillis()}-${contador.incrementAndGet()}"

private val contador =
    java.util.concurrent.atomic
        .AtomicLong(1)

private const val LATITUD_MIN = -90.0
private const val LATITUD_MAX = 90.0
private const val LONGITUD_MIN = -180.0
private const val LONGITUD_MAX = 180.0
