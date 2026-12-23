package fr.isahab.shbtv.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LecteurM3uTest {

    private fun lire(texte: String): List<Titre> = buildList {
        LecteurM3u.lire(texte.trimIndent().reader().buffered()) { add(it) }
    }

    @Test
    fun `separe direct, films et episodes`() {
        val titres = lire(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="une.fr" tvg-logo="http://ex.test/une.png" group-title="FR, général",Une HD
            http://ex.test:8080/user/pass/101
            #EXTINF:-1 group-title="Action",Grand film (2021)
            http://ex.test/movie/user/pass/202.mkv
            #EXTINF:-1 group-title="Séries FR",Ma série S02 E03 Le retour
            http://ex.test/series/user/pass/303.mp4
            """,
        )
        assertEquals(listOf(Genre.DIRECT, Genre.FILM, Genre.EPISODE), titres.map { it.genre })
        assertEquals("FR, général", titres[0].categorie)
        assertEquals("http://ex.test/une.png", titres[0].logo)
        assertEquals("Grand film", titres[1].nom)
        assertEquals(2021, titres[1].annee)
        with(titres[2]) {
            assertEquals("Ma série", serie)
            assertEquals(2, saison)
            assertEquals(3, episode)
            assertEquals("Le retour", nom)
        }
    }

    @Test
    fun `la cle ne contient pas les identifiants`() {
        val t = lire("#EXTINF:-1,Une\nhttp://ex.test/moi/secret/101.ts").single()
        assertFalse(t.cle.contains("secret") || t.cle.contains("moi"))
    }

    @Test
    fun `garde les virgules du nom et accepte EXTGRP`() {
        val t = lire("#EXTINF:-1 tvg-id=\"\",Un, deux, trois\n#EXTGRP:Jeux\nhttp://ex.test/a.m3u8").single()
        assertEquals("Un, deux, trois", t.nom)
        assertEquals("Jeux", t.categorie)
        assertEquals(Genre.DIRECT, t.genre)
        assertNull(t.logo)
    }

    @Test
    fun `un film qui s'appelle comme une annee garde son nom`() {
        val t = lire("#EXTINF:-1,2012\nhttp://ex.test/movie/a/b/1.mp4").single()
        assertEquals("2012", t.nom)
        assertNull(t.annee)
    }

    @Test
    fun `ignore ce qui n'est pas une adresse web`() {
        assertTrue(lire("#EXTM3U\n#EXTINF:-1,Local\nfile:///etc/passwd\nn'importe quoi").isEmpty())
    }

    @Test
    fun `une adresse sans entete reste lisible`() {
        assertEquals("flux.m3u8", lire("http://ex.test/flux.m3u8").single().nom)
    }

    @Test
    fun `lit une grosse playlist sans tout garder`() {
        val source = sequence {
            repeat(40_000) { yield("#EXTINF:-1 group-title=\"G${it % 40}\",Chaîne $it\nhttp://ex.test/$it.ts\n") }
        }.joinToString("").reader().buffered()
        var vus = 0
        assertEquals(40_000, LecteurM3u.lire(source) { vus++ })
        assertEquals(40_000, vus)
    }
}
