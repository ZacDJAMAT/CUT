package com.saturne.cut.domain.social

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FriendCodeRulesTest {

    private val format = Regex("^[A-HJ-NP-Z2-9]{8}$")

    @Test
    fun `un code tire a 8 caracteres de l'alphabet`() {
        val random = Random(42)
        repeat(200) { assertTrue(format.matches(FriendCodeRules.newCode(random))) }
    }

    @Test
    fun `la meme graine donne le meme code`() {
        assertEquals(FriendCodeRules.newCode(Random(7)), FriendCodeRules.newCode(Random(7)))
    }

    @Test
    fun `la saisie est mise en majuscules sans espaces`() {
        assertEquals("ABCD2345", FriendCodeRules.normalize(" abcd 2345\n"))
    }

    @Test
    fun `une saisie invalide n'est pas un code`() {
        assertNull(FriendCodeRules.normalize(""))
        assertNull(FriendCodeRules.normalize("ABCD234"))
        assertNull(FriendCodeRules.normalize("ABCD23456"))
        // 0, O, 1 et I n'existent pas dans l'alphabet
        assertNull(FriendCodeRules.normalize("ABCD2340"))
        assertNull(FriendCodeRules.normalize("ABCD234O"))
        assertNull(FriendCodeRules.normalize("ABCD2341"))
        assertNull(FriendCodeRules.normalize("ABCD234I"))
        assertNull(FriendCodeRules.normalize("ABCD-234"))
    }

    @Test
    fun `les constantes sont celles des regles Firestore`() {
        assertEquals(8, FriendCodeRules.LENGTH)
        assertEquals(10, FriendCodeRules.REQUEST_COOLDOWN_S)
        assertEquals(5, FriendCodeRules.INVITE_COOLDOWN_S)
        assertEquals(30, FriendCodeRules.REQUEST_RETENTION_DAYS)
    }
}
