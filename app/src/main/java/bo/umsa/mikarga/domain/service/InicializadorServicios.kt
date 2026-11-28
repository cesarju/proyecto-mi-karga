package bo.umsa.mikarga.domain.service

/**
 * Arranque de servicios del flavor (FCM, observador de conectividad y tokens).
 * La demo no inicializa nada; el flavor full lo hace sin tocar la Application.
 */
interface InicializadorServicios {
    fun iniciar()
}

/** Implementacion inerte del flavor demo. */
object InicializadorServiciosVacio : InicializadorServicios {
    override fun iniciar() = Unit
}
