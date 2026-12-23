package fr.isahab.shbtv.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PlaylistDeTestTest {
    @Test
    fun `la playlist d'exemple se range en chaines et en films`() {
        val titres = mutableListOf<Titre>()
        File("../exemples/test.m3u").bufferedReader().use { LecteurM3u.lire(it, titres::add) }
        assertEquals(5, titres.count { it.genre == Genre.DIRECT })
        assertEquals(listOf("Big Buck Bunny", "Tears of Steel", "Test fichier MKV"), titres.filter { it.genre == Genre.FILM }.map { it.nom })
    }
}
