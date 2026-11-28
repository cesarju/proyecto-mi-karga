package bo.umsa.mikarga.data.repository

import android.content.Context
import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.data.analytics.FirebaseAnaliticaEventos
import bo.umsa.mikarga.data.local.dto.aEvidenciasJson
import bo.umsa.mikarga.data.local.dto.aJson
import bo.umsa.mikarga.data.local.entity.EntregaPendienteEntity
import bo.umsa.mikarga.data.local.entity.IncidenciaPendienteEntity
import bo.umsa.mikarga.data.remote.SupabaseErrores
import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoSincronizacion
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.reglas.ValidadorEntrega
import bo.umsa.mikarga.domain.service.AnaliticaEventosVacio
import bo.umsa.mikarga.domain.service.EstadoGps
import io.mockk.mockk
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** Mappers, codigos, errores y reglas que solo se compilan en el flavor full. */
class CoberturaFullUtilidadesTest {
    @Test
    fun `los codigos de dominio cubren todos los valores PostgreSQL`() {
        assertEquals("leche", CategoriaProducto.LECHE.codigo())
        assertEquals("yogurt", CategoriaProducto.YOGUR.codigo())
        assertEquals("queso", CategoriaProducto.QUESO.codigo())
        assertEquals("mantequilla", CategoriaProducto.MANTEQUILLA.codigo())
        assertEquals("crema", CategoriaProducto.CREMA.codigo())
        assertEquals("otro", CategoriaProducto.OTRO.codigo())

        assertEquals("store", TipoEstablecimiento.TIENDA.codigo())
        assertEquals("supermarket", TipoEstablecimiento.SUPERMERCADO.codigo())
        assertEquals("distributor", TipoEstablecimiento.DISTRIBUIDORA.codigo())

        assertEquals("available", EstadoVehiculo.DISPONIBLE.codigo())
        assertEquals("assigned", EstadoVehiculo.ASIGNADO.codigo())
        assertEquals("out_of_service", EstadoVehiculo.FUERA_DE_SERVICIO.codigo())

        assertEquals("requested", EstadoPedido.SOLICITUD.codigo())
        assertEquals("approved", EstadoPedido.APROBADO.codigo())
        assertEquals("rejected", EstadoPedido.RECHAZADO.codigo())
        assertEquals("delivered", EstadoPedido.ENTREGADO.codigo())
        assertEquals("partial", EstadoPedido.ENTREGADO_PARCIAL.codigo())
        assertEquals("delivery_failed", EstadoPedido.ENTREGADO_FALLIDO.codigo())
        assertEquals("received", EstadoPedido.RECIBIDO.codigo())

        assertEquals("pending", EstadoCarga.PENDING.codigo())
        assertEquals("prepared", EstadoCarga.PREPARED.codigo())
        assertEquals("assigned", EstadoCarga.ASSIGNED.codigo())
        assertEquals("in_transit", EstadoCarga.IN_TRANSIT.codigo())
        assertEquals("completed", EstadoCarga.COMPLETED.codigo())
        assertEquals("cancelled", EstadoCarga.CANCELLED.codigo())

        assertEquals("1970-01-01T00:00:01Z", 1L.aIsoOpcional())
        assertNull(null.aIsoOpcional())
        assertEquals("eq.prod-1", "prod-1".comoFiltro())
    }

    @Test
    fun `los mappers B4 convierten colas y todos los estados de sincronizacion`() {
        val uuid = "50000000-0000-4000-8000-000000000001"
        assertTrue(esUuid(uuid))
        assertFalse(esUuid("no-uuid"))

        val cantidades = listOf(cantidad(6, 4))
        val evidencias = listOf(EvidenciaEntrega(TipoEvidencia.FOTO_CAMARA, "foto://1"))
        val firma = FirmaReceptor("Ana Perez", listOf(listOf(1f to 2f)))

        val pendiente =
            EntregaPendienteEntity(
                clientId = uuid,
                cargaId = "car-1",
                paradaId = "par-1",
                establecimientoId = "store-1",
                resultado = "partial",
                receptor = "Ana Perez",
                cantidadesJson = cantidades.aJson(jsonPruebas),
                evidenciasJson = evidencias.aEvidenciasJson(jsonPruebas),
                firmaJson = firma.aJson(jsonPruebas),
                incidenciaJson = null,
                estado = "sincronizada",
                creadoEn = 10_000L,
            )
        val entrega = pendiente.aDominio(jsonPruebas)
        assertEquals(uuid, entrega.id)
        assertEquals(ResultadoEntrega.PARCIAL, entrega.resultado)
        assertEquals(1, entrega.cantidades.size)
        assertEquals(1, entrega.evidencias.size)
        assertEquals("Ana Perez", entrega.firma?.nombre)
        assertEquals(10L, entrega.confirmadaEnEpochSegundos)
        assertEquals(EstadoSincronizacion.SINCRONIZADA, entrega.estadoSincronizacion)

        val fallida =
            pendiente
                .copy(
                    resultado = "failed",
                    estado = "fallida",
                    firmaJson = null,
                    cantidadesJson = "[]",
                    evidenciasJson = "[]",
                ).aDominio(jsonPruebas)
        assertEquals(ResultadoEntrega.FALLIDA, fallida.resultado)
        assertNull(fallida.firma)
        assertEquals(EstadoSincronizacion.FALLIDA, fallida.estadoSincronizacion)

        val completa =
            pendiente
                .copy(resultado = "otro", estado = "desconocido")
                .aDominio(jsonPruebas)
        assertEquals(ResultadoEntrega.COMPLETA, completa.resultado)
        assertEquals(EstadoSincronizacion.PENDIENTE, completa.estadoSincronizacion)

        val incidenciaPendiente =
            IncidenciaPendienteEntity(
                clientId = uuid,
                rutaId = "rut-1",
                tipo = TipoIncidencia.TRAFICO.name,
                severidad = SeveridadIncidencia.ALTA.name,
                descripcion = "Tráfico",
                latitud = -16.5,
                longitud = -68.1,
                estado = "sincronizada",
                creadoEn = 20_000L,
            )
        val incidencia = incidenciaPendiente.aDominio()
        assertEquals(uuid, incidencia.clientId)
        assertEquals(TipoIncidencia.TRAFICO, incidencia.tipo)
        assertTrue(incidencia.esGrave)
        assertEquals(20L, incidencia.creadaEnEpochSegundos)
        assertEquals(EstadoSincronizacion.SINCRONIZADA, incidencia.estadoSincronizacion)

        val incidenciaFallida =
            incidenciaPendiente
                .copy(estado = "fallida", cargaId = "car-2")
                .aDominio()
        assertEquals("car-2", incidenciaFallida.cargaId)
        assertEquals(EstadoSincronizacion.FALLIDA, incidenciaFallida.estadoSincronizacion)

        val incidenciaPendientePorDefecto =
            incidenciaPendiente.copy(estado = "otro").aDominio()
        assertEquals(EstadoSincronizacion.PENDIENTE, incidenciaPendientePorDefecto.estadoSincronizacion)
    }

    @Test
    fun `SupabaseErrores traduce todos los codigos y mensajes del servidor`() {
        assertEquals(
            CodigoError.SESION_EXPIRADA,
            SupabaseErrores.mapear(httpError(401, "{\"message\":\"Token viejo\"}"), jsonPruebas).codigo,
        )
        val sinPermiso = SupabaseErrores.mapear(httpError(403, "{\"message\":\"Solo admin\"}"), jsonPruebas)
        assertEquals(CodigoError.SIN_PERMISO, sinPermiso.codigo)
        assertEquals("Solo admin", sinPermiso.message)

        assertEquals(
            CodigoError.NO_ENCONTRADO,
            SupabaseErrores.mapear(httpError(404, "{\"error\":{\"message\":\"No existe\"}}"), jsonPruebas).codigo,
        )
        assertEquals(
            CodigoError.VALIDACION,
            SupabaseErrores.mapear(httpError(400, "{}"), jsonPruebas).codigo,
        )
        assertEquals(
            CodigoError.VALIDACION,
            SupabaseErrores.mapear(httpError(409, "no-es-json"), jsonPruebas).codigo,
        )
        assertEquals(
            CodigoError.VALIDACION,
            SupabaseErrores.mapear(httpError(422, "{}"), jsonPruebas).codigo,
        )
        assertEquals(
            CodigoError.SERVIDOR,
            SupabaseErrores.mapear(httpError(500, "{\"message\":\"Fallo\"}"), jsonPruebas).codigo,
        )
        assertEquals(
            CodigoError.RED,
            SupabaseErrores.sinConexion(IllegalStateException("sin red")).codigo,
        )
        assertEquals(
            CodigoError.SERVIDOR,
            SupabaseErrores.respuestaInvalida(IllegalStateException("json")).codigo,
        )
        assertNull(
            SupabaseErrores.mensajeServidor(
                HttpException(Response.success<Any>("ok")),
                jsonPruebas,
            ),
        )
    }

    @Test
    fun `EstadoGps expone sus componentes y copia`() {
        val estado = EstadoGps(true, true, true)
        assertTrue(estado.listo)
        assertTrue(estado.component1())
        assertTrue(estado.component2())
        assertTrue(estado.component3())
        assertEquals(estado, estado.copy())
        assertEquals(estado.hashCode(), estado.copy().hashCode())
        assertTrue(estado.toString().contains("permisosConcedidos"))
        assertFalse(EstadoGps(true, true, false).listo)
        assertFalse(EstadoGps().listo)
    }

    @Test
    fun `las implementaciones sin proveedor y sin configuracion descartan eventos`() {
        val noOp = AnaliticaEventosVacio()
        noOp.registrarEvento("ruta_iniciada")
        noOp.registrarError(IllegalStateException("fallo"))

        // local.properties de CI no define Firebase: la implementacion full no debe lanzar.
        val firebase = FirebaseAnaliticaEventos(mockk<Context>(relaxed = true))
        firebase.registrarEvento("ruta_iniciada", mapOf("carga_id" to "car-1"))
        firebase.registrarError(IllegalStateException("fallo"), mapOf("carga_id" to "car-1"))
    }

    @Test
    fun `el validador cubre receptor evidencia cantidades e incidencia`() {
        val items = A1Fixtures.pedidoAprobado.items
        val evidencia = EvidenciaEntrega(TipoEvidencia.IMAGEN_EJEMPLO, "ejemplo://1")

        assertTrue(ValidadorEntrega.cantidadesCompletas(items).all { it.pendiente == 0 })
        assertTrue(ValidadorEntrega.cantidadesFallidas(items).all { it.entregada == 0 })

        val base =
            SolicitudRegistroEntrega(
                resultado = ResultadoEntrega.PARCIAL,
                nombreReceptor = "Ana Perez",
                cantidades = listOf(cantidad(6, 4)),
                evidencias = listOf(evidencia),
            )
        ValidadorEntrega.ejecutar(A1Fixtures.pedidoAprobado, items, base)

        assertTrue(mensajeDe(base.copy(nombreReceptor = " ")).contains("nombre"))
        assertTrue(mensajeDe(base.copy(firma = FirmaReceptor(" "))).contains("firma"))
        assertTrue(
            mensajeDe(base.copy(evidencias = listOf(evidencia.copy(referencia = " ")))).contains("referencia"),
        )
        assertTrue(mensajeDe(base.copy(cantidades = emptyList())).contains("cantidades"))
        assertTrue(mensajeDe(base.copy(cantidades = listOf(cantidad(-1, 11)))).contains("negativas"))
        assertTrue(mensajeDe(base.copy(cantidades = listOf(cantidad(6, 4).copy(esperada = 9)))).contains("coincide"))
        assertTrue(
            mensajeDe(
                base.copy(cantidades = listOf(cantidad(6, 4).copy(productoId = "otro"))),
            ).contains("Falta indicar"),
        )
        assertTrue(
            mensajeDe(
                base.copy(
                    cantidades =
                        listOf(
                            cantidad(6, 4),
                            cantidad(1, 0).copy(productoId = "producto-extra"),
                        ),
                ),
            ).contains("no pertenecen"),
        )
        assertTrue(
            mensajeDe(
                base.copy(
                    incidencia =
                        Incidencia(
                            id = "inc-1",
                            cargaId = "car-1",
                            paradaId = null,
                            tipo = TipoIncidencia.TRAFICO,
                            severidad = SeveridadIncidencia.ALTA,
                            descripcion = " ",
                            reportadaPor = "uid",
                            creadaEnEpochSegundos = 1L,
                        ),
                ),
            ).contains("Describe"),
        )

        val fallida =
            SolicitudRegistroEntrega(
                resultado = ResultadoEntrega.FALLIDA,
                nombreReceptor = "Ana Perez",
                cantidades = ValidadorEntrega.cantidadesFallidas(items),
                evidencias = listOf(evidencia),
            )
        ValidadorEntrega.ejecutar(A1Fixtures.pedidoAprobado, items, fallida)
    }

    private fun cantidad(
        entregada: Int,
        pendiente: Int,
    ) = CantidadEntregada(
        productoId = A1Fixtures.PRODUCTO_ID,
        nombreProducto = A1Fixtures.leche.nombre,
        esperada = 10,
        entregada = entregada,
        pendiente = pendiente,
    )

    private fun mensajeDe(solicitud: SolicitudRegistroEntrega): String {
        val error =
            runCatching {
                ValidadorEntrega.ejecutar(A1Fixtures.pedidoAprobado, A1Fixtures.pedidoAprobado.items, solicitud)
            }.exceptionOrNull()
        check(error != null) { "Se esperaba un error de validacion" }
        return error.message.orEmpty()
    }

    private fun httpError(
        codigo: Int,
        cuerpo: String,
    ): HttpException {
        val cuerpoRespuesta = cuerpo.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(codigo, cuerpoRespuesta))
    }
}
