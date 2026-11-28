package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SolicitudRegistroEntrega
import bo.umsa.mikarga.domain.model.TipoEvidencia

/** Reglas puras de la fase A3: la UI nunca decide si una entrega es valida. */
object ValidadorEntrega {
    /** Cantidades implicitas de una entrega completa. */
    fun cantidadesCompletas(items: List<ItemPedido>): List<CantidadEntregada> =
        items.map { item ->
            CantidadEntregada(
                productoId = item.productoId,
                nombreProducto = item.nombreProducto,
                esperada = item.cantidad,
                entregada = item.cantidad,
                pendiente = 0,
            )
        }

    /** Cantidades implicitas de una entrega fallida. */
    fun cantidadesFallidas(items: List<ItemPedido>): List<CantidadEntregada> =
        items.map { item ->
            CantidadEntregada(
                productoId = item.productoId,
                nombreProducto = item.nombreProducto,
                esperada = item.cantidad,
                entregada = 0,
                pendiente = item.cantidad,
            )
        }

    /**
     * Valida resultado, cantidades, evidencia y receptor. Lanza ErrorDominio
     * con codigo VALIDACION cuando falta algun dato obligatorio.
     */
    fun ejecutar(
        pedido: bo.umsa.mikarga.domain.model.Pedido,
        items: List<ItemPedido>,
        solicitud: SolicitudRegistroEntrega,
    ) {
        if (pedido.estado == EstadoPedido.RECHAZADO) {
            fallar("No se puede entregar un pedido rechazado.")
        }
        val resultado =
            solicitud.resultado
                ?: fallar("Registra el resultado de la entrega antes de continuar.")
        validarReceptor(solicitud)
        validarEvidencia(solicitud)
        if (items.isEmpty()) {
            fallar("El pedido no tiene productos para entregar.")
        }
        when (resultado) {
            ResultadoEntrega.COMPLETA ->
                validarCompletas(items, solicitud.cantidades)

            ResultadoEntrega.PARCIAL ->
                validarDetalladas(items, solicitud.cantidades, exigePendiente = true)

            ResultadoEntrega.FALLIDA ->
                validarDetalladas(items, solicitud.cantidades, exigePendiente = false)
        }
        validarIncidencia(resultado, solicitud)
    }

    private fun validarReceptor(solicitud: SolicitudRegistroEntrega) {
        val nombre = solicitud.nombreReceptor.trim()
        if (nombre.isEmpty()) {
            fallar("Indica el nombre de quien recibe la entrega.")
        }
        val nombreFirma =
            solicitud.firma
                ?.nombre
                ?.trim()
                .orEmpty()
        if (solicitud.firma != null && nombreFirma.isEmpty()) {
            fallar("La firma debe incluir el nombre del receptor.")
        }
        if (solicitud.firma != null && !nombre.equals(nombreFirma, ignoreCase = true)) {
            fallar("El nombre del receptor y el de la firma deben coincidir.")
        }
    }

    private fun validarEvidencia(solicitud: SolicitudRegistroEntrega) {
        val evidencias: List<EvidenciaEntrega> = solicitud.evidencias
        val tieneFirma = solicitud.firma != null || evidencias.any { it.tipo == TipoEvidencia.FIRMA }
        if (evidencias.isEmpty() && !tieneFirma) {
            fallar("Adjunta una foto, una imagen de ejemplo o la firma del receptor.")
        }
        if (evidencias.any { it.referencia.isBlank() }) {
            fallar("Una evidencia no tiene una referencia valida.")
        }
    }

    private fun validarCompletas(
        items: List<ItemPedido>,
        cantidades: List<CantidadEntregada>,
    ) {
        if (cantidades.isEmpty()) {
            return
        }
        validarDetalladas(items, cantidades, exigePendiente = false)
        if (cantidades.any { it.pendiente != 0 }) {
            fallar("Una entrega completa no puede tener productos pendientes.")
        }
    }

    private fun validarDetalladas(
        items: List<ItemPedido>,
        cantidades: List<CantidadEntregada>,
        exigePendiente: Boolean,
    ) {
        if (cantidades.isEmpty()) {
            fallar("Indica las cantidades entregadas y pendientes por producto.")
        }
        val porProducto = cantidades.associateBy { it.productoId }
        items.forEach { item ->
            val cantidad =
                porProducto[item.productoId]
                    ?: fallar("Falta indicar la cantidad de ${item.nombreProducto}.")
            if (cantidad.esperada != item.cantidad) {
                fallar("La cantidad esperada de ${item.nombreProducto} no coincide con el pedido.")
            }
            if (cantidad.entregada < 0 || cantidad.pendiente < 0) {
                fallar("Las cantidades de ${item.nombreProducto} no pueden ser negativas.")
            }
            if (cantidad.entregada + cantidad.pendiente != cantidad.esperada) {
                fallar("Entregado y pendiente deben sumar la cantidad pedida de ${item.nombreProducto}.")
            }
        }
        if (porProducto.keys.any { it !in items.map { item -> item.productoId } }) {
            fallar("Hay productos en la entrega que no pertenecen al pedido.")
        }
        if (exigePendiente && cantidades.all { it.pendiente == 0 }) {
            fallar("Una entrega parcial debe tener al menos un producto pendiente.")
        }
    }

    private fun validarIncidencia(
        resultado: ResultadoEntrega,
        solicitud: SolicitudRegistroEntrega,
    ) {
        val incidencia = solicitud.incidencia ?: return
        if (incidencia.descripcion.isBlank()) {
            fallar("Describe la incidencia reportada.")
        }
        if (resultado == ResultadoEntrega.FALLIDA && !incidencia.esGrave) {
            fallar("Una entrega fallida requiere una incidencia grave.")
        }
    }

    private fun fallar(mensaje: String): Nothing = throw ErrorDominio(CodigoError.VALIDACION, mensaje)
}
