package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.data.local.SavedOnlineMatch
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.LockstepResolver
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.BattleViewModel
import com.saturne.cut.ui.screens.battle.GameResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Combat en ligne de bout en bout dans le ViewModel : deux ViewModels (hôte et invité) reliés au même serveur en mémoire,
 * sur un seul répartiteur à temps virtuel (délais de réclamation et bornes réseau).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BattleViewModelOnlineTest {
    private val dispatcher = StandardTestDispatcher()

    /** Salles imposées qui exercent ce que le lockstep transporte : Rushes, déplacements, mains révélées. */
    private val config = RealBattleConfig.WITH_ROOMS.copy(
        forcedRooms = listOf(RoomEffect.RUSHES, RoomEffect.TRAVELING_CINEMA, RoomEffect.SCRIPT_LEAK),
    )

    private val picks = mutableMapOf(Seat.HOST to 0, Seat.GUEST to 0)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = BattleViewModel(
        config, RealDecks.all, drawContext = dispatcher, thinkContext = dispatcher, thinkingScale = 0.0, computeContext = dispatcher,
    ).apply { setMotionEnabled(false) }

    /** Un match entre deux appareils, lancé au tour 1. */
    private inner class Match(code: String = "ABC234", deckA: NamedDeck = RealDecks.all[0], deckB: NamedDeck = RealDecks.all[1]) {
        val server = FakeMatchServer(code, deckA, deckB)
        val closed = mutableMapOf(Seat.HOST to 0, Seat.GUEST to 0)
        var host = join(Seat.HOST)
        var guest = join(Seat.GUEST)

        fun session(seat: Seat) = OnlineBattleSession(server.view(seat)) { closed[seat] = closed.getValue(seat) + 1 }

        private fun join(seat: Seat) = viewModel().also { it.startOnline(server.setup(seat), session(seat)) }

        fun of(seat: Seat) = if (seat == Seat.HOST) host else guest
    }

    private val BattleViewModel.ui: BattleUiState get() = uiState.value

    /** Passe les présentations en cours (sans animation, il ne reste que les mythiques). */
    private fun BattleViewModel.settle() {
        while (ui.combat != null) onCombatAdvance()
    }

    /** Joue le tour affiché : premier Rushes proposé, une carte posée si possible, puis fin du tour. */
    private fun BattleViewModel.playTurn(seat: Seat) {
        settle()
        ui.rushes.firstOrNull()?.let {
            onChooseRushes(it.id)
            picks[seat] = picks.getValue(seat) + 1
        }
        val card = ui.hand.firstOrNull { c -> ui.rooms.indices.any { canPlace(c.id, it) } }
        card?.let { c -> onDropCard(c.id, ui.rooms.indices.first { canPlace(c.id, it) }) }
        onEndTurn()
        assertTrue("le tour doit partir", ui.isResolving)
    }

    private fun BattleViewModel.isOver() = ui.endGame != null || ui.online?.over == true

    /** Joue les deux camps jusqu'à la fin du match. */
    private fun TestScope.playToTheEnd(m: Match) {
        repeat(config.turns + 1) {
            if (m.host.isOver() && m.guest.isOver()) return
            m.host.playTurn(Seat.HOST)
            m.guest.playTurn(Seat.GUEST)
            advanceUntilIdle()
            m.host.settle()
            m.guest.settle()
        }
    }

    private fun TestScope.playTurns(m: Match, count: Int) = repeat(count) {
        m.host.playTurn(Seat.HOST)
        m.guest.playTurn(Seat.GUEST)
        advanceUntilIdle()
        m.host.settle()
        m.guest.settle()
    }

    private fun handIds(vm: BattleViewModel) = vm.ui.hand.map { it.id }.toSet()

    /** Plateau vu par un camp : mes cartes puis celles d'en face, salle par salle. */
    private fun board(vm: BattleViewModel) =
        vm.ui.rooms.map { room -> room.mySlots.map { it?.id } to room.theirSlots.map { it?.id } }

    @Test
    fun l_inviteSeVoitEnBas_avecSaMainEtLesPseudosDesDeuxCamps() = runTest(dispatcher) {
        val m = Match()
        val canonical = LockstepResolver.start(m.server.deckA.cards, m.server.deckB.cards, config, m.server.seed).state
        assertEquals(canonical.playerA.hand.map { it.instanceId.toString() }.toSet(), handIds(m.host))
        assertEquals(canonical.playerB.hand.map { it.instanceId.toString() }.toSet(), handIds(m.guest))
        assertEquals(FakeMatchServer.NAME_B, m.guest.ui.playerName)
        assertEquals(FakeMatchServer.NAME_A, m.guest.ui.opponentName)
        assertEquals(FakeMatchServer.NAME_A, m.host.ui.playerName)
        // Le plateau de l'un est celui de l'autre vu d'en face
        assertEquals(board(m.host).map { (mine, theirs) -> theirs to mine }, board(m.guest))
        assertEquals(m.host.ui.turn, m.guest.ui.turn)
        assertNotNull(m.guest.ui.online)
        assertFalse("la pastille du solo reste éteinte en ligne", m.guest.ui.opponentThinking)
    }

    @Test
    fun lesDeuxAppareilsFinissentAvecLaMemeIssue_RushesCompris() = runTest(dispatcher) {
        for ((i, code) in listOf("ABC234", "XYZ789", "KLM456", "PQR357").withIndex()) {
            val m = Match(code, RealDecks.all[i % RealDecks.all.size], RealDecks.all[(i + 2) % RealDecks.all.size])
            playToTheEnd(m)
            val host = m.host.ui.endGame
            val guest = m.guest.ui.endGame
            assertNotNull("partie $code : fin aux points chez l'hôte (${m.server.end})", host)
            assertNotNull("partie $code : fin aux points chez l'invité (${m.server.end})", guest)
            host!!
            guest!!
            assertEquals(EndReason.SCORE, m.server.end?.reason)
            val mirrored = when (host.result) {
                GameResult.VICTORY -> GameResult.DEFEAT
                GameResult.DEFEAT -> GameResult.VICTORY
                GameResult.DRAW -> GameResult.DRAW
            }
            assertEquals(mirrored, guest.result)
            assertEquals(host.roomsMine, guest.roomsTheirs)
            assertEquals(host.totalPvMine, guest.totalPvTheirs)
            assertEquals(board(m.host).map { (mine, theirs) -> theirs to mine }, board(m.guest))
            assertNull(m.host.ui.online?.ending)
            assertEquals(1, m.closed[Seat.HOST])
        }
        // Sans transport du choix des Rushes, la partie se désynchroniserait au tour suivant
        assertTrue("des Rushes choisis par l'hôte", picks.getValue(Seat.HOST) > 0)
        assertTrue("des Rushes choisis par l'invité", picks.getValue(Seat.GUEST) > 0)
    }

    @Test
    fun nouvellePartieRejouerEtChangementDeDeck_sontIgnoresEnLigne() = runTest(dispatcher) {
        val m = Match()
        playTurns(m, 1)
        val before = m.host.ui
        m.host.onNewGame()
        m.host.onReplaySameSeed()
        m.host.onSelectPlayerDeck(RealDecks.all[3].id)
        m.host.onSelectOpponentDeck(RealDecks.all[4].id)
        m.host.setPlayerDecks(listOf(RealDecks.all[4].copy(id = "player-1")), "player-1")
        assertEquals(before.gameId, m.host.ui.gameId)
        assertEquals(before.seed, m.host.ui.seed)
        assertEquals(2, m.host.ui.turn)
        assertEquals(handIds(m.host), before.hand.map { it.id }.toSet())
    }

    @Test
    fun repriseApresLaMortDuProcessus_rejoueLaPartieEtAttendLeCoupDejaEnvoye() = runTest(dispatcher) {
        val m = Match()
        playTurns(m, 2)
        // L'invité joue le tour 3, puis son processus meurt avant la réponse de l'hôte
        m.guest.playTurn(Seat.GUEST)
        advanceTimeBy(30_000) // avant la réclamation automatique
        runCurrent()
        assertTrue(m.server.hasMove(3, Seat.GUEST))
        val saved = SavedOnlineMatch(m.server.code, Seat.GUEST, hostSecret = null)
        val decks = listOf(m.server.deckA, m.server.deckB)
        val resume = prepareResume(m.server.view(Seat.GUEST), saved) { ids, id, name ->
            decks.first { d -> d.cards.map { it.id } == ids }.copy(id = id, name = name)
        }.getOrThrow()
        val revived = viewModel()
        revived.resumeOnline(resume, m.session(Seat.GUEST))
        advanceTimeBy(30_000) // avant la réclamation automatique
        runCurrent()
        assertEquals(3, revived.ui.turn)
        assertTrue("le coup déjà envoyé attend celui de l'hôte", revived.ui.online!!.waiting)
        m.host.playTurn(Seat.HOST)
        advanceUntilIdle()
        m.host.settle()
        m.guest.settle()
        revived.settle()
        // L'appareil repris voit exactement ce que voyait l'invité d'origine
        assertEquals(4, revived.ui.turn)
        assertEquals(handIds(m.guest), handIds(revived))
        assertEquals(board(m.guest), board(revived))
        m.guest = revived
        playToTheEnd(m)
        assertEquals(EndReason.SCORE, m.server.end?.reason)
        assertNotNull(revived.ui.endGame)
    }

    @Test
    fun desynchronisation_arreteLaPartieSansVainqueurDesDeuxCotes() = runTest(dispatcher) {
        val m = Match()
        m.server.tamper = { turn, seat, move ->
            IncomingTurn.Valid(if (turn == 2 && seat == Seat.GUEST) move.copy(digest = "0000000000000000") else move)
        }
        playTurns(m, 2)
        for (vm in listOf(m.host, m.guest)) {
            assertEquals(OnlineEnding(EndReason.DESYNC, OnlineResult.NO_WINNER), vm.ui.online?.ending)
            assertTrue(vm.ui.online!!.over)
        }
        assertEquals(EndReason.DESYNC, m.server.end?.reason)
        // Partie arrêtée : plus aucun tour ne se joue
        m.host.onEndTurn()
        assertFalse(m.host.ui.isResolving)
    }

    @Test
    fun coupAdverseIllisible_donneLaVictoireAuJoueurHonnete() = runTest(dispatcher) {
        val m = Match()
        m.server.tamper = { turn, seat, move -> if (turn == 2 && seat == Seat.GUEST) IncomingTurn.Malformed else IncomingTurn.Valid(move) }
        playTurns(m, 2)
        assertEquals(OnlineEnding(EndReason.INVALID_MOVE, OnlineResult.WON), m.host.ui.online?.ending)
        assertEquals(OnlineEnding(EndReason.INVALID_MOVE, OnlineResult.LOST), m.guest.ui.online?.ending)
    }

    @Test
    fun quitterLaPartie_abandonneEtDonneLaVictoireALAdversaire() = runTest(dispatcher) {
        val m = Match()
        playTurns(m, 1)
        m.guest.onLeaveBattle()
        advanceUntilIdle()
        assertEquals(1, m.server.abandons)
        assertEquals(OnlineEnding(EndReason.ABANDON, OnlineResult.WON), m.host.ui.online?.ending)
        assertNull("l'invité est revenu au solo", m.guest.ui.online)
        assertEquals(1, m.closed[Seat.GUEST])
        // Quitter un match déjà fini n'écrit plus rien
        m.host.onLeaveBattle()
        advanceUntilIdle()
        assertEquals(1, m.server.abandons)
    }

    @Test
    fun adversaireMuet_victoireReclameeToutSeul() = runTest(dispatcher) {
        val m = Match()
        m.host.playTurn(Seat.HOST)
        runCurrent()
        assertTrue(m.host.ui.online!!.waiting)
        advanceTimeBy((OnlineProtocol.CLAIM_DELAY_S + OnlineProtocol.CLAIM_MARGIN_S) * 1000L - 1_000)
        runCurrent()
        assertNull("pas de réclamation avant le délai", m.server.end)
        advanceUntilIdle()
        assertEquals(OnlineEnding(EndReason.CLAIM, OnlineResult.WON), m.host.ui.online?.ending)
        assertEquals(OnlineEnding(EndReason.CLAIM, OnlineResult.LOST), m.guest.ui.online?.ending)
        assertFalse(m.host.ui.online!!.waiting)
    }

    @Test
    fun coupDeLAdversaireArrive_pasDeReclamation() = runTest(dispatcher) {
        val m = Match()
        m.host.playTurn(Seat.HOST)
        runCurrent()
        advanceTimeBy(60_000)
        m.guest.playTurn(Seat.GUEST)
        advanceUntilIdle()
        assertNull(m.server.end)
        assertEquals(2, m.host.ui.turn)
    }

    @Test
    fun boutonAction_compteCommeUneActionDeJeu_pasLeDepartAutomatique() = runTest(dispatcher) {
        val m = Match()
        val before = m.host.ui.plays
        m.host.onEndTurn() // le chrono arrivé à zéro
        runCurrent()
        assertEquals(before, m.host.ui.plays)
        m.guest.onActionPressed()
        assertEquals(before + 1, m.guest.ui.plays)
    }

    @Test
    fun inactivite_defaitePourLInactif_victoirePourLAutre() = runTest(dispatcher) {
        val m = Match()
        m.host.onIdleForfeit()
        advanceUntilIdle()
        assertEquals(OnlineEnding(EndReason.ABANDON, OnlineResult.LOST), m.host.ui.online?.ending)
        assertEquals(OnlineEnding(EndReason.ABANDON, OnlineResult.WON), m.guest.ui.online?.ending)
        assertEquals("Abandon pour inactivité.", m.host.ui.endGame?.forfeitText)
    }

    @Test
    fun envoiEnEchec_erreurReseauPuisReessayer() = runTest(dispatcher) {
        val m = Match()
        m.server.submitFailures = 1
        m.host.playTurn(Seat.HOST)
        runCurrent()
        assertTrue(m.host.ui.online!!.networkError)
        assertFalse(m.server.hasMove(1, Seat.HOST))
        m.host.onRetryOnline()
        m.guest.playTurn(Seat.GUEST)
        advanceUntilIdle()
        m.host.settle()
        assertFalse(m.host.ui.online!!.networkError)
        assertEquals(2, m.host.ui.turn)
        assertEquals(2, m.guest.ui.turn)
    }

    @Test
    fun envoiSansReponse_borneParLeDelaiReseau() = runTest(dispatcher) {
        val m = Match()
        m.server.hangingSubmits = 1
        m.host.playTurn(Seat.HOST)
        runCurrent()
        assertFalse(m.host.ui.online!!.networkError)
        advanceTimeBy(OnlineProtocol.NETWORK_TIMEOUT_S * 1000L + 1)
        runCurrent()
        assertTrue(m.host.ui.online!!.networkError)
        m.host.onRetryOnline()
        runCurrent()
        assertTrue(m.server.hasMove(1, Seat.HOST))
    }
}
