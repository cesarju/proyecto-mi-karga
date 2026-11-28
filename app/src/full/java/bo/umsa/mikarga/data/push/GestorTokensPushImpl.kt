package bo.umsa.mikarga.data.push

import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.dto.DeviceTokenRequestDto
import bo.umsa.mikarga.domain.service.GestorTokensPush
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Registra, actualiza y borra el token FCM en `device_tokens`. */
@Singleton
class GestorTokensPushImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val sesion: SessionStore,
    ) : GestorTokensPush {
        override suspend fun registrar(uid: String) =
            withContext(Dispatchers.IO) {
                val token = Tasks.await(FirebaseMessaging.getInstance().token)
                if (token.isBlank()) return@withContext
                val respuesta = api.deviceToken(DeviceTokenRequestDto(token = token))
                if (!respuesta.isSuccessful) {
                    error("No se pudo registrar el token FCM: HTTP ${respuesta.code()}")
                }
            }

        override suspend fun eliminar() =
            withContext(Dispatchers.IO) {
                val token = runCatching { Tasks.await(FirebaseMessaging.getInstance().token) }.getOrNull() ?: return@withContext
                api.deviceToken(DeviceTokenRequestDto(token = token, action = "delete"))
            }

        /** Utilizado por el servicio de mensajeria cuando FCM rota el token. */
        suspend fun registrarTokenRotado(token: String) {
            val uid = sesion.leer()?.uid ?: return
            if (token.isBlank()) return
            val respuesta = api.deviceToken(DeviceTokenRequestDto(token = token))
            if (!respuesta.isSuccessful) {
                error("No se pudo actualizar el token FCM: HTTP ${respuesta.code()}")
            }
        }
    }
