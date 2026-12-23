package fr.isahab.shbtv.core

import java.io.BufferedReader

/**
 * Lit une playlist M3U ligne par ligne et rend chaque titre au fur et à mesure.
 * Rien n'est gardé en mémoire : une playlist de 40 000 titres passe sur une télé à 1 Go.
 */
object LecteurM3u {

    private const val SANS_CATEGORIE = "Autres"

    private val videos = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "wmv", "flv")
    private val episode = Regex("""^(.*?)[\s._:-]*\bS(\d{1,2})[\s._-]*E(\d{1,4})(?!\d)[\s._:-]*(.*)$""", RegexOption.IGNORE_CASE)
    private val annee = Regex("""^(.+?)[\s._-]*[(\[]?((?:19|20)\d\d)[)\]]?\s*$""")

    private class Entete(val nom: String, val attributs: Map<String, String>, var categorie: String?)

    /** @return le nombre de titres lus */
    fun lire(source: BufferedReader, surTitre: (Titre) -> Unit): Int {
        var nombre = 0
        var entete: Entete? = null
        while (true) {
            val ligne = (source.readLine() ?: break).trim().removePrefix("\uFEFF")
            when {
                ligne.isEmpty() -> Unit
                ligne.startsWith("#EXTINF", ignoreCase = true) -> entete = lireEntete(ligne)
                ligne.startsWith("#EXTGRP:", ignoreCase = true) ->
                    ligne.substring(8).trim().takeIf { it.isNotEmpty() }?.let { entete?.categorie = it }
                ligne.startsWith("#") -> Unit
                else -> {
                    if (estAdresse(ligne)) {
                        surTitre(trier(ligne, entete))
                        nombre++
                    }
                    entete = null
                }
            }
        }
        return nombre
    }

    private fun estAdresse(ligne: String) =
        ligne.startsWith("http://", ignoreCase = true) || ligne.startsWith("https://", ignoreCase = true)

    private fun lireEntete(ligne: String): Entete {
        val attributs = HashMap<String, String>(8)
        var finAttributs = 0
        var i = ligne.indexOf("=\"")
        while (i >= 0) {
            var debut = i
            while (debut > 0 && (ligne[debut - 1].isLetterOrDigit() || ligne[debut - 1] == '-' || ligne[debut - 1] == '_')) debut--
            val fin = ligne.indexOf('"', i + 2)
            if (fin < 0) break
            attributs[ligne.substring(debut, i).lowercase()] = ligne.substring(i + 2, fin).trim()
            finAttributs = fin + 1
            i = ligne.indexOf("=\"", finAttributs)
        }
        val virgule = ligne.indexOf(',', finAttributs)
        val nom = if (virgule >= 0) ligne.substring(virgule + 1).trim() else ""
        return Entete(
            nom = nom.ifEmpty { attributs["tvg-name"].orEmpty() },
            attributs = attributs,
            categorie = attributs["group-title"]?.takeIf { it.isNotEmpty() },
        )
    }

    private fun trier(url: String, entete: Entete?): Titre {
        val chemin = url.substringAfter("://").substringAfter('/', "").substringBefore('?').substringBefore('#')
        val fichier = chemin.substringAfterLast('/')
        val nom = entete?.nom?.takeIf { it.isNotEmpty() } ?: fichier.ifEmpty { "Sans nom" }
        val categorie = entete?.categorie ?: SANS_CATEGORIE
        val logo = entete?.attributs?.get("tvg-logo")?.takeIf { estAdresse(it) }
        val video = fichier.substringAfterLast('.', "").lowercase() in videos
        val dossier = "/$chemin"

        val e = episode.find(nom)
        val dansSeries = dossier.contains("/series/", ignoreCase = true)
        val categorieSerie = categorie.contains("serie", ignoreCase = true) || categorie.contains("série", ignoreCase = true)
        if (dansSeries || e != null && (video || categorieSerie)) {
            val serie = e?.groupValues?.get(1)?.trim()?.ifEmpty { categorie } ?: nom
            val numero = e?.groupValues?.get(3)?.toIntOrNull()
            return Titre(
                cle = "e:$nom|$fichier",
                genre = Genre.EPISODE,
                nom = e?.groupValues?.get(4)?.trim()?.ifEmpty { null } ?: numero?.let { "Épisode $it" } ?: nom,
                categorie = categorie,
                url = url,
                logo = logo,
                serie = serie,
                saison = e?.groupValues?.get(2)?.toIntOrNull() ?: 1,
                episode = numero,
            )
        }
        if (video || dossier.contains("/movie/", ignoreCase = true)) {
            val a = annee.find(nom)
            return Titre(
                cle = "f:$nom|$fichier",
                genre = Genre.FILM,
                nom = a?.groupValues?.get(1) ?: nom,
                categorie = categorie,
                url = url,
                logo = logo,
                annee = a?.groupValues?.get(2)?.toIntOrNull(),
            )
        }
        return Titre("d:$nom|$fichier", Genre.DIRECT, nom, categorie, url, logo)
    }
}
