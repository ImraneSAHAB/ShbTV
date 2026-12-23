package fr.isahab.shbtv.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun `compare les numeros et pas le texte`() {
        assertTrue(Version.estPlusRecente("v0.10.0", "0.9.3"))
        assertTrue(Version.estPlusRecente("1.0.1", "1.0"))
        assertFalse(Version.estPlusRecente("v1.0.0", "1.0"))
        assertFalse(Version.estPlusRecente("0.9", "0.10"))
        assertFalse(Version.estPlusRecente("derniere", "0.1.0"))
    }
}
