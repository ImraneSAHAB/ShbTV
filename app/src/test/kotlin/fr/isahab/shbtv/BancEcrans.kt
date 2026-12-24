package fr.isahab.shbtv

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import fr.isahab.shbtv.core.Genre
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Ouvre l'appli avec une playlist inventée et garde une image de chaque écran dans build/captures. */
@RunWith(RobolectricTestRunner::class)
abstract class BancEcrans(
    @get:Rule val regle: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> = createAndroidComposeRule<ComponentActivity>(),
) {
    protected fun lancer(playlist: Boolean = true): Modele {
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

    protected fun attendre(texte: String) = regle.waitUntil(5_000) { regle.onAllNodes(hasText(texte)).fetchSemanticsNodes().isNotEmpty() }

    protected fun photo(nom: String) {
        regle.waitForIdle()
        val f = File("build/captures/$nom.png").apply { parentFile!!.mkdirs() }
        f.outputStream().use { regle.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
