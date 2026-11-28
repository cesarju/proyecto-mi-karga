package bo.umsa.mikarga

import bo.umsa.mikarga.domain.service.AnaliticaEventos

/** Registrador de eventos en memoria para verificar la instrumentacion de B5. */
class AnaliticaFalsa : AnaliticaEventos {
    data class Evento(
        val nombre: String,
        val parametros: Map<String, String>,
    )

    data class ErrorRegistrado(
        val error: Throwable,
        val parametros: Map<String, String>,
    )

    val eventos = mutableListOf<Evento>()
    val errores = mutableListOf<ErrorRegistrado>()

    override fun registrarEvento(
        nombre: String,
        parametros: Map<String, String>,
    ) {
        eventos.add(Evento(nombre, parametros))
    }

    override fun registrarError(
        error: Throwable,
        parametros: Map<String, String>,
    ) {
        errores.add(ErrorRegistrado(error, parametros))
    }

    fun nombres(): List<String> = eventos.map { it.nombre }

    fun contar(nombre: String): Int = eventos.count { it.nombre == nombre }

    fun ultimo(nombre: String): Evento = eventos.last { it.nombre == nombre }
}
