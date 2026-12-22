package com.saturne.cut.data.remote.firebase

import com.google.firebase.Timestamp
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchStake
import com.saturne.cut.domain.battle.online.StakeReceipt
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

/** Le coup adverse et le match viennent d'un autre appareil : décodage strict, tout écart rend le document illisible. */
class OnlineMatchCodecTest {
    private val rooms = 3

    private val turn = OnlineTurn(
        plan = TurnPlan(
            placements = listOf(PlaceCard(4, 0), PlaceCard(7, 2, replaces = 105)),
            choices = mapOf(7 to StatChoice.ATK, 4 to StatChoice.PV),
            moves = listOf(MoveCard(2, 1)),
        ),
        rushesPick = 9,
        digest = "00ab34cd56ef7890",
    )

    /** Ce que Firestore rend d'un coup écrit : les entiers reviennent en Long, plus les horodatages du serveur. */
    private fun stored(fields: Map<String, Any?>): Map<String, Any?> = longs(fields) as Map<String, Any?> + mapOf(
        MoveFields.CREATED_AT to Timestamp(Date(1_000L)), MoveFields.EXPIRES_AT to Timestamp(Date(2_000L)),
    )

    private fun longs(value: Any?): Any? = when (value) {
        is Int -> value.toLong()
        is Map<*, *> -> value.mapValues { longs(it.value) }
        is List<*> -> value.map(::longs)
        else -> value
    }

    private fun decoded(change: (MutableMap<String, Any?>) -> Unit): IncomingTurn =
        decodeTurn(stored(turn.toFields("uid-1")).toMutableMap().also(change), rooms)

    @Test fun turn_roundTrips() {
        // L'horodatage du serveur est conservé : il recale le chrono d'un tour repris
        assertEquals(IncomingTurn.Valid(turn, createdAtMillis = 1_000L), decodeTurn(stored(turn.toFields("uid-1")), rooms))
        val bare = OnlineTurn(TurnPlan.EMPTY, rushesPick = null, digest = "0000000000000000")
        assertEquals(IncomingTurn.Valid(bare, createdAtMillis = 1_000L), decodeTurn(stored(bare.toFields("uid-1")), rooms))
    }

    @Test fun defaultTurn_isWrittenEmptyAndMarked_andReadAsValid() {
        val empty = OnlineTurn(TurnPlan.EMPTY, rushesPick = null, digest = "00ab34cd56ef7890")
        val fields = empty.toDefaultFields("uid-absent")
        assertEquals(true, fields[MoveFields.FORFEIT])
        assertEquals("uid-absent", fields[MoveFields.UID])
        // Le marqueur est exposé : il sert à compter les tours par défaut consécutifs d'un adversaire absent
        assertEquals(IncomingTurn.Valid(empty, createdAtMillis = 1_000L, forfeit = true), decodeTurn(stored(fields), rooms))
        // Un coup normal ne porte pas le marqueur ; un marqueur autre que vrai est illisible
        assertEquals(false, MoveFields.FORFEIT in empty.toFields("uid-1"))
        assertEquals(IncomingTurn.Malformed, decoded { it[MoveFields.FORFEIT] = false })
        assertEquals(IncomingTurn.Malformed, decoded { it[MoveFields.FORFEIT] = "oui" })
    }

    @Test fun turn_outOfBoundsValues_areMalformed() {
        val malformed = listOf<(MutableMap<String, Any?>) -> Unit>(
            { it[MoveFields.PLACEMENTS] = listOf(mapOf(MoveFields.CARD to 1000L, MoveFields.ROOM to 0L)) },
            { it[MoveFields.PLACEMENTS] = listOf(mapOf(MoveFields.CARD to -1L, MoveFields.ROOM to 0L)) },
            { it[MoveFields.PLACEMENTS] = listOf(mapOf(MoveFields.CARD to 1L, MoveFields.ROOM to 3L)) },
            { it[MoveFields.PLACEMENTS] = listOf(mapOf(MoveFields.CARD to 1L, MoveFields.ROOM to 0L, MoveFields.REPLACES to 5000L)) },
            { it[MoveFields.PLACEMENTS] = List(13) { i -> mapOf(MoveFields.CARD to i.toLong(), MoveFields.ROOM to 0L) } },
            { it[MoveFields.MOVES] = listOf(mapOf(MoveFields.CARD to 2L, MoveFields.ROOM to -1L)) },
            { it[MoveFields.MOVES] = List(13) { i -> mapOf(MoveFields.CARD to i.toLong(), MoveFields.ROOM to 1L) } },
            { it[MoveFields.CHOICES] = mapOf("7" to "MAX") },
            { it[MoveFields.CHOICES] = mapOf("1000" to "ATK") },
            { it[MoveFields.CHOICES] = mapOf("07" to "ATK") },
            { it[MoveFields.CHOICES] = (0 until 13).associate { i -> i.toString() to "PV" } },
            { it[MoveFields.RUSHES_PICK] = 1000L },
            { it[MoveFields.DIGEST] = "00AB34CD56EF7890" },
            { it[MoveFields.DIGEST] = "abc" },
        )
        for ((i, change) in malformed.withIndex()) assertEquals("cas $i", IncomingTurn.Malformed, decoded(change))
    }

    @Test fun turn_missingWrongTypedOrExtraFields_areMalformed() {
        val malformed = listOf<(MutableMap<String, Any?>) -> Unit>(
            { it.remove(MoveFields.PLACEMENTS) },
            { it.remove(MoveFields.MOVES) },
            { it.remove(MoveFields.CHOICES) },
            { it.remove(MoveFields.DIGEST) },
            { it[MoveFields.PLACEMENTS] = "4@0" },
            { it[MoveFields.PLACEMENTS] = listOf("4") },
            { it[MoveFields.PLACEMENTS] = listOf(mapOf(MoveFields.CARD to 1.5, MoveFields.ROOM to 0L)) },
            { it[MoveFields.PLACEMENTS] = listOf(mapOf(MoveFields.CARD to 1L)) },
            { it[MoveFields.PLACEMENTS] = listOf(mapOf(MoveFields.CARD to 1L, MoveFields.ROOM to 0L, "seat" to 2L)) },
            { it[MoveFields.MOVES] = listOf(mapOf(MoveFields.CARD to 1L, MoveFields.ROOM to 0L, MoveFields.REPLACES to 2L)) },
            { it[MoveFields.CHOICES] = listOf("ATK") },
            { it[MoveFields.RUSHES_PICK] = "9" },
            { it["bonus"] = 1L },
        )
        for ((i, change) in malformed.withIndex()) assertEquals("cas $i", IncomingTurn.Malformed, decoded(change))
    }

    private fun match(vararg changes: Pair<String, Any?>): Map<String, Any?> = mapOf(
        MatchFields.SEAT_A to "uid-host",
        MatchFields.NAME_A to "Hôte",
        MatchFields.DECK_A to List(12) { (it + 1).toString() },
        MatchFields.RULES_VERSION to 1L,
        MatchFields.CATALOG_VERSION to 5L,
        MatchFields.SEED_HASH to "f".repeat(64),
        MatchFields.STATUS to "waiting",
        MatchFields.CREATED_AT to Timestamp(Date(10_000L)),
        MatchFields.EXPIRES_AT to Timestamp(Date(20_000L)),
    ) + changes

    @Test fun match_waiting_decodes_withServerTimestampsPending() {
        val info = requireNotNull(decodeMatch("ABC234", match(MatchFields.CREATED_AT to null)))
        assertEquals(MatchStatus.WAITING, info.status)
        assertEquals("uid-host", info.uidOf(Seat.HOST))
        assertNull(info.uidOf(Seat.GUEST))
        assertNull(info.createdAtMillis)
        assertEquals(20_000L, info.expiresAtMillis)
        assertEquals(5, info.catalogVersion)
    }

    @Test fun match_finished_decodesItsEnd() {
        val finished = mapOf(
            MatchFields.SEAT_B to "uid-guest", MatchFields.NAME_B to "Invité", MatchFields.DECK_B to List(12) { "9$it" },
            MatchFields.GUEST_SECRET to "a".repeat(32), MatchFields.HOST_SECRET to "b".repeat(32), MatchFields.STATUS to "finished",
            MatchFields.END_TURN to 6L,
        )
        fun end(endedBy: String, result: String) =
            decodeMatch("ABC234", match(*finished.toList().toTypedArray(), MatchFields.ENDED_BY to endedBy, MatchFields.RESULT to result))?.end
        assertEquals(MatchEnd(EndReason.SCORE, Seat.GUEST), end("score", "B"))
        assertEquals(MatchEnd(EndReason.SCORE, null), end("score", "draw"))
        assertEquals(MatchEnd(EndReason.CLAIM, Seat.HOST), end("claim", "A"))
        assertEquals(MatchEnd(EndReason.INVALID_MOVE, null), end("invalid", "none"))
        assertEquals(MatchEnd(EndReason.DESYNC, null), end("desync", "none"))
        assertNull(end("forfait", "A"))
        assertNull(end("score", "C"))
        assertEquals(6, decodeMatch("ABC234", match(*finished.toList().toTypedArray(), MatchFields.ENDED_BY to "score", MatchFields.RESULT to "A"))?.endTurn)
    }

    @Test fun match_malformed_isNull() {
        assertNull(decodeMatch("ABC234", null))
        assertNull(decodeMatch("ABC234", match(MatchFields.STATUS to "paused")))
        assertNull(decodeMatch("ABC234", match(MatchFields.SEAT_A to "")))
        assertNull(decodeMatch("ABC234", match(MatchFields.RULES_VERSION to "1")))
        assertNull(decodeMatch("ABC234", match(MatchFields.DECK_A to listOf(1L, 2L))))
        assertNull(decodeMatch("ABC234", match(MatchFields.SEAT_B to 42L)))
        assertNull(decodeMatch("ABC234", match(MatchFields.END_TURN to "6")))
        // Fini sans dire comment : illisible
        assertNull(decodeMatch("ABC234", match(MatchFields.STATUS to "finished")))
    }

    @Test fun ends_areWrittenAsTheRulesExpect() {
        assertEquals("B", MatchEnd(EndReason.ABANDON, Seat.GUEST).resultKey())
        assertEquals("draw", MatchEnd(EndReason.SCORE, null).resultKey())
        assertEquals("none", MatchEnd(EndReason.DESYNC, null).resultKey())
        assertEquals("none", MatchEnd(EndReason.ABANDON, null).resultKey())
        assertEquals(listOf("waiting", "joined", "playing", "finished"), MatchStatus.entries.map { it.storageKey() })
        assertEquals("A", Seat.HOST.moveDocId())
        assertEquals("B", Seat.GUEST.moveDocId())
    }

    @Test fun match_stake_decodesOptionalFields() {
        // Match privé ou d'une ancienne version : aucun champ de mise, pas de mise
        assertNull(decodeMatch("ABC234", match())?.stake)
        val staked = decodeMatch(
            "ABC234",
            match(
                MatchFields.PUBLIC to true, MatchFields.CAP_A to 200L, MatchFields.CAP_B to 100L,
                MatchFields.CLAP_A to 2L,
            ),
        )
        assertEquals(MatchStake(capA = 200, capB = 100, clapA = 2), staked?.stake)
        // Salon public pas encore rejoint : plafond de l'hôte seul, pas encore de mise
        assertNull(decodeMatch("ABC234", match(MatchFields.PUBLIC to true, MatchFields.CAP_A to 200L))?.stake)
        assertNull(decodeMatch("ABC234", match(MatchFields.CAP_A to "200")))
        assertNull(decodeMatch("ABC234", match(MatchFields.CLAP_B to "3")))
        // Un ancien match d'abandon ou de réclamation porte son tour de fin
        assertEquals(6, decodeMatch("ABC234", match(MatchFields.END_TURN to 6L))?.endTurn)
        assertNull(decodeMatch("ABC234", match(MatchFields.PUBLIC to 1L)))
    }

    @Test fun receipt_decodes_andAnUnreadableOneCountsAsSettled() {
        assertNull(decodeReceipt(null))
        assertEquals(StakeReceipt(100, settled = false), decodeReceipt(mapOf(StakeFields.PAID to 100L, StakeFields.SETTLED to false)))
        assertEquals(StakeReceipt(0, settled = true), decodeReceipt(mapOf(StakeFields.PAID to "100", StakeFields.SETTLED to false)))
    }
}
