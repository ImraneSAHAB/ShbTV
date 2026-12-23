package fr.isahab.shbtv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import fr.isahab.shbtv.Ecran
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Entree
import fr.isahab.shbtv.donnees.Reprise
import java.util.Calendar

private class ContenuAccueil(
    val une: Entree?,
    val reprises: List<Pair<Entree, Reprise>>,
    val chaines: List<Entree>,
    val filmsFavoris: List<Entree>,
    val films: List<Entree>,
)

@Composable
fun EcranAccueil(m: Modele) {
    val compte = m.compte ?: return
    if (compte.vide) {
        Vide("Ajoute ta playlist", "Envoie-la depuis ton téléphone ou tape son adresse. ShbTV range tout seul les chaînes et les films.", "Ajouter ma playlist") { m.onglet(Ecran.Playlist) }
        return
    }
    val contenu by produceState<ContenuAccueil?>(null, m.tour) {
        value = m.io {
            val chaines = m.base.favoris(Genre.DIRECT)
            ContenuAccueil(
                une = m.derniereChaine() ?: chaines.firstOrNull() ?: m.base.page(Genre.DIRECT, null, 0, 1).firstOrNull(),
                reprises = m.base.aReprendre(),
                chaines = chaines,
                filmsFavoris = m.base.favoris(Genre.FILM),
                films = m.base.page(Genre.FILM, null, 0, 20),
            )
        }
    }
    val c = contenu ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = MargeHaut), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { Une(m, c) }
        rangee("Reprendre", c.reprises) { (e, r) -> CarteFilm(e.titre, { m.ouvrir(Ecran.Fiche(e)) }, Modifier.width(132.dp), r) }
        rangee("Chaînes favorites", c.chaines) { e -> CarteChaine(e.titre, { m.ouvrir(Ecran.Lecteur(e)) }, Modifier.width(184.dp)) }
        rangee("Films favoris", c.filmsFavoris) { e -> CarteFilm(e.titre, { m.ouvrir(Ecran.Fiche(e)) }, Modifier.width(132.dp)) }
        rangee("Films", c.films) { e -> CarteFilm(e.titre, { m.ouvrir(Ecran.Fiche(e)) }, Modifier.width(132.dp)) }
    }
}

private fun <T> LazyListScope.rangee(titre: String, elements: List<T>, carte: @Composable (T) -> Unit) {
    if (elements.isEmpty()) return
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texte(titre, Textes.section)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(elements) { carte(it) } }
        }
    }
}

/** Le perso est accoudé au-dessus de la carte principale. */
@Composable
private fun Une(m: Modele, c: ContenuAccueil) {
    val p = LocalPalette.current
    val compte = m.compte ?: return
    val cible = remember { FocusRequester() }
    val e = c.une ?: c.films.firstOrNull() ?: return
    val direct = e.titre.genre == Genre.DIRECT
    Column {
        Row(Modifier.fillMaxWidth().height(116.dp)) {
            Column(Modifier.weight(1f).align(Alignment.CenterVertically), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texte(moment(), Textes.titre)
                Texte("${compte.directs} chaînes et ${compte.films} films", Textes.corps, couleur = p.doux)
            }
            Perso(Modifier.padding(end = 40.dp).size(172.dp, 118.dp).align(Alignment.Bottom).offset(y = 3.dp))
        }
        val forme = RoundedCornerShape(20.dp)
        Row(
            Modifier.fillMaxWidth().clip(forme).background(p.panneau).border(3.dp, p.trait, forme).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Affiche(e.titre, 16f / 9f, Modifier.width(224.dp), logo = direct)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texte(if (direct) "En direct" else "Film", Textes.fort, couleur = if (direct) p.direct else p.doux)
                Texte(e.titre.nom, Textes.titre, lignes = 2)
                Texte(e.titre.categorie, Textes.corps, couleur = p.doux)
            }
            Bouton("Regarder", { m.ouvrir(if (direct) Ecran.Lecteur(e) else Ecran.Fiche(e)) }, Modifier.viser(cible), principal = true)
        }
    }
}

private fun moment(): String {
    val c = Calendar.getInstance()
    val jour = listOf("Dimanche", "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi")[c.get(Calendar.DAY_OF_WEEK) - 1]
    return jour + when (c.get(Calendar.HOUR_OF_DAY)) {
        in 0..4 -> ", la nuit"
        in 5..11 -> " matin"
        in 12..17 -> " après-midi"
        else -> " soir"
    }
}
