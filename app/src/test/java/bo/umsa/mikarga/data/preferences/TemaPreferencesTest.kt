package bo.umsa.mikarga.data.preferences

import android.content.SharedPreferences
import bo.umsa.mikarga.domain.model.ModoTema
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Test

class TemaPreferencesTest {
    private val editor = mockk<SharedPreferences.Editor>(relaxed = true)
    private val prefs = mockk<SharedPreferences>()

    init {
        every { prefs.edit() } returns editor
        every { editor.putString(any(), any()) } returns editor
    }

    @Test
    fun `sin valor guardado el modo inicial es sistema`() {
        every { prefs.getString("modo_tema", null) } returns null
        assertEquals(ModoTema.SISTEMA, TemaPreferences(prefs).modo.value)
    }

    @Test
    fun `lee el modo guardado`() {
        every { prefs.getString("modo_tema", null) } returns "OSCURO"
        assertEquals(ModoTema.OSCURO, TemaPreferences(prefs).modo.value)
    }

    @Test
    fun `guardar persiste y actualiza el flujo`() {
        every { prefs.getString("modo_tema", null) } returns null
        val tema = TemaPreferences(prefs)

        tema.guardar(ModoTema.CLARO)

        verify { editor.putString("modo_tema", "CLARO") }
        verify { editor.apply() }
        assertEquals(ModoTema.CLARO, tema.modo.value)
    }
}
