package fr.isahab.shbtv.core

enum class Genre { DIRECT, FILM, EPISODE }

/**
 * Une entrée de la playlist.
 *
 * [cle] identifie le titre d'un import à l'autre (favoris, reprise). Elle ne contient
 * jamais l'adresse complète, qui porte souvent les identifiants de l'abonnement.
 */
data class Titre(
    val cle: String,
    val genre: Genre,
    val nom: String,
    val categorie: String,
    val url: String,
    val logo: String? = null,
    val annee: Int? = null,
    val serie: String? = null,
    val saison: Int? = null,
    val episode: Int? = null,
)
