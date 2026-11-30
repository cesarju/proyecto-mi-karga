package bo.umsa.mikarga.ui.screens.tema

import androidx.lifecycle.ViewModel
import bo.umsa.mikarga.data.preferences.TemaPreferences
import bo.umsa.mikarga.domain.model.ModoTema
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Expone y cambia el modo de tema (claro, oscuro o sistema). */
@HiltViewModel
class TemaViewModel
    @Inject
    constructor(
        private val preferencias: TemaPreferences,
    ) : ViewModel() {
        val modo: StateFlow<ModoTema> = preferencias.modo

        fun alternar(sistemaOscuro: Boolean) {
            preferencias.guardar(modo.value.alternar(sistemaOscuro))
        }
    }
