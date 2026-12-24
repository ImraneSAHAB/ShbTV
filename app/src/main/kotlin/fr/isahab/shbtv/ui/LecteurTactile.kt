package fr.isahab.shbtv.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.R
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Entree

/** Sens de l'écran pendant la lecture : celui de la main, ou celui demandé par un bouton. */
enum class Sens(val demande: Int) {
    LIBRE(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    LARGE(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
    DROIT(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT),
}

/** Tourne l'écran et cache l'heure et la batterie. Tout revient en place quand on quitte le lecteur. */
@Composable
fun CadreLecture(sens: Sens, pleinEcran: Boolean) {
    val activite = LocalActivity.current ?: return
    val vue = LocalView.current
    DisposableEffect(activite, sens) {
        activite.requestedOrientation = sens.demande
        onDispose { activite.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    if (pleinEcran) DisposableEffect(activite) {
        val barres = WindowCompat.getInsetsController(activite.window, vue)
        barres.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        barres.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { barres.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** @param nom vide quand il est déjà écrit sous l'image */
class Lecture(
    val nom: String,
    val etat: String,
    val direct: Boolean,
    val enPause: Boolean,
    val enErreur: Boolean,
    val position: Long,
    val duree: Long,
)

/**
 * Commandes posées sur l'image. Un appui les montre, un autre les cache.
 * @param decaler chaîne d'avant ou d'après en direct, dix secondes dans un film
 * @param agrandir null quand l'écran n'a pas à tourner, sur une tablette
 */
@Composable
fun BoxScope.CommandesTactiles(
    l: Lecture,
    visibles: Boolean,
    pleinEcran: Boolean,
    toucher: () -> Unit,
    retour: () -> Unit,
    basculer: () -> Unit,
    decaler: (Int) -> Unit,
    aller: (Long) -> Unit,
    garder: () -> Unit,
    agrandir: (() -> Unit)?,
) {
    Box(
        Modifier.matchParentSize().background(Color.Black.copy(alpha = if (visibles) 0.55f else 0f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = if (visibles) "Cacher les commandes" else "Montrer les commandes", onClick = toucher),
    )
    if (!visibles) return
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout).padding(if (pleinEcran) 16.dp else 4.dp)) {
        Row(Modifier.align(Alignment.TopStart).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoutonImage(R.drawable.ic_retour, "Retour", retour)
            Column(Modifier.weight(1f)) {
                if (l.nom.isNotEmpty()) Texte(l.nom, Textes.section, couleur = Color.White)
                Texte(l.etat, Textes.corps, couleur = Lavande, lignes = 2)
            }
        }
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            if (l.direct) BoutonImage(R.drawable.ic_precedent, "Chaîne précédente", { decaler(-1) }) else BoutonTexte("-10 s", "Reculer de 10 secondes") { decaler(-1) }
            if (l.enErreur) Bouton("Réessayer", basculer, principal = true)
            else BoutonImage(if (l.enPause) R.drawable.ic_lecture else R.drawable.ic_pause, if (l.enPause) "Lire" else "Pause", basculer, grand = true)
            if (l.direct) BoutonImage(R.drawable.ic_suivant, "Chaîne suivante", { decaler(1) }) else BoutonTexte("+10 s", "Avancer de 10 secondes") { decaler(1) }
        }
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!l.direct && l.duree > 0) Avance(l, aller, garder, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
            if (agrandir != null && l.direct) {
                BoutonImage(if (pleinEcran) R.drawable.ic_reduire else R.drawable.ic_agrandir, if (pleinEcran) "Quitter le plein écran" else "Plein écran", agrandir)
            }
        }
    }
}

/** Le film ne saute qu'au lever du doigt, sinon chaque pixel relancerait le chargement. */
@Composable
private fun Avance(l: Lecture, aller: (Long) -> Unit, garder: () -> Unit, modifier: Modifier) {
    var doigt by remember { mutableStateOf<Float?>(null) }
    val part = doigt ?: (l.position.toFloat() / l.duree)
    val partir by rememberUpdatedState { p: Float -> aller((p * l.duree).toLong()) }
    val tenir by rememberUpdatedState(garder)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Texte(horloge((part * l.duree).toLong()), Textes.fort, couleur = Color.White)
        Box(
            Modifier.weight(1f).height(48.dp).semantics { contentDescription = "Avancer dans le film" }.pointerInput(Unit) {
                awaitEachGesture {
                    val appui = awaitFirstDown()
                    fun suivre(x: Float) {
                        doigt = (x / size.width).coerceIn(0f, 1f)
                        tenir()
                    }
                    suivre(appui.position.x)
                    appui.consume()
                    val leve = horizontalDrag(appui.id) {
                        suivre(it.position.x)
                        it.consume()
                    }
                    if (leve) doigt?.let(partir)
                    doigt = null
                }
            },
            contentAlignment = Alignment.Center,
        ) { Cordon(part, Modifier.fillMaxWidth()) }
        Texte(horloge(l.duree), Textes.fort, couleur = Color.White)
    }
}

@Composable
private fun BoutonImage(@DrawableRes image: Int, nom: String, onClick: () -> Unit, grand: Boolean = false) =
    BoutonRond(nom, onClick, grand) { Icone(image, Color.White, if (grand) Modifier.size(32.dp) else Modifier) }

@Composable
private fun BoutonTexte(texte: String, nom: String, onClick: () -> Unit) = BoutonRond(nom, onClick, grand = false) { Texte(texte, Textes.fort, couleur = Color.White) }

@Composable
private fun BoutonRond(nom: String, onClick: () -> Unit, grand: Boolean, contenu: @Composable () -> Unit) {
    val geste = remember { MutableInteractionSource() }
    val appuye by geste.collectIsPressedAsState()
    Box(
        Modifier.size(if (grand) 64.dp else 48.dp).clip(CircleShape).alpha(if (appuye) 0.6f else 1f)
            .background(if (grand) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(geste, indication = null, role = Role.Button, onClick = onClick).semantics { contentDescription = nom },
        contentAlignment = Alignment.Center,
    ) { contenu() }
}

/** Sous l'image, quand le téléphone est droit : les autres chaînes de la catégorie, pour changer sans quitter. */
@Composable
fun PageChaine(m: Modele, enCours: Entree, choisir: (Entree) -> Unit) {
    val p = LocalPalette.current
    val categorie = enCours.titre.categorie
    val lue by produceState<Pair<Pages, Int>?>(null, categorie, m.compte) {
        value = m.io { Pages(m.base, Genre.DIRECT, categorie, m.base.nombre(Genre.DIRECT, categorie)) to m.base.rang(enCours) }
    }
    Column(Modifier.fillMaxSize().background(p.fond).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texte(enCours.titre.nom, Textes.section, lignes = 2)
                Texte(categorie, Textes.corps, couleur = p.doux)
            }
            BoutonFavori(m, enCours)
        }
        val (pages, rang) = lue ?: return@Column
        ListeChaines(pages, rememberLazyListState((rang - 1).coerceAtLeast(0)), Modifier.fillMaxSize(), enCours, choisir = choisir)
    }
}
