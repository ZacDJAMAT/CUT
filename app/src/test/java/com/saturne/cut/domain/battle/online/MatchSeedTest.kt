package com.saturne.cut.domain.battle.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

/** Graine tirée à deux : engagement de l'hôte, vérification, combinaison des deux secrets. */
class MatchSeedTest {
    private val code = "ABC234"
    private val host = "00112233445566778899aabbccddeeff"
    private val guest = "ffeeddccbbaa99887766554433221100"

    /** Valeurs calculées hors de l'app (Python hashlib) : les deux appareils, quels qu'ils soient, trouvent les mêmes. */
    @Test fun commitAndCombine_matchAReferenceImplementation() {
        assertEquals("3f10b09dfd3c5380cc46972c1a3ec8f227843a8fe0762d4c21d7f37b7fdc2698", MatchSeed.commit(code, host))
        assertEquals(-8298219149078593417L, MatchSeed.combine(code, host, guest))
    }

    @Test fun verify_acceptsOnlyTheCommittedSecret_forThisMatch() {
        val hash = MatchSeed.commit(code, host)
        assertTrue(MatchSeed.verify(code, host, hash))
        assertFalse(MatchSeed.verify(code, guest, hash))
        assertFalse(MatchSeed.verify("ABC235", host, hash))
        assertFalse(MatchSeed.verify(code, host, hash.replaceFirst('3', '4')))
        assertFalse(MatchSeed.verify(code, host.uppercase(), MatchSeed.commit(code, host.uppercase())))
        assertFalse(MatchSeed.verify(code, "", MatchSeed.commit(code, "")))
    }

    @Test fun combine_dependsOnBothSecrets_andTheirRoles() {
        val seed = MatchSeed.combine(code, host, guest)
        assertEquals(seed, MatchSeed.combine(code, host, guest))
        assertNotEquals(seed, MatchSeed.combine(code, guest, host))
        assertNotEquals(seed, MatchSeed.combine(code, host, host))
        assertNotEquals(seed, MatchSeed.combine("ABC235", host, guest))
    }

    @Test fun newSecret_isWellFormed_andFresh() {
        val random = SecureRandom()
        val secrets = List(50) { MatchSeed.newSecret(random) }
        assertTrue(secrets.all(MatchSeed::isWellFormed))
        assertEquals(secrets.size, secrets.toSet().size)
        assertFalse(MatchSeed.isWellFormed("xyz"))
        assertFalse(MatchSeed.isWellFormed(host + "0"))
    }
}
