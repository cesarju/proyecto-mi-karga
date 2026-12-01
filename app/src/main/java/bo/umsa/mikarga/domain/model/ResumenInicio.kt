package bo.umsa.mikarga.domain.model

/** Datos de resumen que muestra la pantalla de inicio segun el rol. */
sealed interface ResumenInicio {
    /** Jornada del conductor: carga activa y avance de su ruta. */
    data class Conductor(
        val carga: Carga?,
        val paradasTotal: Int,
        val paradasEntregadas: Int,
        val siguienteParada: String?,
    ) : ResumenInicio {
        val progreso: Float
            get() = if (paradasTotal == 0) 0f else paradasEntregadas.toFloat() / paradasTotal
    }

    /** Vista de operacion para logistica y administracion. */
    data class Operacion(
        val pedidosPorAprobar: Int,
        val cargasActivas: Int,
        val rutasEnCurso: Int,
    ) : ResumenInicio

    /** Estado de los pedidos de una tienda. */
    data class Tienda(
        val ultimoPedido: Pedido?,
        val pedidosEnCurso: Int,
        val porConfirmar: Int,
    ) : ResumenInicio
}
