package bo.umsa.mikarga.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import bo.umsa.mikarga.domain.model.ModoTema
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Guarda la preferencia de tema (no sensible) en SharedPreferences. */
@Singleton
class TemaPreferences
    internal constructor(
        private val preferencias: SharedPreferences,
    ) {
        @Inject
        constructor(
            @ApplicationContext context: Context,
        ) : this(context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE))

        private val _modo = MutableStateFlow(ModoTema.desdeNombre(preferencias.getString(CLAVE_MODO, null)))
        val modo: StateFlow<ModoTema> = _modo.asStateFlow()

        fun guardar(modo: ModoTema) {
            preferencias.edit { putString(CLAVE_MODO, modo.name) }
            _modo.value = modo
        }

        private companion object {
            const val ARCHIVO = "mikarga_ajustes"
            const val CLAVE_MODO = "modo_tema"
        }
    }
