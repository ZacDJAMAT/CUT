package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.model.TurnStarted
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnPresenter
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner
import com.saturne.cut.ui.screens.battle.sequence.PreparedTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Logique pure du ViewModel (sans coroutines : la résolution asynchrone annulable n'est pas couverte ici). */
class BattleViewModelTest {
    private val config = RealBattleConfig.WITH_ROOMS

    /** Passe l'annonce du tour, puis les salles qui agissent à l'ouverture : la main redevient jouable. */
    private fun BattleViewModel.announce() {
        onTurnAnnounced()
        while (uiState.value.combat?.roomEffect == true) onCombatAdvance()
        // Rushes : le choix bloque la pose tant qu'il n'est pas fait
        uiState.value.rushes.firstOrNull()?.let { onChooseRushes(it.id) }
    }

    private fun BattleViewModel.affordable() = uiState.value.hand.first { it.cost <= uiState.value.energyLeft }

    @Test
    fun creation_ouvreLeTour1_avecDesDecksReels_unePartieUnique() {
        val ui = BattleViewModel(decks = RealDecks.all).uiState.value
        assertEquals(1, ui.turn)
        assertEquals(3, ui.rooms.size)
        assertTrue(ui.hand.isNotEmpty())
        assertEquals(RealDecks.all.first().name, ui.playerName)
        assertEquals(RealDecks.all.map { it.name }, ui.decks.map { it.name })
        assertTrue(ui.hand.all { it.title.isNotBlank() && !it.title.startsWith("Carte") })
    }

    /** Le sélecteur de deck montre pour chaque deck sa description, ses totaux et ses 12 cartes. */
    @Test
    fun lesDecksProposesDecriventLeurStyleEtLeursDouzeCartes() {
        val ui = BattleViewModel(decks = RealDecks.all).uiState.value
        assertEquals(5, ui.decks.size)
        for (deck in ui.decks) {
            assertTrue(deck.name, deck.description.isNotBlank())
            assertTrue(deck.name, deck.summary.startsWith("Films : "))
            assertEquals(deck.name, 12, deck.cards.size)
        }
    }

    /** L'IA ne joue jamais le deck du joueur, quel que soit le deck choisi, et elle les tire tous les autres au hasard. */
    @Test
    fun l_adversaireEstUnDeckAuHasardJamaisCeluiDuJoueur() {
        val vm = BattleViewModel(decks = RealDecks.all)
        val all = RealDecks.all.map { it.id }
        for (player in all) {
            vm.onSelectPlayerDeck(player)
            assertEquals(player, vm.uiState.value.playerDeckId)
            assertTrue(vm.uiState.value.opponentDeckId != player)
            val seen = HashSet<String>()
            repeat(200) { game ->
                vm.onNewGame(game + 1L)
                val s = vm.uiState.value
                assertEquals(player, s.playerDeckId)
                assertTrue("adversaire = deck du joueur ($player)", s.opponentDeckId != player)
                seen += s.opponentDeckId
            }
            assertEquals("l'IA doit tirer les 4 autres decks", (all - player).toSet(), seen)
        }
    }

    @Test
    fun imposerLeMemeDeckALIaEstRefuse() {
        val vm = BattleViewModel()
        val player = vm.uiState.value.playerDeckId
        val opponent = vm.uiState.value.opponentDeckId
        vm.onSelectOpponentDeck(player)
        assertEquals(opponent, vm.uiState.value.opponentDeckId)
    }

    @Test
    fun journalDuTour1_montreLesNomsReels_pasCarte12() {
        val vm = BattleViewModel()
        vm.onNewGame(5)
        val log = vm.uiState.value.log
        val handTitles = vm.uiState.value.hand.map { it.title }
        assertTrue(log.toString(), log.none { it.contains("Carte ") || it.contains("une carte") })
        assertTrue(log.toString(), handTitles.all { t -> log.any { it.contains(t) } })
    }

    @Test
    fun poseSansSelection_neFaitRienEtNAfficheAucunMessage() {
        val vm = BattleViewModel()
        vm.onPlaceInRoom(0)
        assertNull(vm.uiState.value.errorText)
        assertEquals(0, vm.uiState.value.pendingCount)
    }

    @Test
    fun selectionPuisPose_creeUnePoseEnAttenteEtAnnulerLaRetire() {
        val vm = BattleViewModel()
        vm.onNewGame(7)
        vm.announce()
        val card = vm.affordable()
        vm.onSelectCard(card.id)
        assertEquals(card.title, vm.uiState.value.selectedTitle)
        assertTrue(vm.uiState.value.instruction.contains(card.title))
        vm.onPlaceInRoom(1)
        assertEquals(1, vm.uiState.value.pendingCount)
        assertTrue(vm.uiState.value.rooms[1].mySlots.filterNotNull().any { it.id == card.id })
        assertNull(vm.uiState.value.selectedCardId)
        assertEquals("Glissez une carte sur une salle", vm.uiState.value.instruction)
        vm.onUndo()
        assertEquals(0, vm.uiState.value.pendingCount)
    }

    @Test
    fun glisserDeposer_poseDirectement_etCanPlaceRefuseLEnergieInsuffisante() {
        val vm = BattleViewModel()
        vm.onNewGame(7)
        vm.announce()
        val ui = vm.uiState.value
        val cheap = vm.affordable()
        assertTrue(vm.canPlace(cheap.id, 0))
        vm.onDropCard(cheap.id, 0)
        assertEquals(1, vm.uiState.value.pendingCount)
        // L'énergie du tour 1 (1) est épuisée : toute autre carte est refusée, et le dépôt refusé ne change rien (ni pose, ni message)
        val other = vm.uiState.value.hand.first()
        assertFalse(vm.canPlace(other.id, 2))
        vm.onDropCard(other.id, 2)
        assertEquals(1, vm.uiState.value.pendingCount)
        assertNull(vm.uiState.value.errorText)
        assertEquals(ui.energyTotal - cheap.cost, vm.uiState.value.energyLeft)
    }

    @Test
    fun nouvellePartie_memeGraine_memeMainEtEffaceLesPoses() {
        val vm = BattleViewModel()
        vm.onNewGame(7)
        vm.announce()
        val first = vm.uiState.value.hand.map { it.title }
        vm.onDropCard(vm.affordable().id, 0)
        vm.onReplaySameSeed()
        vm.announce()
        assertEquals(first, vm.uiState.value.hand.map { it.title })
        assertEquals(0, vm.uiState.value.pendingCount)
        assertEquals(7L, vm.uiState.value.seed)
    }

    @Test
    fun choisirLeDeckDejaActif_neRelancePasLaPartie() {
        val vm = BattleViewModel()
        vm.onNewGame(11)
        vm.announce()
        vm.onDropCard(vm.affordable().id, 0)
        vm.onSelectPlayerDeck(RealDecks.all.first().id)
        assertEquals(1, vm.uiState.value.pendingCount)         // inchangé
        vm.onSelectPlayerDeck("blockbusters")
        assertEquals(0, vm.uiState.value.pendingCount)         // vraie relance
        assertEquals("Blockbusters", vm.uiState.value.playerName)
    }

    @Test
    fun detailDUneCarte_ouvreEtFerme() {
        val vm = BattleViewModel()
        val card = vm.uiState.value.hand.first()
        vm.onShowDetail(card.id)
        assertEquals(card.title, vm.uiState.value.detail?.face?.title)
        vm.onDismissDetail()
        assertNull(vm.uiState.value.detail)
    }

    /** Ce que fait onEndTurn, sans coroutine : joue des tours jusqu'au premier qui a un déroulé à montrer, puis l'applique. */
    private fun resolveOnce(vm: BattleViewModel, motion: Boolean): PreparedTurn {
        val ai = GreedyAi()
        val rnd = Random(1)
        var state = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, 3).state
        while (true) {
            val plan = ai.plan(PlayerView.of(state, Side.A, config), rnd)
            val done = BattleTurnRunner.resolve(state, plan, ai, rnd, config) as BattleTurnRunner.TurnOutcome.Done
            val prepared = BattleTurnPresenter.prepare(done, config, motion)
            if (!motion || prepared.frames.isNotEmpty() || done.state.phase != TurnPhase.PLANNING) return prepared.also { vm.applyPrepared(it) }
            state = done.state
        }
    }

    @Test
    fun avecAnimations_lesImagesDefilentUneParUne_puisLeTourSuivantEstJouable() {
        val vm = BattleViewModel()
        val p = resolveOnce(vm, motion = true)
        assertTrue(p.frames.isNotEmpty())
        var ui = vm.uiState.value
        assertEquals(0, ui.combat!!.index)
        assertEquals(p.frames.size, ui.combat!!.count)
        assertTrue(ui.isResolving)
        // La main reste visible mais rien n'est jouable tant que les salles se battent
        assertTrue(ui.hand.isNotEmpty())
        assertFalse(vm.canPlace(ui.hand.first().id, 0))
        repeat(p.frames.size) {
            assertNotNull(vm.uiState.value.combat)
            vm.onCombatAdvance()
        }
        ui = vm.uiState.value
        assertNull(ui.combat)
        assertFalse(ui.isResolving)
        assertEquals(p.outcome.state.turn, ui.turn)
    }

    @Test
    fun avecAnimations_piocheEtEnergieNeSontDonneesQuApresLAnnonceDuTour() {
        val vm = BattleViewModel()
        val p = resolveOnce(vm, motion = true)
        val held = p.outcome.beforeTurnStart.playerA
        val next = p.outcome.state.playerA
        repeat(p.frames.size) { vm.onCombatAdvance() }
        // Le déroulé est fini mais l'annonce du tour n'est pas passée : main et énergie restent celles d'avant
        assertEquals(held.energy, vm.uiState.value.energyTotal)
        assertEquals(held.hand.size, vm.uiState.value.hand.size)
        vm.announce()
        assertEquals(next.energy, vm.uiState.value.energyTotal)
        assertEquals(next.hand.size, vm.uiState.value.hand.size)
    }

    @Test
    fun sansAnimations_pasDeDeroule_etLEtatFinalEstDirect() {
        val vm = BattleViewModel()
        val p = resolveOnce(vm, motion = false)
        assertTrue(p.frames.isEmpty())
        val ui = vm.uiState.value
        assertNull(ui.combat)
        assertFalse(ui.isResolving)
        assertEquals(p.outcome.state.turn, ui.turn)
    }

    @Test
    fun reglageAnimationsReduites_pendantLeDeroule_afficheLEtatFinalSansAttendre() {
        val vm = BattleViewModel()
        resolveOnce(vm, motion = true)
        vm.setMotionEnabled(false)
        assertNull(vm.uiState.value.combat)
        assertFalse(vm.uiState.value.isResolving)
    }

    @Test
    fun turnRunner_resoutUnTourEtOuvreLeSuivant() {
        val start = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, 3)
        val out = BattleTurnRunner.resolve(start.state, TurnPlan.EMPTY, GreedyAi(), Random(1), config)
        val done = out as BattleTurnRunner.TurnOutcome.Done
        assertEquals(2, done.state.turn)
        assertTrue(done.log.isNotEmpty())
        assertTrue(done.events.any { it is TurnStarted })
    }

    @Test
    fun turnRunner_planInvalideEstRefuseAvecUnMessage() {
        val start = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, 3)
        val out = BattleTurnRunner.resolve(start.state, TurnPlan(listOf(PlaceCard(999, 0))), GreedyAi(), Random(1), config)
        assertTrue(out is BattleTurnRunner.TurnOutcome.Failed)
    }

    @Test
    fun partieComplete_finitSurUnEcranDeFinCoherent() {
        val vm = BattleViewModel()
        vm.onNewGame(21)
        var state = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, 21).state
        val ai = GreedyAi()
        val rnd = Random(3)
        while (state.phase == TurnPhase.PLANNING) {
            val plan = ai.plan(com.saturne.cut.domain.battle.ai.PlayerView.of(state, Side.A, config), rnd)
            val done = BattleTurnRunner.resolve(state, plan, ai, rnd, config) as BattleTurnRunner.TurnOutcome.Done
            vm.applyPrepared(BattleTurnPresenter.prepare(done, config, motion = false))
            state = done.state
        }
        val ui = vm.uiState.value
        assertTrue(ui.isFinished)
        assertTrue(ui.endGameVisible)
        val end = ui.endGame!!
        assertEquals(3, end.rooms.size)
        assertEquals(end.roomsMine, end.rooms.count { it.result == RoomResult.MINE })
        vm.onDismissEndGame()
        assertFalse(vm.uiState.value.endGameVisible)
        assertTrue(vm.uiState.value.isFinished)
    }

    // P1 : le cache de légalité ne doit jamais servir une réponse périmée
    @Test
    fun canPlace_cacheInvalideApresUnePose() {
        val vm = BattleViewModel()
        vm.onNewGame(7)
        vm.announce()
        val cheap = vm.affordable()
        val other = vm.uiState.value.hand.first { it.id != cheap.id }
        assertTrue(vm.canPlace(cheap.id, 0))
        assertTrue(vm.canPlace(cheap.id, 0))
        vm.onDropCard(cheap.id, 0)
        // Énergie du tour 1 épuisée : la même question ne donne plus la même réponse pour une autre carte
        assertFalse(vm.canPlace(other.id, 1))
        assertFalse(vm.canPlace(other.id, 1))
        vm.onUndo()
        assertTrue(vm.canPlace(cheap.id, 0))
    }

    /** Le deck choisi par le joueur devient le deck joué ; l'IA garde un des decks d'équilibrage. */
    @Test
    fun leDeckChoisiDuJoueurEstJoue_contreUnDeckDeLIA() {
        val vm = BattleViewModel(decks = RealDecks.all)
        val mine = RealDecks.all[0].copy(id = "player-1", name = "Mon deck")
        val other = RealDecks.all[1].copy(id = "player-2", name = "Autre deck")
        vm.setPlayerDecks(listOf(mine, other), "player-2")
        assertEquals("player-2", vm.uiState.value.playerDeckId)
        assertEquals("Autre deck", vm.uiState.value.playerName)
        repeat(20) {
            vm.onNewGame()
            assertTrue(vm.uiState.value.opponentDeckId in RealDecks.all.map { it.id })
        }
    }

    /** Revenir au menu avec les mêmes decks ne relance pas la partie ; un deck supprimé est remplacé. */
    @Test
    fun memesDecks_memePartie_etDeckSupprimeRemplace() {
        val vm = BattleViewModel(decks = RealDecks.all)
        val mine = RealDecks.all[0].copy(id = "player-1", name = "Mon deck")
        vm.setPlayerDecks(listOf(mine), "player-1")
        val seed = vm.uiState.value.seed
        vm.setPlayerDecks(listOf(mine.copy()), "player-1")
        assertEquals(seed, vm.uiState.value.seed)
        vm.setPlayerDecks(emptyList(), null)
        assertEquals(RealDecks.all.first().id, vm.uiState.value.playerDeckId)
    }

    @Test
    fun affichesDesDeuxDecks_pourLePrechargement() {
        val vm = BattleViewModel()
        val paths = vm.uiState.value.posterPaths
        assertTrue(paths.isNotEmpty())
        assertEquals(paths.distinct(), paths)
        vm.onSelectPlayerDeck("blockbusters")
        val filmPoster = RealDecks.all.first { it.id == "blockbusters" }.cards.first { !it.kind.isPerson }.let { CardVisuals.of(it.id).imagePath }
        assertTrue(vm.uiState.value.posterPaths.any { it == filmPoster })
    }
}
