package bo.umsa.mikarga.data.auth

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Sesion
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Refresca el token de Firebase y lo persiste. Usa un Mutex para que varias
 * peticiones simultaneas no disparen refrescos duplicados.
 */
@Singleton
class SessionTokenProvider
    @Inject
    constructor(
        private val store: SessionStore,
        private val firebase: FirebaseAuthDataSource,
    ) : TokenProvider {
        private val mutex = Mutex()

        override fun tokenActual(): String? = store.leer()?.idToken

        suspend fun refrescarSesion(): Sesion? =
            mutex.withLock {
                val actual = store.leer() ?: return@withLock null
                val renovada =
                    try {
                        firebase.refrescar(actual.refreshToken)
                    } catch (e: ErrorDominio) {
                        if (e.codigo == CodigoError.SESION_EXPIRADA || e.codigo == CodigoError.CREDENCIALES) {
                            store.limpiar()
                        }
                        return@withLock null
                    }

                val nueva =
                    actual.copy(
                        idToken = renovada.idToken,
                        refreshToken = renovada.refreshToken,
                        expiraEnEpochSegundos = renovada.expiraEnEpochSegundos,
                    )
                store.guardar(nueva)
                nueva
            }

        override fun refrescarBloqueante(): String? = runBlocking { refrescarSesion()?.idToken }

        override fun notificarNoAutorizado() {
            store.limpiar()
        }
    }
