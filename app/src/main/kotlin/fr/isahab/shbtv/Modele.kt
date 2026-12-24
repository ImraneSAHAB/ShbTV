package fr.isahab.shbtv

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.isahab.shbtv.donnees.Base
import fr.isahab.shbtv.donnees.Compte
import fr.isahab.shbtv.donnees.Entree
import fr.isahab.shbtv.donnees.ImportPlaylist
import fr.isahab.shbtv.donnees.MiseAJour
import fr.isahab.shbtv.donnees.NouvelleVersion
import fr.isahab.shbtv.donnees.Preferences
import fr.isahab.shbtv.donnees.Theme
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Ecran {
    data object Accueil : Ecran
    data object Direct : Ecran
    data object Films : Ecran
    data object Playlist : Ecran
    data object Reglages : Ecran
    data class Fiche(val entree: Entree) : Ecran
    data class Lecteur(val entree: Entree, val depuisLeDebut: Boolean = false) : Ecran
}

sealed interface EtatImport {
    data object Repos : EtatImport
    data class EnCours(val lus: Int) : EtatImport
    data class Fini(val lus: Int) : EtatImport
    data class Rate(val raison: String) : EtatImport
}

sealed interface EtatMaj {
    data object Repos : EtatMaj
    data object Recherche : EtatMaj
    data object AJour : EtatMaj
    data class Disponible(val version: NouvelleVersion) : EtatMaj
    data class Telechargement(val part: Float) : EtatMaj
    data object Installation : EtatMaj
    data class Rate(val raison: String) : EtatMaj
}

class Modele(app: Application) : AndroidViewModel(app) {
    val base = Base(app)
    private val preferences = Preferences(app)
    private val importateur = ImportPlaylist(base)
    private val maj = MiseAJour(app)

    val pile = mutableStateListOf<Ecran>(Ecran.Accueil)
    var theme by mutableStateOf(preferences.theme)
        private set
    var compte by mutableStateOf<Compte?>(null)
        private set
    var import by mutableStateOf<EtatImport>(EtatImport.Repos)
        private set
    var miseAJour by mutableStateOf<EtatMaj>(EtatMaj.Repos)
        private set
    var aUneAdresse by mutableStateOf(preferences.adressePlaylist != null)
        private set

    /** Change à chaque import ou favori, pour que les écrans relisent la base. */
    var tour by mutableIntStateOf(0)
        private set

    val version: String = BuildConfig.VERSION_NAME

    init {
        viewModelScope.launch {
            val lu = io { base.compte() }
            // Un import terminé entre-temps a déjà donné un compte plus récent.
            if (compte == null) compte = lu
        }
    }

    fun ouvrir(e: Ecran) {
        pile.add(e)
    }

    fun onglet(e: Ecran) {
        pile.clear()
        if (e != Ecran.Accueil) pile.add(Ecran.Accueil)
        pile.add(e)
    }

    fun retour() {
        if (pile.size > 1) pile.removeAt(pile.lastIndex)
    }

    fun changerTheme(t: Theme) {
        theme = t
        preferences.theme = t
    }

    fun importerAdresse(adresse: String) {
        importer { progres ->
            importateur.depuisAdresse(adresse, progres).also {
                if (it > 0) {
                    preferences.adressePlaylist = adresse
                    aUneAdresse = true
                }
            }
        }
    }

    fun actualiser() {
        preferences.adressePlaylist?.let(::importerAdresse)
    }

    /** Fichier choisi sur l'appareil. */
    fun importerDocument(uri: Uri) = importer("Ce fichier est illisible") { progres ->
        getApplication<Application>().contentResolver.openInputStream(uri)?.use { importateur.depuisFlux(it, progres) } ?: 0
    }

    /** Quelques chaînes gratuites et des films libres de droits, livrés avec l'appli, pour essayer sans abonnement. */
    fun importerTest() = importer { progres -> getApplication<Application>().assets.open("test.m3u").use { importateur.depuisFlux(it, progres) } }

    private fun importer(echec: String = SERVEUR_MUET, travail: (progres: (Int) -> Unit) -> Int) {
        if (import is EtatImport.EnCours) return
        import = EtatImport.EnCours(0)
        viewModelScope.launch(Dispatchers.IO) { executer(echec, travail) }
    }

    /** Appelé par la page du téléphone, sur son propre fil. */
    fun importerFichier(flux: InputStream): Int {
        if (import is EtatImport.EnCours) return 0
        import = EtatImport.EnCours(0)
        return executer(SERVEUR_MUET) { importateur.depuisFlux(flux, it) }
    }

    private fun executer(echec: String, travail: (progres: (Int) -> Unit) -> Int): Int {
        val n = try {
            travail { import = EtatImport.EnCours(it) }
        } catch (e: Exception) {
            // Le message d'origine peut contenir l'adresse complète : on ne l'affiche pas.
            import = EtatImport.Rate(if (e.message?.startsWith("Le serveur répond") == true) e.message!! else echec)
            return 0
        }
        import = if (n > 0) EtatImport.Fini(n) else EtatImport.Rate("Aucun titre trouvé dans cette playlist")
        if (n > 0) {
            compte = base.compte()
            tour++
        }
        return n
    }

    fun basculerFavori(cle: String) = lancerIo {
        base.basculerFavori(cle)
        tour++
    }

    fun noter(cle: String, position: Long, duree: Long) = lancerIo {
        base.noter(cle, position, duree)
        tour++
    }

    fun retenirChaine(cle: String) {
        preferences.derniereChaine = cle
    }

    fun derniereChaine(): Entree? = preferences.derniereChaine?.let(base::parCle)

    fun chercherMaj() {
        if (miseAJour == EtatMaj.Recherche || miseAJour is EtatMaj.Telechargement) return
        miseAJour = EtatMaj.Recherche
        lancerIo {
            miseAJour = try {
                maj.chercher()?.let(EtatMaj::Disponible) ?: EtatMaj.AJour
            } catch (e: Exception) {
                EtatMaj.Rate(raison(e))
            }
        }
    }

    fun installerMaj(v: NouvelleVersion) {
        miseAJour = EtatMaj.Telechargement(0f)
        lancerIo {
            miseAJour = try {
                val apk = maj.telecharger(v) { miseAJour = EtatMaj.Telechargement(it) }
                maj.installer(apk)
                EtatMaj.Installation
            } catch (e: Exception) {
                EtatMaj.Rate(raison(e))
            }
        }
    }

    private fun raison(e: Exception) = e.message?.takeIf { e::class == java.io.IOException::class } ?: "GitHub est injoignable, vérifie le réseau"

    suspend fun <T> io(travail: CoroutineScope.() -> T): T = withContext(Dispatchers.IO, travail)

    private fun lancerIo(travail: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { travail() }
    }

    override fun onCleared() = base.close()

    private companion object {
        const val SERVEUR_MUET = "Le serveur est injoignable ou l'adresse est fausse"
    }
}
