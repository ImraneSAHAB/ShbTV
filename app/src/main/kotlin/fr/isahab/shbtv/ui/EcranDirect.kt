package fr.isahab.shbtv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.isahab.shbtv.Ecran
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Entree
import kotlinx.coroutines.launch

const val TOUTES = "Toutes"

@Composable
fun EcranDirect(m: Modele) {
    val p = LocalPalette.current
    val f = LocalFormat.current
    val compte = m.compte ?: return
    if (compte.directs == 0) {
        Vide("Pas de chaîne", "Ta playlist ne contient aucune chaîne en direct pour l'instant.", "Ouvrir Playlist") { m.onglet(Ecran.Playlist) }
        return
    }
    var categorie by rememberSaveable { mutableStateOf(TOUTES) }
    val categories by produceState(listOf(TOUTES), m.tour) { value = listOf(TOUTES) + m.io { m.base.categories(Genre.DIRECT) } }
    val pages by produceState<Pages?>(null, categorie, m.compte) {
        val cat = categorie.takeIf { it != TOUTES }
        value = Pages(m.base, Genre.DIRECT, cat, m.io { m.base.nombre(Genre.DIRECT, cat) })
    }
    var visee by rememberSaveable { mutableIntStateOf(0) }
    val liste = rememberLazyListState()
    val portee = rememberCoroutineScope()
    val cible = remember { FocusRequester() }

    val choisir = { c: String ->
        categorie = c
        visee = 0
        portee.launch { liste.scrollToItem(0) }
        Unit
    }

    if (f.etroit) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Categories(categories, categorie, TOUTES, choisir)
            pages?.let { ListeChaines(it, liste, Modifier.fillMaxSize().padding(horizontal = f.interieur)) { e -> m.ouvrir(Ecran.Lecteur(e)) } }
        }
        return
    }
    Row(Modifier.fillMaxSize().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LazyColumn(Modifier.width(200.dp).fillMaxHeight().focusGroup(), contentPadding = PaddingValues(bottom = f.bas)) {
            items(categories) { c -> Pastille(c, c == categorie, { choisir(c) }, Modifier.fillMaxWidth()) }
        }
        val lignes = pages ?: return@Row
        val depart = remember(lignes) { visee.coerceAtMost(lignes.total - 1) }
        ListeChaines(
            lignes, liste, Modifier.weight(1f).fillMaxHeight(),
            ligne = { i -> if (i == depart) Modifier.viser(cible, lignes) else Modifier },
            surFocus = { visee = it },
        ) { m.ouvrir(Ecran.Lecteur(it)) }
        val e = lignes[visee.coerceAtMost(lignes.total - 1)]
        Column(Modifier.width(248.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (e != null) {
                Affiche(e.titre, 16f / 9f, Modifier.fillMaxWidth(), logo = true)
                Texte(e.titre.nom, Textes.section, lignes = 2)
                Texte(e.titre.categorie, Textes.corps, couleur = p.doux, lignes = 2)
                BoutonFavori(m, e, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun BoutonFavori(m: Modele, e: Entree, modifier: Modifier = Modifier) {
    val favori by produceState(false, e, m.tour) { value = m.io { m.base.estFavori(e.titre.cle) } }
    Bouton(if (favori) "Retirer des favoris" else "Mettre en favori", { m.basculerFavori(e.titre.cle) }, modifier)
}

/**
 * @param enCours chaîne à l'écran, pour la reconnaître dans la liste
 * @param ligne ce qu'il faut ajouter à une ligne, comme le focus de départ
 */
@Composable
fun ListeChaines(
    pages: Pages,
    liste: LazyListState,
    modifier: Modifier = Modifier,
    enCours: Entree? = null,
    ligne: @Composable (Int) -> Modifier = { Modifier },
    surFocus: (Int) -> Unit = {},
    choisir: (Entree) -> Unit,
) {
    val p = LocalPalette.current
    val forme = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    LazyColumn(
        modifier.clip(forme).background(p.panneau).focusGroup(), liste,
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = LocalFormat.current.bas),
    ) {
        items(pages.total) { i ->
            val e = pages[i]
            val actuelle = e != null && e.id == enCours?.id
            Cible(
                onClick = { e?.let(choisir) },
                modifier = ligne(i).fillMaxWidth(),
                fond = if (actuelle) p.releve else Color.Transparent,
                fondActif = p.releve,
                surFocus = { surFocus(i) },
            ) {
                Row(Modifier.height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (e != null) {
                        Affiche(e.titre, 1.4f, Modifier.height(44.dp), logo = true)
                        Texte(e.titre.nom, Textes.fort, Modifier.weight(1f))
                        if (actuelle) Texte("À l'écran", Textes.petit, couleur = p.roi) else Texte("${i + 1}", Textes.petit, couleur = p.doux)
                    }
                }
            }
        }
    }
}
