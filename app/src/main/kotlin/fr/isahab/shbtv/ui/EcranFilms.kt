package fr.isahab.shbtv.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import fr.isahab.shbtv.Ecran
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Entree
import fr.isahab.shbtv.donnees.Reprise
import kotlinx.coroutines.launch

@Composable
fun EcranFilms(m: Modele) {
    val f = LocalFormat.current
    val compte = m.compte ?: return
    if (compte.films == 0) {
        Vide("Pas de film", "Ta playlist ne contient aucun film pour l'instant.", "Ouvrir Playlist") { m.onglet(Ecran.Playlist) }
        return
    }
    var categorie by rememberSaveable { mutableStateOf(TOUTES) }
    val categories by produceState(listOf(TOUTES), m.tour) { value = listOf(TOUTES) + m.io { m.base.categories(Genre.FILM) } }
    val pages by produceState<Pages?>(null, categorie, m.compte) {
        val cat = categorie.takeIf { it != TOUTES }
        value = Pages(m.base, Genre.FILM, cat, m.io { m.base.nombre(Genre.FILM, cat) })
    }
    val grille = rememberLazyGridState()
    var dernier by rememberSaveable { mutableIntStateOf(0) }
    val cible = remember { FocusRequester() }
    val portee = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Categories(categories, categorie, "Tous") { c ->
            categorie = c
            dernier = 0
            portee.launch { grille.scrollToItem(0) }
        }
        val films = pages ?: return
        LazyVerticalGrid(
            GridCells.Adaptive(if (f.etroit) 100.dp else 130.dp), Modifier.fillMaxSize().focusGroup(), grille,
            contentPadding = PaddingValues(start = f.interieur, end = f.interieur, bottom = f.bas),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(films.total) { i ->
                val e = films[i]
                val vise = if (i == dernier.coerceAtMost(films.total - 1)) Modifier.viser(cible, films) else Modifier
                CarteFilm(e?.titre, {
                    dernier = i
                    e?.let { m.ouvrir(Ecran.Fiche(it)) }
                }, vise)
            }
        }
    }
}

@Composable
fun EcranFiche(m: Modele, e: Entree) {
    val p = LocalPalette.current
    val f = LocalFormat.current
    val cible = remember { FocusRequester() }
    val etat by produceState<Pair<Boolean, Reprise?>?>(null, e, m.tour) {
        value = m.io { m.base.estFavori(e.titre.cle) to m.base.reprise(e.titre.cle) }
    }
    val (favori, reprise) = etat ?: return
    val actions = @Composable { modifier: Modifier ->
        Bouton(if (reprise != null) "Reprendre à ${horloge(reprise.position)}" else "Regarder", { m.ouvrir(Ecran.Lecteur(e)) }, modifier.viser(cible), principal = true)
        if (reprise != null) Bouton("Depuis le début", { m.ouvrir(Ecran.Lecteur(e, depuisLeDebut = true)) }, modifier)
        Bouton(if (favori) "Retirer des favoris" else "Mettre en favori", { m.basculerFavori(e.titre.cle) }, modifier)
    }
    val infos = @Composable {
        Texte(e.titre.nom, f.titre, lignes = 3)
        Texte(listOfNotNull(e.titre.annee?.toString(), e.titre.categorie).joinToString(", "), Textes.corps, couleur = p.doux, lignes = 2)
        if (reprise != null) Texte("Encore ${duree(reprise.duree - reprise.position)}", Textes.corps, couleur = p.doux)
    }
    if (f.etroit) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Affiche(e.titre, 2f / 3f, Modifier.width(128.dp), reprise = reprise)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { infos() }
            }
            actions(Modifier.fillMaxWidth())
        }
        return
    }
    Row(Modifier.fillMaxSize().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Affiche(e.titre, 2f / 3f, Modifier.width(if (f.tactile) 160.dp else 240.dp), reprise = reprise)
        Column(Modifier.weight(1f).align(Alignment.Top).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            infos()
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions(Modifier) }
        }
    }
}

fun horloge(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun duree(ms: Long): String {
    val m = (ms / 60_000).coerceAtLeast(1)
    return if (m < 60) "$m min" else "%d h %02d".format(m / 60, m % 60)
}
