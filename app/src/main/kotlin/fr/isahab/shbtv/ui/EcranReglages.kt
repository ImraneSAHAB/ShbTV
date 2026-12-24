package fr.isahab.shbtv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.isahab.shbtv.EtatMaj
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.donnees.Theme

@Composable
fun EcranReglages(m: Modele) {
    val p = LocalPalette.current
    val f = LocalFormat.current
    val cible = remember { FocusRequester() }
    val liste = rememberLazyListState()
    val remontee = rememberRemontee(liste)
    LazyColumn(Modifier.fillMaxSize().then(remontee.page), liste, contentPadding = PaddingValues(start = f.interieur, end = f.interieur, top = 16.dp, bottom = f.bas), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Texte("Réglages", f.titre) }
        item {
            Column(remontee.premier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Texte("Thème", Textes.section)
                for (rangee in Theme.entries.chunked(if (f.etroit) 2 else 6)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (t in rangee) CarteTheme(t, t == m.theme, { m.changerTheme(t) }, Modifier.weight(1f).let { if (t == m.theme) it.viser(cible) else it })
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.panneau).padding(if (f.etroit) 20.dp else 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Texte("Mises à jour", Textes.section)
                val etat = m.miseAJour
                val (texte, couleur) = when (etat) {
                    EtatMaj.Repos -> "Version ${m.version} installée" to p.doux
                    EtatMaj.Recherche -> "Recherche sur GitHub" to p.doux
                    EtatMaj.AJour -> "Tu as déjà la dernière version, la ${m.version}" to p.encre
                    is EtatMaj.Disponible -> "La version ${etat.version.numero.removePrefix("v")} est disponible" to p.encre
                    is EtatMaj.Telechargement -> "Téléchargement, ${(etat.part * 100).toInt()} %" to p.encre
                    EtatMaj.Installation -> "Confirme l'installation${if (f.tactile) "" else " sur la télé"}" to p.encre
                    is EtatMaj.Rate -> etat.raison to p.direct
                }
                Texte(texte, Textes.corps, couleur = couleur, lignes = 2)
                if (etat is EtatMaj.Disponible && etat.version.notes.isNotEmpty()) Texte(etat.version.notes, Textes.petit, couleur = p.doux, lignes = 6)
                if (etat is EtatMaj.Telechargement) Cordon(etat.part, Modifier.fillMaxWidth())
                // Un seul bouton, toujours là : la télécommande ne perd jamais sa place.
                Bouton(if (etat is EtatMaj.Disponible) "Installer" else "Rechercher une mise à jour", { if (etat is EtatMaj.Disponible) m.installerMaj(etat.version) else m.chercherMaj() }, principal = etat is EtatMaj.Disponible)
            }
        }
    }
}

@Composable
private fun CarteTheme(t: Theme, choisi: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val a = palette(t, isSystemInDarkTheme())
    Cible(onClick, modifier.semantics { selected = choisi }, rayon = 14.dp, fond = p.panneau, fondActif = p.releve) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val forme = RoundedCornerShape(8.dp)
            Box(Modifier.fillMaxWidth().height(64.dp).clip(forme).background(a.fond).border(2.dp, p.trait, forme).padding(10.dp)) {
                Box(Modifier.size(44.dp, 28.dp).background(a.panneau, RoundedCornerShape(6.dp)))
                Box(Modifier.align(Alignment.BottomEnd).size(32.dp, 12.dp).background(a.roi, RoundedCornerShape(4.dp)))
            }
            Texte(t.nom, Textes.fort)
            Texte(if (choisi) "Choisi" else "", Textes.petit, couleur = p.roi)
        }
    }
}
