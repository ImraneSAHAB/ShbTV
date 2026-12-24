package fr.isahab.shbtv

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import fr.isahab.shbtv.ui.Coquille
import fr.isahab.shbtv.ui.EcranAccueil
import fr.isahab.shbtv.ui.EcranDirect
import fr.isahab.shbtv.ui.EcranFiche
import fr.isahab.shbtv.ui.EcranFilms
import fr.isahab.shbtv.ui.EcranLecteur
import fr.isahab.shbtv.ui.EcranPlaylist
import fr.isahab.shbtv.ui.EcranReglages
import fr.isahab.shbtv.ui.LocalPalette
import fr.isahab.shbtv.ui.ThemeShbTv

class MainActivity : ComponentActivity() {
    private val modele: Modele by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent { Appli(modele) }
    }
}

@Composable
fun Appli(m: Modele) {
    ThemeShbTv(m.theme) {
        BackHandler(enabled = m.pile.size > 1) { m.retour() }
        val e = m.pile.last()
        IconesSysteme(sombres = e !is Ecran.Lecteur && LocalPalette.current.fond.luminance() > 0.5f)
        // Chaque écran retrouve sa place dans la liste quand on revient dessus.
        rememberSaveableStateHolder().SaveableStateProvider(e::class.java.name) { Contenu(m, e) }
    }
}

@Composable
private fun Contenu(m: Modele, e: Ecran) {
    when (e) {
        is Ecran.Lecteur -> EcranLecteur(m, e)
        is Ecran.Fiche -> Coquille(m, Ecran.Films) { EcranFiche(m, e.entree) }
        Ecran.Accueil -> Coquille(m, e) { EcranAccueil(m) }
        Ecran.Direct -> Coquille(m, e) { EcranDirect(m) }
        Ecran.Films -> Coquille(m, e) { EcranFilms(m) }
        Ecran.Playlist -> Coquille(m, e) { EcranPlaylist(m) }
        Ecran.Reglages -> Coquille(m, e) { EcranReglages(m) }
    }
}

/** Heure, réseau et batterie restent lisibles sur le fond du thème. */
@Composable
private fun IconesSysteme(sombres: Boolean) {
    val fenetre = LocalActivity.current?.window ?: return
    val vue = LocalView.current
    SideEffect {
        WindowCompat.getInsetsController(fenetre, vue).run {
            isAppearanceLightStatusBars = sombres
            isAppearanceLightNavigationBars = sombres
        }
    }
}
