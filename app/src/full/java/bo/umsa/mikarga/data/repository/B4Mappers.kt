package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.dto.aCantidades
import bo.umsa.mikarga.data.local.dto.aEvidencias
import bo.umsa.mikarga.data.local.dto.aFirma
import bo.umsa.mikarga.data.local.dto.aIncidencia
import bo.umsa.mikarga.data.local.entity.EntregaPendienteEntity
import bo.umsa.mikarga.data.local.entity.IncidenciaPendienteEntity
import bo.umsa.mikarga.data.remote.dto.aResultadoEntregaB4
import bo.umsa.mikarga.domain.model.Entrega
import bo.umsa.mikarga.domain.model.EstadoSincronizacion
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import kotlinx.serialization.json.Json

/** Identificadores de cliente exigidos por el backend como UUID para idempotencia. */
internal val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

internal fun esUuid(valor: String): Boolean = UUID_REGEX.matches(valor)

internal fun EntregaPendienteEntity.aDominio(json: Json): Entrega =
    Entrega(
        id = clientId,
        cargaId = cargaId,
        paradaId = paradaId,
        establecimientoId = establecimientoId,
        resultado = resultado.aResultadoEntregaB4(),
        cantidades = cantidadesJson.aCantidades(json),
        evidencias = evidenciasJson.aEvidencias(json),
        firma = firmaJson?.aFirma(json),
        confirmadaEnEpochSegundos = creadoEn / 1_000L,
        clientId = clientId,
        estadoSincronizacion =
            when (estado) {
                "sincronizada" -> EstadoSincronizacion.SINCRONIZADA
                "fallida" -> EstadoSincronizacion.FALLIDA
                else -> EstadoSincronizacion.PENDIENTE
            },
        evidenciasUrl = emptyList(),
    )

internal fun IncidenciaPendienteEntity.aDominio(): Incidencia =
    Incidencia(
        id = clientId,
        cargaId = cargaId,
        paradaId = null,
        tipo = TipoIncidencia.valueOf(tipo),
        severidad = SeveridadIncidencia.valueOf(severidad),
        descripcion = descripcion,
        reportadaPor = "",
        creadaEnEpochSegundos = creadoEn / 1_000L,
        clientId = clientId,
        rutaId = rutaId,
        latitud = latitud,
        longitud = longitud,
        estadoSincronizacion =
            when (estado) {
                "sincronizada" -> EstadoSincronizacion.SINCRONIZADA
                "fallida" -> EstadoSincronizacion.FALLIDA
                else -> EstadoSincronizacion.PENDIENTE
            },
    )
