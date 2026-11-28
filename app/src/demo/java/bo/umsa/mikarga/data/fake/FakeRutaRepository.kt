package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.service.RoutingService
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Rutas en memoria del flavor demo, con tres conductores activos sembrados. */
@Singleton
class FakeRutaRepository
    @Inject
    constructor(
        private val routing: RoutingService,
    ) : RutaRepository {
        private val rutas = mutableListOf<Ruta>()
        private val bloqueo = Mutex()

        init {
            rutas.addAll(rutasDemo())
        }

        override suspend fun obtener(cargaId: String): Ruta? = bloqueo.withLock { rutas.firstOrNull { it.cargaId == cargaId } }

        override suspend fun obtenerPorId(id: String): Ruta? = bloqueo.withLock { rutas.firstOrNull { it.id == id } }

        override suspend fun guardar(ruta: Ruta): Ruta =
            bloqueo.withLock {
                val indice = rutas.indexOfFirst { it.id == ruta.id || it.cargaId == ruta.cargaId }
                if (indice >= 0) rutas[indice] = ruta else rutas.add(0, ruta)
                ruta
            }

        override suspend fun listarActivas(): List<Ruta> =
            bloqueo.withLock {
                rutas.filter { it.activa }.sortedByDescending { it.actualizadaEnEpochSegundos }
            }

        override suspend fun listarPorConductor(conductorId: String): List<Ruta> =
            bloqueo.withLock { rutas.filter { it.conductorId == conductorId } }

        private fun rutasDemo(): List<Ruta> {
            val conductores =
                listOf(
                    DemoDatos.DRIVER_ID to listOf(0, 1, 2),
                    "uid_driver_002" to listOf(2, 3, 4),
                    "uid_driver_003" to listOf(4, 0, 3),
                )
            return conductores.mapIndexed { indice, (conductorId, indices) ->
                val paradas =
                    indices.map { posicion ->
                        val lugar = DemoDatos.establecimientos[posicion]
                        SolicitudParada(
                            establecimientoId = lugar.id,
                            nombre = lugar.nombre,
                            direccion = lugar.direccion,
                            coordenada = Coordenada(lugar.latitud, lugar.longitud),
                        )
                    }
                val calculada =
                    routing.calcular(
                        planta = ParametrosRuta.PLANTA,
                        paradas = paradas,
                        velocidadKmH = ParametrosRuta.VELOCIDAD_URBANA_KMH,
                    )
                val enCurso =
                    calculada.paradas.mapIndexed { orden, parada ->
                        if (orden == 0) parada.copy(estado = EstadoParada.EN_CURSO) else parada
                    }
                calculada.copy(
                    cargaId = "car-demo-supervision-${indice + 1}",
                    conductorId = conductorId,
                    paradas = enCurso,
                )
            }
        }
    }
