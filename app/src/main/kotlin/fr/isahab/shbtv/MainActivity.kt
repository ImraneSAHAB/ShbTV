package fr.isahab.shbtv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import fr.isahab.shbtv.ui.Coquille
import fr.isahab.shbtv.ui.EcranAccueil
import fr.isahab.shbtv.ui.EcranDirect
import fr.isahab.shbtv.ui.EcranFiche
import fr.isahab.shbtv.ui.EcranFilms
import fr.isahab.shbtv.ui.EcranLecteur
import fr.isahab.shbtv.ui.EcranPlaylist
import fr.isahab.shbtv.ui.EcranReglages
import fr.isahab.shbtv.ui.ThemeShbTv

class MainActivity : ComponentActivity() {
    private val modele: Modele by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Appli(modele) }
    }
}

@Composable
fun Appli(m: Modele) {
    ThemeShbTv(m.theme) {
        BackHandler(enabled = m.pile.size > 1) { m.retour() }
        val e = m.pile.last()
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
