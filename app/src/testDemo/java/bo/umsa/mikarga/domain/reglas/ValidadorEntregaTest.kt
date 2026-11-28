package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas puras de evidencia, cantidades y resultado de la fase A3. */
class ValidadorEntregaTest {
    private val pedido = A1Fixtures.pedidoAprobado
    private val items = pedido.items
    private val evidencia = EvidenciaEntrega(TipoEvidencia.IMAGEN_EJEMPLO, "ejemplo://entrega")

    private fun cantidad(
        entregada: Int,
        pendiente: Int,
    ): CantidadEntregada =
        CantidadEntregada(
            productoId = A1Fixtures.PRODUCTO_ID,
            nombreProducto = A1Fixtures.leche.nombre,
            esperada = 10,
            entregada = entregada,
            pendiente = pendiente,
        )

    private fun solicitudParcial(
        entregada: Int = 6,
        pendiente: Int = 4,
        nombre: String = "Ana Perez",
        firma: FirmaReceptor? = null,
        incidencia: Incidencia? = null,
    ): SolicitudRegistroEntrega =
        SolicitudRegistroEntrega(
            resultado = ResultadoEntrega.PARCIAL,
            nombreReceptor = nombre,
            cantidades = listOf(cantidad(entregada, pendiente)),
            evidencias = listOf(evidencia),
            firma = firma,
            incidencia = incidencia,
        )

    private fun errorDe(
        solicitud: SolicitudRegistroEntrega,
        estado: EstadoPedido = EstadoPedido.APROBADO,
    ): ErrorDominio {
        val error =
            runCatching {
                ValidadorEntrega.ejecutar(pedido.copy(estado = estado), items, solicitud)
            }.exceptionOrNull()
        check(error is ErrorDominio) { "Se esperaba ErrorDominio" }
        assertEquals(CodigoError.VALIDACION, error.codigo)
        return error
    }

    @Test
    fun `una entrega parcial valida pasa con cantidades pendientes y evidencia`() {
        ValidadorEntrega.ejecutar(pedido, items, solicitudParcial(firma = FirmaReceptor("Ana Perez")))
    }

    @Test
    fun `no se puede cerrar sin resultado`() {
        val error = errorDe(solicitudParcial().copy(resultado = null))
        assertTrue(error.message.orEmpty().contains("resultado"))
    }

    @Test
    fun `una parcial sin pendiente no es parcial`() {
        val error = errorDe(solicitudParcial(entregada = 10, pendiente = 0))
        assertTrue(error.message.orEmpty().contains("pendiente"))
    }

    @Test
    fun `entregado mas pendiente debe sumar lo pedido`() {
        val error = errorDe(solicitudParcial(entregada = 6, pendiente = 5))
        assertTrue(error.message.orEmpty().contains("sumar"))
    }

    @Test
    fun `faltan cantidades por producto`() {
        val error = errorDe(solicitudParcial().copy(cantidades = emptyList()))
        assertTrue(error.message.orEmpty().contains("cantidades"))
    }

    @Test
    fun `la evidencia es obligatoria salvo que exista firma`() {
        val sinEvidencia = solicitudParcial().copy(evidencias = emptyList())
        assertTrue(errorDe(sinEvidencia).message.orEmpty().contains("foto"))
        ValidadorEntrega.ejecutar(
            pedido,
            items,
            sinEvidencia.copy(firma = FirmaReceptor("Ana Perez")),
        )
    }

    @Test
    fun `el nombre de la firma debe coincidir con el receptor`() {
        val error = errorDe(solicitudParcial(firma = FirmaReceptor("Otro Nombre")))
        assertTrue(error.message.orEmpty().contains("coincidir"))
    }

    @Test
    fun `una completa no necesita cantidades explicitas`() {
        ValidadorEntrega.ejecutar(
            pedido,
            items,
            SolicitudRegistroEntrega(
                resultado = ResultadoEntrega.COMPLETA,
                nombreReceptor = "Ana Perez",
                evidencias = listOf(evidencia),
            ),
        )
    }

    @Test
    fun `una completa con pendiente es invalida`() {
        val error =
            errorDe(
                SolicitudRegistroEntrega(
                    resultado = ResultadoEntrega.COMPLETA,
                    nombreReceptor = "Ana Perez",
                    cantidades = listOf(cantidad(9, 1)),
                    evidencias = listOf(evidencia),
                ),
            )
        assertTrue(error.message.orEmpty().contains("pendientes"))
    }

    @Test
    fun `una fallida requiere incidencia grave`() {
        val leve =
            Incidencia(
                id = "inc-1",
                cargaId = "car-1",
                paradaId = "par-1",
                tipo = TipoIncidencia.PRODUCTO_FALTANTE,
                severidad = SeveridadIncidencia.MEDIA,
                descripcion = "No habia stock",
                reportadaPor = "uid_driver_001",
                creadaEnEpochSegundos = 1L,
            )
        val solicitud =
            SolicitudRegistroEntrega(
                resultado = ResultadoEntrega.FALLIDA,
                nombreReceptor = "Ana Perez",
                cantidades = listOf(cantidad(0, 10)),
                evidencias = listOf(evidencia),
                incidencia = leve,
            )
        assertTrue(errorDe(solicitud).message.orEmpty().contains("grave"))
        ValidadorEntrega.ejecutar(pedido, items, solicitud.copy(incidencia = leve.copy(severidad = SeveridadIncidencia.CRITICA)))
    }

    @Test
    fun `un pedido rechazado no se entrega`() {
        val error = errorDe(solicitudParcial(), estado = EstadoPedido.RECHAZADO)
        assertTrue(error.message.orEmpty().contains("rechazado"))
    }
}
