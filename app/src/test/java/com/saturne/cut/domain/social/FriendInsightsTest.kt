package com.saturne.cut.domain.social

import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.Seat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendInsightsTest {

    // ---- avatar

    @Test
    fun `la teinte d'un pseudo est stable et dans le cercle des couleurs`() {
        val hue = AvatarRules.hue("Margot")
        assertEquals(hue, AvatarRules.hue("Margot"))
        assertTrue(hue in 0..359)
    }

    @Test
    fun `la casse et les espaces autour ne changent pas la teinte`() {
        assertEquals(AvatarRules.hue("Margot"), AvatarRules.hue("  margot "))
    }

    @Test
    fun `des pseudos differents ont des teintes differentes`() {
        val hues = listOf("Margot", "Jean-Baptiste", "Lucie", "Théo", "Alex", "Sofia", "Nils").map(AvatarRules::hue).toSet()
        assertTrue("au moins 5 teintes sur 7 pseudos : $hues", hues.size >= 5)
    }

    @Test
    fun `l'initiale est la premiere lettre en majuscule`() {
        assertEquals("M", AvatarRules.initial("margot"))
        assertEquals("É", AvatarRules.initial("élodie"))
        assertEquals("J", AvatarRules.initial("  -Jean"))
        assertEquals("4", AvatarRules.initial("4ever"))
        assertEquals("?", AvatarRules.initial("  "))
    }

    // ---- présence

    private val second = 1_000L

    @Test
    fun `un signal de moins de 150 secondes est en ligne, pas une milliseconde de plus`() {
        val seen = 10_000L
        assertTrue(PresenceRules.isOnline(seen, seen + 150 * second))
        assertFalse(PresenceRules.isOnline(seen, seen + 150 * second + 1))
    }

    @Test
    fun `sans signal, hors ligne`() {
        assertFalse(PresenceRules.isOnline(null, 5_000))
    }

    @Test
    fun `les comptes en ligne sont ceux dont le signal est frais`() = runTest {
        val online = PresenceRules.onlineOnly(flowOf(mapOf("a" to 999_000L, "b" to 1_000L)), now = { 1_000_000L }).first()
        assertEquals(setOf("a"), online)
    }

    @Test
    fun `un ami passe hors ligne quand son signal vieillit, sans nouvel evenement`() = runTest {
        var now = 100_000L
        val seen = flowOf(mapOf("a" to 100_000L))
        val emitted = PresenceRules.onlineOnly(seen, now = { now }, refreshMs = 1).let { flow ->
            val results = mutableListOf<Set<String>>()
            flow.collect { online ->
                results += online
                if (online.isEmpty()) return@collect
                now += 200 * second
            }
            results
        }
        assertEquals(listOf(setOf("a")), emitted.take(1))
        assertEquals(emptySet<String>(), emitted.last())
    }

    // ---- duels

    @Test
    fun `une victoire, une defaite et une egalite aux points`() {
        assertEquals(DuelOutcome.WIN, duelOutcome(MatchEnd(EndReason.SCORE, Seat.HOST), Seat.HOST))
        assertEquals(DuelOutcome.LOSS, duelOutcome(MatchEnd(EndReason.SCORE, Seat.HOST), Seat.GUEST))
        assertEquals(DuelOutcome.DRAW, duelOutcome(MatchEnd(EndReason.SCORE, null), Seat.GUEST))
    }

    @Test
    fun `une reclamation ou un abandon en cours de partie comptent`() {
        assertEquals(DuelOutcome.WIN, duelOutcome(MatchEnd(EndReason.CLAIM, Seat.GUEST), Seat.GUEST))
        assertEquals(DuelOutcome.LOSS, duelOutcome(MatchEnd(EndReason.ABANDON, Seat.HOST), Seat.GUEST))
    }

    @Test
    fun `un match arrete sans vainqueur ne compte pas`() {
        assertNull(duelOutcome(MatchEnd(EndReason.ABANDON, null), Seat.HOST))
        assertNull(duelOutcome(MatchEnd(EndReason.INVALID_MOVE, null), Seat.HOST))
    }

    @Test
    fun `le bilan ajoute l'issue au bon compteur`() {
        val record = DuelRecord() + DuelOutcome.WIN + DuelOutcome.WIN + DuelOutcome.LOSS + DuelOutcome.DRAW
        assertEquals(DuelRecord(wins = 2, losses = 1, draws = 1), record)
        assertEquals(4, record.total)
    }

    // ---- statut des amis

    @Test
    fun `le statut joint presence et bilan a chaque ami`() = runTest {
        val store = FakeFriendsStore()
        store.friends.value = listOf(Friend("a", "Alice"), Friend("b", "Bob"))
        store.presence.value = mapOf("a" to 999_000L, "b" to 1_000L)
        store.duels.value = mapOf("b" to DuelRecord(wins = 3))
        val status = store.observeFriendStatus(now = { 1_000_000L }).first()
        assertEquals(FriendStatus(online = true), status["a"])
        assertEquals(FriendStatus(online = false, record = DuelRecord(wins = 3)), status["b"])
    }

    @Test
    fun `sans ami, aucun statut`() = runTest {
        assertEquals(emptyMap<String, FriendStatus>(), FakeFriendsStore().observeFriendStatus().first())
    }
}
