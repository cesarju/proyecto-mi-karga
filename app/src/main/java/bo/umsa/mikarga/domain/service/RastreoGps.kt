package bo.umsa.mikarga.domain.service

/** Estado real (o simulado en demo) de los permisos y del GPS. */
data class EstadoGps(
    val permisosConcedidos: Boolean = false,
    val gpsActivo: Boolean = false,
    val segundoPlanoDisponible: Boolean = false,
) {
    val listo: Boolean get() = permisosConcedidos && gpsActivo && segundoPlanoDisponible
}

/** Control del servicio en primer plano de ubicacion durante el recorrido. */
interface RastreoGps {
    fun estado(): EstadoGps

    fun permisosNecesarios(): List<String>

    fun onResultadoPermisos(concedidos: Boolean)

    fun intervaloMs(): Long

    fun iniciar(cargaId: String)

    fun detener()
}
