package bo.umsa.mikarga.data.local.dto

import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.FirmaReceptor
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Representacion serializable de los campos complejos de la cola Room. */
@Serializable
data class CantidadJsonDto(
    val productoId: String,
    val nombreProducto: String,
    val esperada: Int,
    val entregada: Int,
    val pendiente: Int,
)

@Serializable
data class FirmaJsonDto(
    val nombre: String,
    val trazos: List<List<List<Float>>>,
)

@Serializable
data class IncidenciaJsonDto(
    val id: String,
    val cargaId: String,
    val paradaId: String?,
    val tipo: String,
    val severidad: String,
    val descripcion: String,
    val reportadaPor: String,
    val creadaEnEpochSegundos: Long,
    val clientId: String,
    val rutaId: String,
    val latitud: Double? = null,
    val longitud: Double? = null,
)

fun List<CantidadEntregada>.aJson(json: Json): String =
    json.encodeToString(
        map {
            CantidadJsonDto(
                productoId = it.productoId,
                nombreProducto = it.nombreProducto,
                esperada = it.esperada,
                entregada = it.entregada,
                pendiente = it.pendiente,
            )
        },
    )

fun String.aCantidades(json: Json): List<CantidadEntregada> =
    json.decodeFromString<List<CantidadJsonDto>>(this).map {
        CantidadEntregada(
            productoId = it.productoId,
            nombreProducto = it.nombreProducto,
            esperada = it.esperada,
            entregada = it.entregada,
            pendiente = it.pendiente,
        )
    }

@Serializable
data class EvidenciaJsonDto(
    val tipo: String,
    val referencia: String,
    val descripcion: String,
)

fun List<EvidenciaEntrega>.aEvidenciasJson(json: Json): String =
    json.encodeToString(
        map { EvidenciaJsonDto(it.tipo.name, it.referencia, it.descripcion) },
    )

fun String.aEvidencias(json: Json): List<EvidenciaEntrega> =
    json.decodeFromString<List<EvidenciaJsonDto>>(this).map {
        EvidenciaEntrega(
            tipo = TipoEvidencia.valueOf(it.tipo),
            referencia = it.referencia,
            descripcion = it.descripcion,
        )
    }

fun FirmaReceptor.aJson(json: Json): String =
    json.encodeToString(
        FirmaJsonDto(
            nombre = nombre,
            trazos = trazos.map { trazo -> trazo.map { punto -> listOf(punto.first, punto.second) } },
        ),
    )

fun String.aFirma(json: Json): FirmaReceptor =
    json.decodeFromString<FirmaJsonDto>(this).let { dto ->
        FirmaReceptor(
            nombre = dto.nombre,
            trazos = dto.trazos.map { trazo -> trazo.map { punto -> punto[0] to punto[1] } },
        )
    }

fun Incidencia.aJson(json: Json): String =
    json.encodeToString(
        IncidenciaJsonDto(
            id = id,
            cargaId = cargaId,
            paradaId = paradaId,
            tipo = tipo.name,
            severidad = severidad.name,
            descripcion = descripcion,
            reportadaPor = reportadaPor,
            creadaEnEpochSegundos = creadaEnEpochSegundos,
            clientId = clientId,
            rutaId = rutaId,
            latitud = latitud,
            longitud = longitud,
        ),
    )

fun String.aIncidencia(json: Json): Incidencia =
    json.decodeFromString<IncidenciaJsonDto>(this).let { dto ->
        Incidencia(
            id = dto.id,
            cargaId = dto.cargaId,
            paradaId = dto.paradaId,
            tipo = TipoIncidencia.valueOf(dto.tipo),
            severidad = SeveridadIncidencia.valueOf(dto.severidad),
            descripcion = dto.descripcion,
            reportadaPor = dto.reportadaPor,
            creadaEnEpochSegundos = dto.creadaEnEpochSegundos,
            clientId = dto.clientId,
            rutaId = dto.rutaId,
            latitud = dto.latitud,
            longitud = dto.longitud,
        )
    }
