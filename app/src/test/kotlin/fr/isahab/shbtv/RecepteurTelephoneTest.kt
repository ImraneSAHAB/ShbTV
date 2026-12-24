package fr.isahab.shbtv

import fr.isahab.shbtv.donnees.RecepteurTelephone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class RecepteurTelephoneTest {
    private var adresse: String? = null
    private var fichier = ""
    private val r = RecepteurTelephone({ adresse = it }, { f -> fichier = f.reader().readText(); fichier.lines().size })
    private val page = r.demarrer("127.0.0.1")!!

    @After
    fun arreter() = r.arreter()

    private fun envoyer(chemin: String, corps: String? = null): Int {
        val c = URL(chemin).openConnection() as HttpURLConnection
        if (corps != null) {
            c.doOutput = true
            c.outputStream.use { it.write(corps.encodeToByteArray()) }
        }
        return c.responseCode
    }

    @Test
    fun `recoit une adresse et un fichier`() {
        assertEquals(200, envoyer(page))
        assertEquals(200, envoyer("$page/adresse", "http%3A%2F%2Fex.test%2Fget.php%3Fu%3Da%2526b"))
        assertEquals("http://ex.test/get.php?u=a%26b", adresse)
        assertEquals(200, envoyer("$page/fichier", "#EXTM3U\nhttp://ex.test/é"))
        assertTrue(fichier.endsWith("é"))
    }

    @Test
    fun `recoit des identifiants`() {
        assertEquals(400, envoyer("$page/identifiants", "ex.test:8080\nlea\n"))
        assertEquals(null, adresse)
        assertEquals(200, envoyer("$page/identifiants", "ex.test:8080\nlea\na&b"))
        assertEquals("http://ex.test:8080/get.php?username=lea&password=a%26b&type=m3u_plus&output=ts", adresse)
    }

    @Test
    fun `refuse sans le bon code`() {
        assertEquals(404, envoyer(page.substringBeforeLast('/') + "/", "http://ex.test"))
        assertEquals(400, envoyer("$page/adresse", "file%3A%2F%2F%2Fetc"))
        assertEquals(null, adresse)
    }
}
