package fr.isahab.shbtv.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import fr.isahab.shbtv.Ecran
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.R
import fr.isahab.shbtv.core.Titre
import fr.isahab.shbtv.donnees.Reprise
import android.graphics.Color as AndroidColor

/** Marges de sécurité : beaucoup de télés rognent les bords de l'image. */
val MargeCote = 48.dp
val MargeHaut = 27.dp

@Composable
fun Texte(
    texte: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    couleur: Color = LocalPalette.current.encre,
    lignes: Int = 1,
    align: TextAlign = TextAlign.Unspecified,
) = BasicText(texte, modifier, style.copy(color = couleur, textAlign = align), overflow = TextOverflow.Ellipsis, maxLines = lignes)

/** Élément atteignable à la télécommande : un contour montre où on est. */
@Composable
fun Cible(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rayon: Dp = 10.dp,
    fond: Color = Color.Transparent,
    fondActif: Color = fond,
    contour: Color = LocalPalette.current.roi,
    surFocus: () -> Unit = {},
    alignement: Alignment = Alignment.CenterStart,
    contenu: @Composable BoxScope.(actif: Boolean) -> Unit,
) {
    var actif by remember { mutableStateOf(false) }
    val forme = RoundedCornerShape(rayon)
    Box(
        modifier
            .onFocusChanged {
                if (it.isFocused && !actif) surFocus()
                actif = it.isFocused
            }
            .border(3.dp, if (actif) contour else Color.Transparent, RoundedCornerShape(rayon + 3.dp))
            .padding(3.dp)
            .clip(forme)
            .background(if (actif) fondActif else fond)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = alignement,
    ) { contenu(actif) }
}

@Composable
fun Bouton(texte: String, onClick: () -> Unit, modifier: Modifier = Modifier, principal: Boolean = false) {
    val p = LocalPalette.current
    Cible(
        onClick, modifier,
        fond = if (principal) p.roi else p.releve,
        fondActif = if (principal) p.roi else p.cordon,
        contour = if (principal) p.encre else p.roi,
        alignement = Alignment.Center,
    ) {
        Texte(texte, Textes.fort, Modifier.padding(horizontal = 20.dp, vertical = 10.dp), if (principal) p.surRoi else p.encre)
    }
}

@Composable
fun Pastille(texte: String, choisie: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, surFocus: () -> Unit = {}) {
    val p = LocalPalette.current
    Cible(onClick, modifier, rayon = 8.dp, fond = if (choisie) p.encre else Color.Transparent, fondActif = if (choisie) p.encre else p.panneau, surFocus = surFocus) {
        Texte(texte, Textes.fort, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), if (choisie) p.fond else p.doux)
    }
}

/** La barre de progression est un cordon de capuche, embout compris. */
@Composable
fun Cordon(part: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.height(12.dp), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.cordon))
        Row(Modifier.fillMaxWidth(part.coerceIn(0.03f, 1f)), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.roi))
            Box(Modifier.size(16.dp, 12.dp).background(Color.White, RoundedCornerShape(4.dp)).border(2.dp, Encre, RoundedCornerShape(4.dp)))
        }
    }
}

private fun initiales(nom: String) = nom.split(' ', '-', '_', '|', ':').filter { it.firstOrNull()?.isLetterOrDigit() == true }
    .take(2).joinToString("") { it.take(1) }.uppercase()

/** Un logo est souvent détouré : blanc, il disparaît sur une tuile claire. On regarde ses couleurs pour choisir la sienne. */
internal fun tuilePour(logo: Bitmap): Color {
    val cote = 32
    var pleins = 0
    var clairs = 0
    for (i in 0 until cote * cote) {
        val c = logo.getPixel(i % cote * logo.width / cote, i / cote * logo.height / cote)
        if (AndroidColor.alpha(c) < 128) continue
        pleins++
        if (AndroidColor.luminance(c) > 0.6f) clairs++
    }
    // Image sans transparence : la tuile prend la couleur de son coin.
    if (pleins > cote * cote * 0.97f) return Color(logo.getPixel(0, 0))
    return if (clairs > pleins * 0.5f) TuileSombre else TuileClaire
}

/** Affiche ou logo, avec le nom à sa place tant que l'image manque. */
@Composable
fun Affiche(t: Titre, ratio: Float, modifier: Modifier = Modifier, logo: Boolean = false, reprise: Reprise? = null) {
    val p = LocalPalette.current
    val contexte = LocalContext.current
    var tuile by remember(t.logo) { mutableStateOf<Color?>(null) }
    Box(
        modifier.aspectRatio(ratio).clip(RoundedCornerShape(12.dp)).background(tuile ?: p.releve),
        contentAlignment = Alignment.Center,
    ) {
        if (tuile == null) Texte(if (logo) initiales(t.nom) else t.nom, Textes.section, Modifier.padding(12.dp), lignes = 4, align = TextAlign.Center)
        if (t.logo != null) {
            AsyncImage(
                // Une image gardée par la puce graphique ne laisse pas lire ses couleurs.
                model = remember(t.logo, logo) { ImageRequest.Builder(contexte).data(t.logo).allowHardware(!logo).build() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(if (logo) 0.76f else 1f),
                contentScale = if (logo) ContentScale.Fit else ContentScale.Crop,
                onSuccess = { tuile = if (logo) tuilePour(it.result.image.toBitmap()) else p.releve },
            )
        }
        if (reprise != null) {
            Cordon(reprise.position.toFloat() / reprise.duree, Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth())
        }
    }
}

/** @param t null tant que la page se charge : la carte reste là pour garder le focus */
@Composable
fun CarteFilm(t: Titre?, onClick: () -> Unit, modifier: Modifier = Modifier, reprise: Reprise? = null) {
    Cible(onClick, modifier, rayon = 12.dp) {
        if (t == null) Box(Modifier.fillMaxWidth().aspectRatio(0.54f))
        else Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Affiche(t, 2f / 3f, Modifier.fillMaxWidth(), reprise = reprise)
            Texte(t.nom, Textes.fort, Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp))
            Texte(listOfNotNull(t.annee?.toString(), t.categorie).joinToString(", "), Textes.petit, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp), LocalPalette.current.doux)
        }
    }
}

@Composable
fun CarteChaine(t: Titre, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Cible(onClick, modifier, rayon = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Affiche(t, 16f / 9f, Modifier.fillMaxWidth(), logo = true)
            Texte(t.nom, Textes.fort, Modifier.padding(4.dp))
        }
    }
}

@Composable
fun Perso(modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.perso), null, modifier, alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)

/** Fond et barre d'onglets communs à tous les écrans sauf le lecteur. */
@Composable
fun Coquille(m: Modele, actuel: Ecran, contenu: @Composable BoxScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.fond).padding(start = MargeCote, end = MargeCote, top = MargeHaut)) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Texte("ShbTV", Textes.section)
            Spacer(Modifier.width(20.dp))
            for ((nom, e) in listOf("Accueil" to Ecran.Accueil, "Direct" to Ecran.Direct, "Films" to Ecran.Films)) Onglet(m, nom, e, actuel)
            Spacer(Modifier.weight(1f))
            Onglet(m, "Playlist", Ecran.Playlist, actuel)
            Onglet(m, "Réglages", Ecran.Reglages, actuel)
        }
        Box(Modifier.fillMaxWidth().weight(1f), content = contenu)
    }
}

@Composable
private fun Onglet(m: Modele, nom: String, e: Ecran, actuel: Ecran) =
    Pastille(nom, e == actuel, onClick = { if (e != actuel || m.pile.last() != e) m.onglet(e) })

@Composable
fun Vide(titre: String, texte: String, bouton: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    val cible = remember { FocusRequester() }
    Column(
        Modifier.padding(top = 16.dp).clip(RoundedCornerShape(18.dp)).background(p.panneau).padding(32.dp).width(560.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Texte(titre, Textes.titre, lignes = 2)
        Texte(texte, Textes.corps, couleur = p.doux, lignes = 4)
        Bouton(bouton, onClick, Modifier.padding(top = 12.dp).viser(cible), principal = true)
    }
}

/** Donne le focus à cet élément à l'arrivée sur l'écran. */
@Composable
fun Modifier.viser(cible: FocusRequester, cle: Any? = Unit): Modifier {
    LaunchedEffect(cle) { runCatching { cible.requestFocus() } }
    return focusRequester(cible)
}
