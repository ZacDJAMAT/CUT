package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.RoomCaptures
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Empreinte de désynchronisation : stable pour un même état, différente dès qu'un champ de la partie change. */
class StateDigestTest {
    private val config = RealBattleConfig.WITH_ROOMS

    private fun opened(seed: Long = 5): BattleState {
        val (a, b) = OnlineKit.deckPair(seed)
        return LockstepResolver.start(a.cards, b.cards, config, seed).state
    }

    /** Un état avec une carte en salle, pour pouvoir toucher aux sièges. */
    private fun withSeat(): BattleState {
        val s = opened()
        val card = s.playerA.hand.first()
        val room = s.rooms[0].copy(seatsA = listOf(SeatedCard(card, placedTurn = 1)))
        return s.copy(rooms = listOf(room) + s.rooms.drop(1), playerA = s.playerA.copy(hand = s.playerA.hand.drop(1)))
    }

    @Test fun sameState_sameDigest_evenRebuiltIndependently() {
        val digest = StateDigest.of(opened())
        assertEquals(digest, StateDigest.of(opened()))
        assertEquals(16, digest.length)
        assertTrue(digest.all { it in "0123456789abcdef" })
    }

    @Test fun everyFieldOfTheGame_changesTheDigest() {
        val base = withSeat()
        val seat = base.rooms[0].seatsA.single()
        fun seated(change: (SeatedCard) -> SeatedCard) = base.copy(rooms = listOf(base.rooms[0].copy(seatsA = listOf(change(seat)))) + base.rooms.drop(1))
        val film = base.playerA.hand.first { it.def is FilmDef }
        val stronger = film.copy(def = (film.def as FilmDef).copy(atk = (film.def as FilmDef).atk + 1))
        val captures = RoomCaptures(listOf(Side.A, null, Side.B), 10, 9)
        val variants = mapOf(
            "tour" to base.copy(turn = base.turn + 1),
            "phase" to base.copy(phase = TurnPhase.IDLE),
            "énergie" to base.copy(playerA = base.playerA.copy(energy = base.playerA.energy + 1)),
            "bonus d'énergie" to base.copy(playerB = base.playerB.copy(bonusEnergy = 1)),
            "ATK globale" to base.copy(playerB = base.playerB.copy(globalAtkBonus = 1)),
            "PV globaux" to base.copy(playerB = base.playerB.copy(globalPvBonus = 1)),
            "carte vue" to base.copy(playerA = base.playerA.copy(seenOpponentCard = base.playerB.hand.first().instanceId)),
            "ordre de la pioche" to base.copy(playerA = base.playerA.copy(deck = base.playerA.deck.reversed())),
            "main vers Rushes" to base.copy(playerA = base.playerA.copy(hand = base.playerA.hand.drop(1), rushes = base.playerA.hand.take(1))),
            "stats d'une carte" to base.copy(playerA = base.playerA.copy(hand = base.playerA.hand.map { if (it == film) stronger else it })),
            "salle révélée" to base.copy(rooms = base.rooms.map { it.copy(revealed = !it.revealed) }),
            "camp d'un siège" to base.copy(rooms = listOf(base.rooms[0].copy(seatsA = emptyList(), seatsB = listOf(seat))) + base.rooms.drop(1)),
            "dégâts" to seated { it.copy(damage = 1) },
            "flop" to seated { it.copy(flopped = true) },
            "tour de pose" to seated { it.copy(placedTurn = 2) },
            "ATK posée" to seated { it.copy(atkMod = 1) },
            "PV posés" to seated { it.copy(pvMod = -1) },
            "déplacée" to seated { it.copy(moved = true) },
            "tour du flop" to seated { it.copy(floppedTurn = 3) },
            "victoire A" to base.copy(outcome = GameOutcome.Win(Side.A, captures)),
            "victoire B" to base.copy(outcome = GameOutcome.Win(Side.B, captures)),
            "égalité" to base.copy(outcome = GameOutcome.Draw(captures)),
            "jeton suivant" to base.copy(nextTokenId = base.nextTokenId + 1),
            "graine du Reboot" to base.copy(reshuffleSeed = base.reshuffleSeed + 1),
            "miroir" to base.mirrored(),
        )
        val digests = HashMap<String, String>()
        digests["base"] = StateDigest.of(base)
        for ((name, state) in variants) {
            assertNotEquals(name, base, state)
            digests[name] = StateDigest.of(state)
        }
        // Toutes différentes deux à deux : pas de collision entre les variantes
        assertEquals(digests.toString(), digests.size, digests.values.toSet().size)
    }
}
