package fr.isahab.shbtv.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AbonnementTest {
    private val fin = "/get.php?username=lea&password=secret&type=m3u_plus&output=ts"

    @Test
    fun `accepte le serveur comme on le recoit`() {
        assertEquals("http://ex.test:8080$fin", Abonnement.adresse("ex.test:8080", "lea", "secret"))
        assertEquals("http://ex.test:8080$fin", Abonnement.adresse(" HTTP://ex.test:8080/ ", "lea ", " secret"))
        assertEquals("https://ex.test$fin", Abonnement.adresse("https://ex.test/player_api.php", "lea", "secret"))
        assertEquals("http://ex.test/tv$fin", Abonnement.adresse("ex.test/tv/get.php?username=x", "lea", "secret"))
    }

    @Test
    fun `protege les caracteres speciaux`() {
        assertEquals(
            "http://ex.test/get.php?username=l%C3%A9a%20b&password=a%26b%3D%2B%23&type=m3u_plus&output=ts",
            Abonnement.adresse("ex.test", "léa b", "a&b=+#"),
        )
    }

    @Test
    fun `refuse quand il manque quelque chose`() {
        assertNull(Abonnement.adresse("", "lea", "secret"))
        assertNull(Abonnement.adresse("ex.test", " ", "secret"))
        assertNull(Abonnement.adresse("ex.test", "lea", ""))
        assertNull(Abonnement.adresse("mon serveur", "lea", "secret"))
        assertNull(Abonnement.adresse("ftp://ex.test", "lea", "secret"))
    }
}
