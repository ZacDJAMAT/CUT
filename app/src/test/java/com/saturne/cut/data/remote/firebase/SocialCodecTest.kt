package com.saturne.cut.data.remote.firebase

import com.google.firebase.Timestamp
import com.saturne.cut.domain.social.DuelRecord
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.domain.social.GameInvite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class SocialCodecTest {

    private fun friend(vararg overrides: Pair<String, Any?>) =
        mapOf<String, Any?>(SocialFields.NAME to "Alice", SocialFields.SINCE to Timestamp(Date(5_000L))) + overrides

    private fun request(vararg overrides: Pair<String, Any?>) = mapOf<String, Any?>(
        SocialFields.FROM to "alice", SocialFields.TO to "bob", SocialFields.FROM_NAME to "Alice",
        SocialFields.STATUS to "pending", SocialFields.CREATED_AT to Timestamp(Date(1_000L)),
        SocialFields.EXPIRES_AT to Timestamp(Date(9_000L)),
    ) + overrides

    private fun invite(vararg overrides: Pair<String, Any?>) = mapOf<String, Any?>(
        SocialFields.FROM to "alice", SocialFields.TO to "bob", SocialFields.FROM_NAME to "Alice",
        SocialFields.CODE to "ABC234", SocialFields.CREATED_AT to Timestamp(Date(1_000L)),
        SocialFields.EXPIRES_AT to Timestamp(Date(9_000L)),
    ) + overrides

    // ---- amis

    @Test
    fun `un ami valide est decode`() {
        assertEquals(Friend("alice", "Alice", 5_000L), decodeFriend("alice", friend()))
    }

    @Test
    fun `un ami dont la date serveur n'est pas encore posee reste lisible`() {
        assertEquals(Friend("alice", "Alice", null), decodeFriend("alice", friend(SocialFields.SINCE to null)))
    }

    @Test
    fun `un ami mal forme est ignore`() {
        assertNull(decodeFriend("alice", null))
        assertNull(decodeFriend("", friend()))
        assertNull(decodeFriend("alice", friend(SocialFields.NAME to 12)))
        assertNull(decodeFriend("alice", friend(SocialFields.NAME to "Al")))
        assertNull(decodeFriend("alice", friend(SocialFields.NAME to "")))
        assertNull(decodeFriend("alice", friend(SocialFields.NAME to "A".repeat(21))))
        assertNull(decodeFriend("alice", friend(SocialFields.SINCE to "hier")))
    }

    @Test
    fun `le nom se compte en points de code`() {
        // 20 emojis = 40 caracteres UTF-16 mais 20 points de code : accepte ; 21 refuse
        assertEquals("😀".repeat(20), decodeFriend("alice", friend(SocialFields.NAME to "😀".repeat(20)))?.name)
        assertNull(decodeFriend("alice", friend(SocialFields.NAME to "😀".repeat(21))))
        assertNull(decodeFriend("alice", friend(SocialFields.NAME to "😀😀")))
    }

    // ---- demandes

    @Test
    fun `une demande valide est decodee`() {
        assertEquals(FriendRequest("alice", "bob", "Alice", false, 1_000L), decodeRequest("alice_bob", request()))
    }

    @Test
    fun `une demande refusee est marquee`() {
        assertEquals(true, decodeRequest("alice_bob", request(SocialFields.STATUS to "declined"))?.declined)
    }

    @Test
    fun `une demande mal formee est ignoree`() {
        assertNull(decodeRequest("alice_bob", null))
        assertNull(decodeRequest("alice_bob", request(SocialFields.FROM to "")))
        assertNull(decodeRequest("alice_bob", request(SocialFields.FROM to 3)))
        assertNull(decodeRequest("alice_bob", request(SocialFields.TO to null)))
        assertNull(decodeRequest("alice_alice", request(SocialFields.TO to "alice")))
        assertNull(decodeRequest("carol_bob", request()))
        assertNull(decodeRequest("alice_bob", request(SocialFields.FROM_NAME to "Al")))
        assertNull(decodeRequest("alice_bob", request(SocialFields.FROM_NAME to "N".repeat(21))))
        assertNull(decodeRequest("alice_bob", request(SocialFields.STATUS to "accepted")))
        assertNull(decodeRequest("alice_bob", request(SocialFields.STATUS to "withdrawn")))
        assertNull(decodeRequest("alice_bob", request(SocialFields.STATUS to true)))
        assertNull(decodeRequest("alice_bob", request(SocialFields.CREATED_AT to "hier")))
    }

    // ---- invitations

    @Test
    fun `une invitation valide est decodee`() {
        assertEquals(GameInvite("alice", "Alice", "ABC234", 1_000L), decodeInvite("alice_bob", invite()))
    }

    @Test
    fun `une invitation sans date serveur est decodee avec une date nulle`() {
        assertNull(decodeInvite("alice_bob", invite(SocialFields.CREATED_AT to null))?.createdAtMillis)
    }

    @Test
    fun `une invitation mal formee est ignoree`() {
        assertNull(decodeInvite("alice_bob", null))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.CODE to "abc234")))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.CODE to "ABC23")))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.CODE to "ABC230")))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.CODE to 123456)))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.FROM to "")))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.FROM_NAME to "")))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.FROM_NAME to listOf("Alice"))))
        assertNull(decodeInvite("zoe_bob", invite()))
        assertNull(decodeInvite("alice_bob", invite(SocialFields.CREATED_AT to 5)))
    }

    // ---- codes

    @Test
    fun `le proprietaire d'un code ami est lu`() {
        assertEquals("alice", decodeCodeOwner(mapOf(SocialFields.UID to "alice")))
        assertNull(decodeCodeOwner(mapOf(SocialFields.UID to "")))
        assertNull(decodeCodeOwner(mapOf(SocialFields.UID to 4)))
        assertNull(decodeCodeOwner(null))
    }

    @Test
    fun `mon code ami doit avoir le bon format`() {
        assertEquals("ABCD2345", decodeMyCode(mapOf(SocialFields.CODE to "ABCD2345")))
        assertNull(decodeMyCode(mapOf(SocialFields.CODE to "ABCD234")))
        assertNull(decodeMyCode(mapOf(SocialFields.CODE to "abcd2345")))
        assertNull(decodeMyCode(mapOf(SocialFields.CODE to "ABCD2341")))
        assertNull(decodeMyCode(mapOf(SocialFields.CODE to 12345678)))
        assertNull(decodeMyCode(null))
    }
    // ---- présence et bilan

    @Test
    fun `la presence est la date du dernier signal`() {
        assertEquals(5_000L, decodePresence(mapOf(SocialFields.AT to Timestamp(Date(5_000L)))))
        assertNull(decodePresence(mapOf(SocialFields.AT to "hier")))
        assertNull(decodePresence(null))
    }

    @Test
    fun `un bilan lit ses trois compteurs`() {
        val doc = mapOf<String, Any?>(SocialFields.WINS to 3L, SocialFields.LOSSES to 1L, SocialFields.DRAWS to 0L)
        assertEquals(DuelRecord(wins = 3, losses = 1), decodeDuel(doc))
    }

    @Test
    fun `un bilan illisible est ignore`() {
        val ok = mapOf<String, Any?>(SocialFields.WINS to 3L, SocialFields.LOSSES to 1L, SocialFields.DRAWS to 0L)
        assertNull(decodeDuel(ok - SocialFields.DRAWS))
        assertNull(decodeDuel(ok + (SocialFields.WINS to -1L)))
        assertNull(decodeDuel(ok + (SocialFields.WINS to DuelRecord.MAX_COUNT + 1L)))
        assertNull(decodeDuel(ok + (SocialFields.LOSSES to "beaucoup")))
        assertNull(decodeDuel(null))
    }
}
