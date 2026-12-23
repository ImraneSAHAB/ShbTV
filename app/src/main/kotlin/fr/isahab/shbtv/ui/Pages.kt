package fr.isahab.shbtv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Base
import fr.isahab.shbtv.donnees.Entree
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Fenêtre glissante sur la base : quelques pages en mémoire, jamais toute la liste. */
@Stable
class Pages(private val base: Base, private val genre: Genre, private val categorie: String?, val total: Int) {
    private val pages = mutableStateMapOf<Int, List<Entree>>()

    @Composable
    operator fun get(i: Int): Entree? {
        val page = i / TAILLE
        LaunchedEffect(this, page) { charger(page) }
        return pages[page]?.getOrNull(i % TAILLE)
    }

    private suspend fun charger(page: Int) {
        if (page in pages) return
        val lue = withContext(Dispatchers.IO) { base.page(genre, categorie, page * TAILLE, TAILLE) }
        pages[page] = lue
        pages.keys.filter { abs(it - page) > GARDEES }.forEach(pages::remove)
    }

    private companion object {
        const val TAILLE = 60
        const val GARDEES = 2
    }
}
