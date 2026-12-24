package fr.isahab.shbtv.core

import java.net.URLEncoder

/** Fabrique l'adresse de la playlist avec le serveur, l'identifiant et le mot de passe donnés par l'abonnement. */
object Abonnement {
    private val SERVEUR = Regex("""(https?://)?([^\s/?#]+)([^\s?#]*)(\?\S*)?""", RegexOption.IGNORE_CASE)
    private val PAGE = Regex("""/[^/]*\.php$""", RegexOption.IGNORE_CASE)

    /** @return null s'il manque quelque chose ou si le serveur ne ressemble pas à une adresse */
    fun adresse(serveur: String, identifiant: String, motDePasse: String): String? {
        if (identifiant.isBlank() || motDePasse.isBlank()) return null
        val (protocole, hote, chemin) = SERVEUR.matchEntire(serveur.trim())?.destructured ?: return null
        if (hote.endsWith(':')) return null
        // Certains collent l'adresse entière, avec get.php ou player_api.php au bout.
        val dossier = chemin.replace(PAGE, "").trimEnd('/')
        return "${protocole.lowercase().ifEmpty { "http://" }}$hote$dossier/get.php" +
            "?username=${encoder(identifiant)}&password=${encoder(motDePasse)}&type=m3u_plus&output=ts"
    }

    private fun encoder(v: String) = URLEncoder.encode(v.trim(), "UTF-8").replace("+", "%20")
}
