package fr.isahab.shbtv

import androidx.test.core.app.ApplicationProvider
import fr.isahab.shbtv.donnees.MiseAJour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class MiseAJourTest {
    private val maj = MiseAJour(ApplicationProvider.getApplicationContext(), "x/y")

    private fun json(empreinte: String = """"digest":"sha256:abc",""") =
        """{"tag_name":"v0.2.0","body":"Du neuf","assets":[{"name":"notes.txt"},{"name":"ShbTV.apk",$empreinte"size":12,"browser_download_url":"https://ex.test/a.apk"}]}"""

    @Test
    fun `trouve l'APK de la nouvelle version`() {
        val v = maj.lire(json(), "0.1.0")!!
        assertEquals("v0.2.0", v.numero)
        assertEquals("https://ex.test/a.apk", v.apk)
        assertEquals("abc", v.sha256)
    }

    @Test
    fun `ne propose rien si l'appli est a jour`() = assertNull(maj.lire(json(), "0.2.0"))

    @Test
    fun `refuse une version sans empreinte`() {
        assertThrows(IOException::class.java) { maj.lire(json(""), "0.1.0") }
    }
}
