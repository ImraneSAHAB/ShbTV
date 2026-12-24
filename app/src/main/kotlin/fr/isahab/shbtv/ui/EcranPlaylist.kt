package fr.isahab.shbtv.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.isahab.shbtv.EtatImport
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.donnees.RecepteurTelephone
import java.text.NumberFormat
import java.util.Locale

/** Quelques chaînes gratuites et des films libres de droits, pour essayer ShbTV sans abonnement. */
private const val PLAYLIST_TEST = "https://raw.githubusercontent.com/ImraneSAHAB/ShbTV/features-ima/exemples/test.m3u"

private fun nombre(n: Int) = NumberFormat.getIntegerInstance(Locale.FRANCE).format(n)

@Composable
fun EcranPlaylist(m: Modele) {
    val p = LocalPalette.current
    val f = LocalFormat.current
    var adresseTelephone by remember { mutableStateOf<String?>(null) }
    // La page pour le téléphone s'arrête dès qu'on quitte cet écran. Déjà sur le téléphone, elle ne sert à rien.
    if (!f.tactile) DisposableEffect(Unit) {
        val r = RecepteurTelephone(m::importerAdresse, m::importerFichier)
        adresseTelephone = runCatching { r.demarrer() }.getOrNull()
        onDispose { r.arreter() }
    }
    var saisie by remember { mutableStateOf("") }
    var champActif by remember { mutableStateOf(false) }
    val cible = remember { FocusRequester() }
    val champ = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val valider: () -> Unit = {
        val adresse = saisie.trim()
        if (adresse.isEmpty()) champ.requestFocus()
        else m.importerAdresse(if ("://" in adresse) adresse else "http://$adresse")
    }

    val choixFichier = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(m::importerDocument) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = f.interieur, end = f.interieur, top = 16.dp, bottom = f.bas),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Texte("Ta playlist", f.titre)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val bloc = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(p.panneau).padding(if (f.etroit) 20.dp else 24.dp)
            if (!f.tactile) Column(bloc, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Texte("Depuis ton téléphone", Textes.section)
                if (adresseTelephone != null) {
                    Texte("Connecte-le au même Wi-Fi que la télé et ouvre cette adresse :", Textes.corps, couleur = p.doux, lignes = 2)
                    Texte(adresseTelephone!!, Textes.section, couleur = p.roi, lignes = 2)
                } else {
                    Texte("La télé n'est pas sur un réseau local", Textes.corps, couleur = p.doux, lignes = 2)
                }
            }
            Column(bloc, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Texte(if (f.tactile) "Adresse de la playlist" else "Avec la télécommande", Textes.section)
                val forme = RoundedCornerShape(10.dp)
                BasicTextField(
                    value = saisie,
                    onValueChange = { saisie = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(champ).onFocusChanged { champActif = it.isFocused }
                        // Sans ça, le champ garde haut et bas pour lui et la télécommande reste coincée dedans.
                        .onPreviewKeyEvent {
                            val sens = when (it.key) {
                                Key.DirectionUp -> FocusDirection.Up
                                Key.DirectionDown -> FocusDirection.Down
                                else -> return@onPreviewKeyEvent false
                            }
                            it.type != KeyEventType.KeyDown || focus.moveFocus(sens)
                        },
                    textStyle = Textes.corps.copy(color = p.encre),
                    singleLine = true,
                    cursorBrush = SolidColor(p.roi),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { valider() }),
                    decorationBox = { texte ->
                        Box(Modifier.border(if (champActif) 3.dp else 1.dp, if (champActif) p.roi else p.doux, forme).padding(12.dp)) {
                            if (saisie.isEmpty()) Texte("http://", Textes.corps, couleur = p.doux)
                            texte()
                        }
                    },
                )
                // Le focus arrive ici et pas dans le champ, sinon le clavier de la télé cacherait l'adresse pour le téléphone.
                Bouton(
                    if (saisie.isBlank() && !f.tactile) "Taper une adresse" else "Charger", valider,
                    Modifier.viser(cible).then(if (f.tactile) Modifier.fillMaxWidth() else Modifier), principal = true,
                )
                if (f.tactile) Bouton("Choisir un fichier .m3u", { choixFichier.launch("*/*") }, Modifier.fillMaxWidth())
            }
        }
        val compte = m.compte
        val vide = compte == null || compte.vide
        val (texte, couleur) = when (val i = m.import) {
            is EtatImport.EnCours -> "${nombre(i.lus)} titres lus" to p.encre
            is EtatImport.Fini -> "${nombre(i.lus)} titres chargés" to p.encre
            is EtatImport.Rate -> i.raison to p.direct
            EtatImport.Repos -> (if (vide) "Aucune playlist pour l'instant" else "${nombre(compte.directs)} chaînes, ${nombre(compte.films)} films et ${nombre(compte.episodes)} épisodes") to p.doux
        }
        val suite = @Composable {
            Texte(texte, Textes.corps, couleur = couleur, lignes = 2)
            if (m.aUneAdresse) Bouton("Actualiser la playlist", m::actualiser)
            else if (vide) Bouton("Essayer avec la playlist de test", { m.importerAdresse(PLAYLIST_TEST) })
        }
        if (f.etroit) suite()
        else Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) { suite() }
    }
}
