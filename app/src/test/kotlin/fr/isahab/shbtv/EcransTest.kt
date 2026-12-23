package fr.isahab.shbtv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Theme
import fr.isahab.shbtv.ui.TuileClaire
import fr.isahab.shbtv.ui.TuileSombre
import fr.isahab.shbtv.ui.tuilePour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/** Parcourt l'appli avec les touches de la télécommande, en 960 x 540 dp comme une vraie télé. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-notnight-xhdpi")
class EcransTest {
    init {
        // Une télé se pilote à la télécommande, pas au doigt.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @get:Rule
    val regle = createAndroidComposeRule<ComponentActivity>()

    private fun lancer(playlist: Boolean = true): Modele {
        val m = Modele(ApplicationProvider.getApplicationContext())
        if (playlist) {
            val texte = buildString {
                val chaines = listOf("Tribune 1", "Minuit Ciné", "Grand Angle", "Le Fil", "Bitume", "Deuxième manche", "Dessin Club", "Marmite", "Lagune", "Radar")
                chaines.forEachIndexed { i, n -> append("#EXTINF:-1 tvg-logo=\"http://ex.test/$i.png\" group-title=\"${if (i % 2 == 0) "Sport" else "Cinéma"}\",$n\nhttp://ex.test/$i.ts\n") }
                val films = listOf("Le dernier toit", "Coupure générale", "Le passager du 6h12", "Le retour des baleines", "Les gardiens du phare", "Sables", "Dernier service", "Match retour")
                repeat(200) { append("#EXTINF:-1 group-title=\"${if (it % 3 == 0) "Polar" else "Drame"}\",${films.getOrElse(it) { _ -> "Film $it" }} (2024)\nhttp://ex.test/$it.mp4\n") }
            }
            m.importerFichier(texte.byteInputStream())
            m.base.page(Genre.FILM, null, 2, 2).forEachIndexed { i, e -> m.base.noter(e.titre.cle, 2_000_000L * (i + 1), 6_600_000) }
            m.base.basculerFavori(m.base.page(Genre.DIRECT, null, 1, 1).single().titre.cle)
        }
        regle.setContent { Appli(m) }
        regle.waitForIdle()
        return m
    }

    private fun attendre(texte: String) = regle.waitUntil(5_000) { regle.onAllNodes(hasText(texte)).fetchSemanticsNodes().isNotEmpty() }

    private fun touche(k: Key) {
        regle.onNode(isFocused()).performKeyInput { pressKey(k) }
        regle.waitForIdle()
    }

    private fun photo(nom: String) {
        regle.waitForIdle()
        val f = File("build/captures/$nom.png").apply { parentFile!!.mkdirs() }
        f.outputStream().use { regle.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `sans playlist, OK mene a l'ecran playlist`() {
        val m = lancer(playlist = false)
        attendre("Ajoute ta playlist")
        photo("vide")
        touche(Key.DirectionCenter)
        attendre("Depuis ton téléphone")
        photo("playlist")
        assertEquals(Ecran.Playlist, m.pile.last())
        touche(Key.DirectionCenter)
        regle.onNode(hasSetTextAction()).assertIsFocused().performTextInput("ex.test/liste.m3u")
        touche(Key.DirectionDown)
        regle.onNode(hasText("Charger")).assertIsFocused()
    }

    @Test
    fun `de l'accueil a la fiche d'un film avec la telecommande`() {
        val m = lancer()
        attendre("Regarder")
        photo("accueil")
        touche(Key.DirectionDown)
        photo("accueil-bas")
        touche(Key.DirectionCenter)
        assertTrue(m.pile.last() is Ecran.Fiche)
        attendre("Depuis le début")
        photo("fiche")
        touche(Key.DirectionRight)
        touche(Key.DirectionRight)
        touche(Key.DirectionCenter)
        attendre("Retirer des favoris")
        assertEquals(1, m.base.favoris(Genre.FILM).size)
    }

    @Test
    fun `direct, favori depuis le panneau`() {
        val m = lancer()
        m.onglet(Ecran.Direct)
        attendre("Dessin Club")
        attendre("Mettre en favori")
        touche(Key.DirectionDown)
        touche(Key.DirectionDown)
        photo("direct")
        touche(Key.DirectionRight)
        touche(Key.DirectionCenter)
        regle.waitUntil(5_000) { m.base.favoris(Genre.DIRECT).size == 2 }
        touche(Key.DirectionLeft)
        touche(Key.DirectionLeft)
        photo("direct-categories")
    }

    /** Logo détouré : un disque de cette couleur sur du vide. */
    private fun logo(couleur: Int, fond: Int = Color.TRANSPARENT) = createBitmap(120, 60).apply {
        eraseColor(fond)
        Canvas(this).drawCircle(60f, 30f, 28f, Paint().apply { color = couleur })
    }

    @Test
    fun `le logo remplace les initiales, qui restent s'il manque`() {
        val contexte = ApplicationProvider.getApplicationContext<Context>()
        val logos = mapOf("http://ex.test/0.png" to logo(Color.WHITE), "http://ex.test/1.png" to logo(Color.rgb(40, 60, 160)))
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(contexte).components {
                add(Interceptor { chaine ->
                    val image = logos[chaine.request.data] ?: return@Interceptor ErrorResult(null, chaine.request, IOException("404"))
                    SuccessResult(image.asImage(), chaine.request)
                })
            }.build(),
        )
        lancer().onglet(Ecran.Direct)
        attendre("GA")
        photo("direct-logos")
        regle.onNodeWithText("T1").assertDoesNotExist()
        regle.onNodeWithText("MC").assertDoesNotExist()
    }

    @Test
    fun `la tuile garde le logo lisible`() {
        assertEquals(TuileSombre, tuilePour(logo(Color.WHITE)))
        assertEquals(TuileClaire, tuilePour(logo(Color.BLACK)))
        assertEquals(androidx.compose.ui.graphics.Color.Red, tuilePour(logo(Color.WHITE, Color.RED)))
    }

    @Test
    fun `la grille defile et garde peu de pages`() {
        val m = lancer()
        m.onglet(Ecran.Films)
        attendre("Le dernier toit")
        photo("films")
        repeat(20) { touche(Key.DirectionDown) }
        attendre("Film 120")
        photo("films-bas")
        touche(Key.DirectionCenter)
        val ouvert = (m.pile.last() as Ecran.Fiche).entree.titre.nom
        attendre("Mettre en favori")
        m.retour()
        attendre(ouvert)
        regle.onNode(isFocused()).assert(hasAnyDescendant(hasText(ouvert)) or hasText(ouvert, substring = true))
    }

    @Test
    fun `changer de theme avec la telecommande`() {
        val m = lancer()
        m.onglet(Ecran.Reglages)
        attendre("Thème")
        photo("reglages")
        repeat(4) { touche(Key.DirectionRight) }
        touche(Key.DirectionCenter)
        assertEquals(Theme.NUIT, m.theme)
        assertEquals(Theme.NUIT, fr.isahab.shbtv.donnees.Preferences(ApplicationProvider.getApplicationContext()).theme)
        photo("reglages-nuit")
        m.onglet(Ecran.Accueil)
        attendre("Regarder")
        photo("accueil-nuit")
    }
}
