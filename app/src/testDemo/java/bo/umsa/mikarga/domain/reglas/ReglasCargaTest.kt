package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.ItemPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas puras de calculo de peso, capacidad y maquina de estados. */
class ReglasCargaTest {
    @Test
    fun `calcula el peso de las lineas de un pedido`() {
        val items =
            listOf(
                ItemPedido("p1", "Leche", 10, 1.0),
                ItemPedido("p2", "Queso", 4, 0.5),
            )

        assertEquals(12.0, CalculadoraPeso.pesoItems(items), DELTA)
    }

    @Test
    fun `calcula el peso de varios pedidos con el catalogo`() {
        val peso =
            CalculadoraPeso.pesoPedidos(
                listOf(A1Fixtures.pedidoAprobado),
                listOf(A1Fixtures.leche),
            )

        assertEquals(10.0, peso, DELTA)
    }

    @Test
    fun `acepta carga con peso menor o igual a la capacidad`() {
        ValidarCapacidad.ejecutar(100.0, 100.0)
        ValidarCapacidad.ejecutar(99.5, 100.0)
    }

    @Test
    fun `rechaza carga que supera la capacidad`() {
        val error =
            assertThrows(ErrorDominio::class.java) {
                ValidarCapacidad.ejecutar(100.5, 100.0)
            }

        assertEquals(CodigoError.VALIDACION, error.codigo)
        assertTrue(error.message.orEmpty().contains("supera la capacidad"))
    }

    @Test
    fun `detecta doble asignacion de vehiculo y conductor`() {
        val activa = A1Fixtures.carga(id = "car-activa")

        val porVehiculo =
            assertThrows(ErrorDominio::class.java) {
                ValidarDobleAsignacion.ejecutar(
                    cargas = listOf(activa),
                    vehiculoId = A1Fixtures.VEHICULO_ID,
                    conductorId = "otro-conductor",
                )
            }
        val porConductor =
            assertThrows(ErrorDominio::class.java) {
                ValidarDobleAsignacion.ejecutar(
                    cargas = listOf(activa),
                    vehiculoId = "otro-vehiculo",
                    conductorId = A1Fixtures.CONDUCTOR_ID,
                )
            }

        assertTrue(porVehiculo.message.orEmpty().contains("vehiculo"))
        assertTrue(porConductor.message.orEmpty().contains("conductor"))
    }

    @Test
    fun `ignora cargas inactivas y la carga excluida`() {
        val activa = A1Fixtures.carga(id = "car-activa")
        val cancelada = A1Fixtures.carga(id = "car-cancelada", estado = EstadoCarga.CANCELLED)

        ValidarDobleAsignacion.ejecutar(
            cargas = listOf(activa, cancelada),
            vehiculoId = A1Fixtures.VEHICULO_ID,
            conductorId = A1Fixtures.CONDUCTOR_ID,
            cargaIdExcluida = activa.id,
        )
    }

    @Test
    fun `valida las transiciones permitidas de una carga`() {
        assertTrue(MaquinaEstadosCarga.esTransicionValida(EstadoCarga.PENDING, EstadoCarga.PREPARED))
        assertTrue(MaquinaEstadosCarga.esTransicionValida(EstadoCarga.PREPARED, EstadoCarga.ASSIGNED))
        assertTrue(MaquinaEstadosCarga.esTransicionValida(EstadoCarga.ASSIGNED, EstadoCarga.IN_TRANSIT))
        assertTrue(MaquinaEstadosCarga.esTransicionValida(EstadoCarga.IN_TRANSIT, EstadoCarga.COMPLETED))
        assertFalse(MaquinaEstadosCarga.esTransicionValida(EstadoCarga.PENDING, EstadoCarga.IN_TRANSIT))
        assertFalse(MaquinaEstadosCarga.esTransicionValida(EstadoCarga.COMPLETED, EstadoCarga.CANCELLED))
    }

    @Test
    fun `informa el error de una transicion invalida`() {
        val error =
            assertThrows(ErrorDominio::class.java) {
                MaquinaEstadosCarga.validar(EstadoCarga.COMPLETED, EstadoCarga.PENDING)
            }

        assertEquals(CodigoError.VALIDACION, error.codigo)
        assertTrue(error.message.orEmpty().contains("no permitida"))
    }

    private companion object {
        const val DELTA = 0.001
    }
}
