package fr.isahab.shbtv.donnees

import android.content.Context
import androidx.core.content.edit

enum class Theme(val nom: String) { AUTO("Automatique"), CIEL("Ciel"), LAVANDE("Lavande"), SABLE("Sable"), NUIT("Nuit"), NOIR("Noir") }

class Preferences(contexte: Context) {
    private val p = contexte.getSharedPreferences("shbtv", Context.MODE_PRIVATE)

    var theme: Theme
        get() = Theme.entries.find { it.name == p.getString("theme", null) } ?: Theme.AUTO
        set(v) = p.edit { putString("theme", v.name) }

    /** Contient les identifiants de l'abonnement : à ne jamais afficher ni écrire dans un journal. */
    var adressePlaylist: String?
        get() = p.getString("playlist", null)
        set(v) = p.edit { putString("playlist", v) }

    var derniereChaine: String?
        get() = p.getString("chaine", null)
        set(v) = p.edit { putString("chaine", v) }
}
