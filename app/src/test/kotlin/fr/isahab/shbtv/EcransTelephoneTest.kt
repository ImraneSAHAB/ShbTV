package fr.isahab.shbtv

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.platform.app.InstrumentationRegistry
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Theme
import fr.isahab.shbtv.ui.CommandesTactiles
import fr.isahab.shbtv.ui.Lecture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** Parcourt l'appli au doigt, sur un téléphone tenu droit puis couché. */
@Config(qualifiers = "w360dp-h780dp-port-notnight-xxhdpi")
class EcransTelephoneTest : BancEcrans(
    // Le lecteur vidéo veut revenir sur le fil principal après chaque lecture de la base. La règle v2 s'en charge,
    // mais elle force le mode tactile : la télé garde donc l'ancienne.
    createAndroidComposeRule<ComponentActivity>(),
) {
    init {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    }

    private fun toucher(texte: String) {
        regle.onNode(hasText(texte) and hasClickAction()).performClick()
        regle.waitForIdle()
    }

    @Test
    fun `tous les onglets sont a portee, reglages compris`() {
        val m = lancer()
        attendre("Regarder")
        for (nom in listOf("Accueil", "Direct", "Films", "Playlist", "Réglages")) regle.onNode(hasText(nom) and hasClickAction()).assertIsDisplayed()
        photo("tel-accueil")
        toucher("Films")
        attendre("Le dernier toit")
        photo("tel-films")
        toucher("Réglages")
        attendre("Thème")
        regle.onNodeWithText("Rechercher une mise à jour").assertIsDisplayed()
        photo("tel-reglages")
        toucher("Nuit")
        assertEquals(Theme.NUIT, m.theme)
        toucher("Accueil")
        attendre("Regarder")
        photo("tel-accueil-nuit")
    }

    @Test
    fun `sans playlist, on colle une adresse, on choisit un fichier ou on essaie`() {
        val m = lancer(playlist = false)
        attendre("Ajoute ta playlist")
        photo("tel-vide")
        toucher("Ajouter ma playlist")
        assertEquals(Ecran.Playlist, m.pile.last())
        regle.onNodeWithText("Choisir un fichier .m3u").assertIsDisplayed()
        regle.onNodeWithText("Essayer avec la playlist de test").assertIsDisplayed()
        regle.onNodeWithText("Avec la télécommande").assertDoesNotExist()
        photo("tel-playlist")
        toucher("Charger")
        regle.onNode(hasSetTextAction()).assertIsFocused()
        toucher("Identifiants")
        photo("tel-identifiants")
        regle.onNodeWithContentDescription("Serveur").performTextInput("127.0.0.1:1")
        toucher("Charger")
        regle.onNodeWithContentDescription("Identifiant").assertIsFocused().performTextInput("lea")
        regle.onNodeWithContentDescription("Mot de passe").performTextInput("secret")
        toucher("Charger")
        attendre("Le serveur est injoignable ou l'adresse est fausse")
        toucher("Essayer avec la playlist de test")
        regle.waitUntil(5_000) { m.compte?.directs == 5 && m.compte?.films == 3 }
    }

    @Test
    fun `une chaine s'ouvre au-dessus de sa liste, puis en plein ecran`() {
        val m = lancer()
        toucher("Direct")
        attendre("Dessin Club")
        photo("tel-direct")
        toucher("Grand Angle")
        assertTrue(m.pile.last() is Ecran.Lecteur)
        attendre("À l'écran")
        photo("tel-lecteur")
        toucher("Bitume")
        regle.waitUntil(5_000) { regle.onAllNodes(hasText("Mettre en favori")).fetchSemanticsNodes().isNotEmpty() }
        toucher("Mettre en favori")
        regle.waitUntil(5_000) { m.base.favoris(Genre.DIRECT).any { it.titre.nom == "Bitume" } }
        regle.onNodeWithContentDescription("Plein écran").performClick()
        regle.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, regle.activity.requestedOrientation)
        m.retour()
        regle.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, regle.activity.requestedOrientation)
    }

    @Test
    fun `fiche d'un film`() {
        val m = lancer()
        m.ouvrir(Ecran.Fiche(m.base.page(Genre.FILM, null, 2, 1).single()))
        attendre("Depuis le début")
        photo("tel-fiche")
        toucher("Mettre en favori")
        attendre("Retirer des favoris")
    }

    @Test
    @Config(qualifiers = "w780dp-h360dp-land-notnight-xxhdpi")
    fun `couche, les onglets repassent en haut`() {
        val m = lancer()
        attendre("Regarder")
        photo("tel-large-accueil")
        toucher("Réglages")
        attendre("Thème")
        photo("tel-large-reglages")
        toucher("Playlist")
        attendre("Choisir un fichier .m3u")
        photo("tel-large-playlist")
        toucher("Direct")
        attendre("Grand Angle")
        photo("tel-large-direct")
        m.ouvrir(Ecran.Fiche(m.base.page(Genre.FILM, null, 2, 1).single()))
        attendre("Depuis le début")
        photo("tel-large-fiche")
    }

    @Test
    @Config(qualifiers = "w780dp-h360dp-land-notnight-xxhdpi")
    fun `retour quitte le plein ecran avant de quitter la chaine`() {
        val m = lancer()
        m.ouvrir(Ecran.Lecteur(m.base.page(Genre.DIRECT, null, 0, 1).single()))
        regle.waitForIdle()
        regle.runOnUiThread { regle.activity.onBackPressedDispatcher.onBackPressed() }
        regle.waitForIdle()
        assertTrue(m.pile.last() is Ecran.Lecteur)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, regle.activity.requestedOrientation)
        m.retour()
        regle.waitForIdle()
        m.ouvrir(Ecran.Lecteur(m.base.page(Genre.FILM, null, 0, 1).single()))
        regle.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, regle.activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "w780dp-h360dp-land-notnight-xxhdpi")
    fun `le doigt avance dans le film une seule fois, au lever`() {
        val sauts = mutableListOf<Long>()
        val lecture = Lecture("Le passager du 6h12", "Polar", direct = false, enPause = false, enErreur = false, position = 1_200_000, duree = 6_600_000)
        regle.setContent {
            Box(Modifier.fillMaxSize().background(Color(0xFF3A5A6E))) {
                CommandesTactiles(lecture, true, true, {}, {}, {}, {}, { sauts += it }, {}, {})
            }
        }
        photo("tel-commandes-film")
        val barre = regle.onNode(hasContentDescription("Avancer dans le film"))
        barre.performTouchInput { swipeRight(startX = left + 10, endX = centerX) }
        regle.waitForIdle()
        assertEquals(1, sauts.size)
        assertEquals(3_300_000.0, sauts.single().toDouble(), 60_000.0)
        barre.performTouchInput { click(centerLeft) }
        regle.waitForIdle()
        assertEquals(2, sauts.size)
        assertEquals(0L, sauts.last())
    }
}
