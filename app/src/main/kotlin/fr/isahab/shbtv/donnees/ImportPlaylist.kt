package fr.isahab.shbtv.donnees

import fr.isahab.shbtv.core.LecteurM3u
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class ImportPlaylist(private val base: Base) {

    /** Télécharge et range la playlist au fil de l'eau, sans la garder en mémoire. */
    fun depuisAdresse(adresse: String, progres: (Int) -> Unit): Int {
        val connexion = ouvrir(adresse)
        try {
            return depuisFlux(connexion.inputStream, progres)
        } finally {
            connexion.disconnect()
        }
    }

    fun depuisFlux(flux: InputStream, progres: (Int) -> Unit): Int {
        var lus = 0
        return base.remplacer { ajouter ->
            LecteurM3u.lire(flux.bufferedReader()) { titre ->
                ajouter(titre)
                if (++lus % 500 == 0) progres(lus)
            }
        }
    }

    /** HttpURLConnection ne suit pas les redirections entre http et https, fréquentes ici. */
    private fun ouvrir(adresse: String): HttpURLConnection {
        var url = URL(adresse)
        repeat(6) {
            if (url.protocol != "http" && url.protocol != "https") throw IOException("Adresse refusée")
            val c = url.openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = false
            val code = c.responseCode
            if (code in 200..299) return c
            val suite = c.getHeaderField("Location")
            c.disconnect()
            if (code !in 300..399 || suite == null) throw IOException("Le serveur répond $code")
            url = URL(url, suite)
        }
        throw IOException("Trop de redirections")
    }
}
