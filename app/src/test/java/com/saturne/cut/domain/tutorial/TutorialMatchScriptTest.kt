package com.saturne.cut.domain.tutorial

import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.AbilityTriggered
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.tutorial.TutorialMatch as M
import com.saturne.cut.ui.screens.battle.BattleTestViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

/**
 * La partie scriptée du tutoriel, jouée hors écran avec la graine figée : le joueur suit le script, l'IA gloutonne joue
 * comme dans l'écran (mêmes graines que `BattleTestViewModel`). CineClap/02-regles/regles-combat.md sections 4 à 7.
 */
class TutorialMatchScriptTest {
    private val run = ScriptedRun.play(M.TUTORIAL_SEED)

    private fun film(id: Int) = M.playerDeck.cards[id] as FilmDef
    private fun person(id: Int) = M.playerDeck.cards[id] as PersonDef

    @Test fun chaqueCarteDuScript_estEnMain_leJourDeSaPose() {
        assertNull("carte absente au jour ${run.ai.missing}", run.ai.missing)
        assertEquals(M.config.turns, run.ai.views.size)
        for (view in run.ai.views) {
            val hand = view.hand.map { it.instanceId }
            for (p in M.placements[view.turn - 1]) assertTrue("jour ${view.turn} : ${p.instanceId} absente de $hand", p.instanceId in hand)
        }
    }

    @Test fun leJoueurGagne() {
        assertTrue("issue : ${run.final.outcome}", run.won)
    }

    @Test fun lesSallesSontCellesImposees_sansSalleExclue() {
        assertEquals(M.config.forcedRooms, run.final.rooms.map { it.effect })
        val excluded = setOf(
            RoomEffect.RUSHES, RoomEffect.TRAVELING_CINEMA, RoomEffect.PIRACY, RoomEffect.REBOOT, RoomEffect.VIDEO_STORE,
        )
        assertTrue(run.final.rooms.none { it.effect in excluded })
        // Choisis ton histoire (Bandersnatch) demande un choix que le tutoriel ne sait pas guider
        val decks = M.playerDeck.cards + M.opponentDeck.cards
        assertTrue(decks.none { (it as? FilmDef)?.ability == MythicAbility.CHOISIS_TON_HISTOIRE })
    }

    @Test fun laMythiqueEstRevelee_auJour2_etDonneSaRecette() {
        val sink = ListSink()
        ScriptedRun.play(M.TUTORIAL_SEED, sink)
        val triggered = sink.events.filterIsInstance<AbilityTriggered>().single { it.side == Side.A }
        assertEquals(AbilityTriggered(Side.A, M.LUMIERE, M.ROOM_BIG_SCREEN, MythicAbility.RECETTE_DU_JOUR), triggered)
        assertEquals(CardRarity.MYTHIC, film(M.LUMIERE).rarity)
        // 3 énergie au jour 3, plus les 4 de la Recette du jour
        assertEquals(7, run.ai.views[2].energy)
    }

    /** La scène 12 montre le flop qui garde son siège sur Lumière, tombée au combat du jour 3 dans le Grand Écran. */
    @Test fun lumiereTombeAuJour3_etGardeSonSiege() {
        val seat = run.ai.views[3].rooms[M.ROOM_BIG_SCREEN].mine.single { it.card.instanceId == M.LUMIERE }
        assertTrue(seat.flopped)
        assertTrue(run.ai.views[2].rooms[M.ROOM_BIG_SCREEN].mine.none { it.flopped })
    }

    @Test fun lesSagasSActivent_BatmanEnSalle1_IndependenceDayEnRetrospective() {
        val imax = run.ai.views[3].rooms[M.ROOM_IMAX].mine
        val batman = imax.indexOfFirst { it.card.instanceId == M.BATMAN_ROBIN }
        assertTrue(AuraCalculator.sagaPartners(imax, batman, film(M.BATMAN_ROBIN), M.config.sagaValues.maxPartners) >= 1)
        val retro = run.final.rooms[M.ROOM_RETROSPECTIVE].seatsA
        val id = retro.indexOfFirst { it.card.instanceId == M.INDEPENDENCE_DAY }
        assertTrue(AuraCalculator.sagaPartners(retro, id, film(M.INDEPENDENCE_DAY), M.config.sagaValues.maxPartners) >= 1)
        assertEquals(RoomEffect.RETROSPECTIVE, run.final.rooms[M.ROOM_RETROSPECTIVE].effect)
    }

    @Test fun lesLiensDeCastingSontReels_etActifsDansLeurSalle() {
        val links = mapOf(
            M.SCHUMACHER to listOf(M.BATMAN_ROBIN, M.BATMAN_FOREVER),
            M.CLOONEY to listOf(M.BATMAN_ROBIN),
            M.EMMERICH to listOf(M.INDEPENDENCE_DAY, M.INDEPENDENCE_DAY_RESURGENCE),
        )
        for ((personId, films) in links) {
            val room = run.final.rooms.single { r -> r.seatsA.any { it.card.instanceId == personId } }
            for (filmId in films) {
                assertTrue(film(filmId).id in person(personId).castingLinks)
                val seat = room.seatsA.single { it.card.instanceId == filmId }
                assertTrue("$filmId tombé", !seat.flopped)
                assertEquals(2, AuraCalculator.multiplier(person(personId), film(filmId), RoomEffect.NEUTRAL, 3, M.config))
            }
        }
    }

    @Test fun lesDecksOntDouzeCartes_etLesBonnesSagas() {
        assertEquals(12, M.playerDeck.cards.size)
        assertEquals(12, M.opponentDeck.cards.size)
        assertEquals(film(M.BATMAN_ROBIN).sagaId, film(M.BATMAN_FOREVER).sagaId)
        assertEquals(film(M.INDEPENDENCE_DAY).sagaId, film(M.INDEPENDENCE_DAY_RESURGENCE).sagaId)
    }

    /**
     * L'écran rejoue la même partie : `BattleTestViewModel(config, decks)` puis `onNewGame(graine)` donne la même main et
     * le même adversaire que [ScriptedRun]. La suite de la partie passe par une coroutine sur le thread principal, absente
     * des tests JVM : l'égalité du reste repose sur les mêmes graines (moteur = graine, IA = graine * 31 + 2) et la même IA.
     */
    @Test fun laMainDOuvertureDeLEcran_egaleCelleDuMoteur() {
        val vm = BattleTestViewModel(M.config, listOf(M.playerDeck, M.opponentDeck))
        vm.onNewGame(M.TUTORIAL_SEED)
        vm.onTurnAnnounced()
        val ui = vm.uiState.value
        assertEquals(M.TUTORIAL_SEED, ui.seed)
        assertEquals(M.opponentDeck.id, ui.opponentDeckId)
        assertEquals(run.ai.views[0].hand.map { it.instanceId.toString() }.sorted(), ui.hand.map { it.id }.sorted())
        assertEquals(1, ui.turn)
    }

    /** Recherche de graine : à relancer (sans @Ignore) après tout changement de deck, de salle ou de plan. */
    @Ignore("outil : recherche de la graine du tutoriel")
    @Test fun searchSeed() {
        val found = (1L..SEARCH_LIMIT).asSequence()
            .filter(ScriptedRun::handsFit)
            .map { it to ScriptedRun.play(it) }
            .filter { (_, r) -> r.isGood() }
            .take(SEARCH_RESULTS)
            .map { it.first }
            .toList()
        println("graines : $found")
        assertTrue(found.isNotEmpty())
    }

    private companion object {
        const val SEARCH_LIMIT = 2_000_000L
        const val SEARCH_RESULTS = 10
    }
}
