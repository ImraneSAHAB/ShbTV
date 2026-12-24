package fr.isahab.shbtv

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import coil3.request.ImageRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
class AffichesTest {
    @Test
    fun `l'appli donne son nom aux sites des affiches`() {
        val contexte = ApplicationProvider.getApplicationContext<Application>()
        var nom: String? = null
        ServerSocket(0).use { serveur ->
            thread {
                serveur.accept().use { client ->
                    nom = client.getInputStream().bufferedReader().lineSequence().takeWhile { it.isNotEmpty() }.firstOrNull { it.startsWith("User-Agent:") }
                    client.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".encodeToByteArray())
                }
            }
            runBlocking { ShbTvApp().newImageLoader(contexte).execute(ImageRequest.Builder(contexte).data("http://127.0.0.1:${serveur.localPort}/a.png").build()) }
        }
        assertEquals("User-Agent: ShbTV/${BuildConfig.VERSION_NAME} (Android)", nom)
    }
}
