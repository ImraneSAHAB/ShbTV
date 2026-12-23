package fr.isahab.shbtv

import androidx.test.core.app.ApplicationProvider
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.core.Titre
import fr.isahab.shbtv.donnees.Base
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class BaseTest {
    private val base = Base(ApplicationProvider.getApplicationContext(), null)

    @After
    fun fermer() = base.close()

    private fun remplir(vararg t: Titre) = base.remplacer { ajouter -> t.forEach(ajouter); t.size }

    private fun chaine(nom: String, cat: String = "FR") = Titre("d:$nom", Genre.DIRECT, nom, cat, "http://ex.test/$nom")

    private fun film(nom: String) = Titre("f:$nom", Genre.FILM, nom, "Action", "http://ex.test/$nom.mp4", annee = 2020)

    @Test
    fun `un import rate garde l'ancienne playlist`() {
        remplir(chaine("Une"), film("Film"))
        runCatching { base.remplacer { it(chaine("Deux")); throw IOException() } }
        base.remplacer { 0 }
        assertEquals("Une", base.page(Genre.DIRECT, null, 0, 10).single().titre.nom)
        assertEquals(1, base.compte().films)
    }

    @Test
    fun `zappe en boucle dans la categorie`() {
        remplir(chaine("A"), chaine("X", "Sport"), chaine("B"))
        val a = base.parCle("d:A")!!
        val b = base.voisine(a, 1)!!
        assertEquals("B", b.titre.nom)
        assertEquals("A", base.voisine(b, 1)!!.titre.nom)
        assertEquals("B", base.voisine(a, -1)!!.titre.nom)
    }

    @Test
    fun `favoris et reprise survivent a un nouvel import`() {
        remplir(film("Film"))
        assertTrue(base.basculerFavori("f:Film"))
        base.noter("f:Film", 600_000, 6_000_000)
        remplir(film("Autre"), film("Film"))
        assertEquals("Film", base.favoris(Genre.FILM).single().titre.nom)
        assertEquals(600_000, base.aReprendre().single().second.position)
        assertFalse(base.basculerFavori("f:Film"))
    }

    @Test
    fun `un film termine n'est plus a reprendre`() {
        remplir(film("Film"))
        base.noter("f:Film", 600_000, 6_000_000)
        base.noter("f:Film", 5_900_000, 6_000_000)
        assertNull(base.reprise("f:Film"))
    }
}
