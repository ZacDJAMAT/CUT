package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.online.ClapStakes
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.BattleViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Clap! d'un match misé, de bout en bout dans deux ViewModels reliés au même serveur en mémoire : mise affichée, Clap!
 * vu tout de suite par l'adversaire, mise montée pour les deux sans acceptation, bonus du dernier tour, règlement demandé au portefeuille.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BattleViewModelClapTest {
    private val dispatcher = StandardTestDispatcher()
    private val config = RealBattleConfig.WITH_ROOMS

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = BattleViewModel(
        config, RealDecks.all, drawContext = dispatcher, thinkContext = dispatcher, thinkingScale = 0.0, computeContext = dispatcher,
    ).apply { setMotionEnabled(false) }

    private inner class Match(caps: Pair<Int, Int>? = 200 to 200) {
        val server = FakeMatchServer("ABC234", RealDecks.all[0], RealDecks.all[1], caps)
        /** Demandes de règlement de la mise, par siège. */
        val syncs = mutableMapOf(Seat.HOST to 0, Seat.GUEST to 0)
        /** Sièges qui ont gagné aux points un match misé (fin en attente de concession). */
        val wins = mutableListOf<Seat>()
        /** Match oublié pour la reprise, par siège. */
        val closed = mutableMapOf(Seat.HOST to 0, Seat.GUEST to 0)
        val host = start(Seat.HOST)
        val guest = start(Seat.GUEST)

        private fun start(seat: Seat) = viewModel().also { vm ->
            val session = OnlineBattleSession(
                server.view(seat),
                onStakeChange = { syncs[seat] = syncs.getValue(seat) + 1 },
                onWonOnScore = { wins += seat },
                onClosed = { closed[seat] = closed.getValue(seat) + 1 },
            )
            vm.startOnline(server.setup(seat), session)
        }

        fun vm(seat: Seat) = if (seat == Seat.HOST) host else guest
    }

    private val BattleViewModel.ui: BattleUiState get() = uiState.value
    private val BattleViewModel.stake: OnlineStakeUi? get() = ui.online?.stake

    private fun BattleViewModel.settle() {
        while (ui.combat != null) onCombatAdvance()
    }

    private fun BattleViewModel.endTurn() {
        settle()
        ui.rushes.firstOrNull()?.let { onChooseRushes(it.id) }
        onEndTurn()
    }

    private fun TestScope.playTurn(m: Match) {
        m.host.endTurn()
        m.guest.endTurn()
        advanceUntilIdle()
        m.host.settle()
        m.guest.settle()
    }

    @Test
    fun `match misé, 50 en jeu, Clap! possible, mise de base payée d'avance au lancement`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        assertEquals(OnlineStakeUi(stake = 50, canClap = true), m.host.stake)
        assertEquals(1, m.syncs[Seat.HOST])
        assertEquals(1, m.syncs[Seat.GUEST])
    }

    @Test
    fun `match entre amis, pas de mise, le clap reste décoratif`() = runTest(dispatcher) {
        val m = Match(caps = null)
        runCurrent()
        assertNull(m.host.stake)
        m.host.onClap()
        advanceUntilIdle()
        assertNull(m.server.match.value?.clapA)
        assertEquals(0, m.syncs[Seat.HOST])
    }

    @Test
    fun `l'adversaire voit le Clap! tout de suite, la mise monte de 50 chacun sans attendre de coup`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.host.onClap()
        // Montré tout de suite chez le Clapeur, puis écrit
        assertTrue(m.host.stake!!.clapped)
        assertFalse(m.host.stake!!.canClap)
        assertEquals(ClapBlock.USED, m.host.stake?.blocked)
        assertEquals(100, m.host.stake?.stake)
        advanceUntilIdle()
        assertEquals(1, m.server.match.value?.clapA)
        assertEquals(OnlineStakeUi(stake = 100, canClap = true, opponentClapTurn = 1), m.guest.stake)
        // Les deux doivent payer d'avance la nouvelle mise : le règlement est demandé aux deux
        assertEquals(2, m.syncs[Seat.GUEST])
        // Le Clap! reste affiché sans rien de plus au tour suivant
        playTurn(m)
        assertEquals(100, m.guest.stake?.stake)
        assertEquals(1, m.guest.stake?.opponentClapTurn)
    }

    @Test
    fun `un Clap! de chaque joueur, 150 chacun, puis 200 au dernier tour`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.host.onClap()
        advanceUntilIdle()
        m.guest.onClap()
        advanceUntilIdle()
        assertEquals(150, m.host.stake?.stake)
        assertEquals(150, m.guest.stake?.base)
        assertFalse(m.host.stake!!.canClap)
        repeat(ClapStakes.LAST_CLAP_TURN) { playTurn(m) }
        assertEquals(200, m.host.stake?.stake)
        assertEquals(150, m.host.stake?.base)
        assertTrue(m.host.stake!!.lastTurnBonus)
    }

    @Test
    fun `dernier tour, 50 de plus chacun d'office même sans Clap!, pas avant`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        repeat(ClapStakes.LAST_CLAP_TURN - 1) { playTurn(m) }
        assertEquals(50, m.guest.stake?.stake)
        assertFalse(m.guest.stake!!.lastTurnBonus)
        playTurn(m)
        assertEquals(100, m.guest.stake?.stake)
        assertEquals(50, m.guest.stake?.base)
        assertTrue(m.guest.stake!!.lastTurnBonus)
        assertEquals(100, m.host.stake?.stake)
    }

    @Test
    fun `quitter après un Clap!, la mise montée est perdue, endTurn 5 sans bonus`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.host.onClap()
        advanceUntilIdle()
        val before = m.syncs.getValue(Seat.GUEST)
        m.guest.onLeaveBattle()
        advanceUntilIdle()
        assertEquals(MatchEnd(EndReason.ABANDON, Seat.HOST), m.server.end)
        assertEquals(5, m.server.match.value?.endTurn)
        assertTrue("la perte se règle après l'abandon", m.syncs.getValue(Seat.GUEST) > before)
        assertEquals(100, m.host.stake?.net)
    }

    @Test
    fun `quitter au dernier tour ouvert, endTurn 6 et le bonus est perdu aussi`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        repeat(ClapStakes.LAST_CLAP_TURN) { playTurn(m) }
        m.guest.onLeaveBattle()
        advanceUntilIdle()
        assertEquals(6, m.server.match.value?.endTurn)
        assertEquals(100, m.host.stake?.net)
    }

    @Test
    fun `abandon confirmé, l'écran de défaite s'ouvre tout de suite avec la mise perdue, le match est oublié`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.host.onClap()
        advanceUntilIdle()
        val before = m.syncs.getValue(Seat.GUEST)
        m.guest.onAbandonOnline()
        // Avant toute réponse du réseau : défaite, perte de la mise montée (100), match enregistré oublié
        val shown = m.guest.ui
        assertEquals(com.saturne.cut.ui.screens.battle.GameResult.DEFEAT, shown.endGame?.result)
        assertTrue(shown.endGameVisible)
        assertTrue(shown.online?.over == true)
        assertEquals(-100, m.guest.stake?.net)
        assertTrue(m.closed.getValue(Seat.GUEST) >= 1)
        advanceUntilIdle()
        assertEquals(MatchEnd(EndReason.ABANDON, Seat.HOST), m.server.end)
        assertEquals(1, m.server.abandons)
        assertEquals(-100, m.guest.stake?.net)
        // Règlement demandé par l'écriture et par l'écoute du match : idempotent (même état du match), jamais plus de deux
        assertTrue(m.syncs.getValue(Seat.GUEST) - before in 1..2)
        // Quitter ensuite depuis le panneau n'abandonne pas une seconde fois
        m.guest.onLeaveBattle()
        advanceUntilIdle()
        assertEquals(1, m.server.abandons)
        assertEquals(100, m.host.stake?.net)
    }

    @Test
    fun `abandon au dernier tour ouvert, la défaite affichée compte le bonus`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        repeat(ClapStakes.LAST_CLAP_TURN) { playTurn(m) }
        m.guest.onAbandonOnline()
        assertEquals(-100, m.guest.stake?.net)
        advanceUntilIdle()
        assertEquals(6, m.server.match.value?.endTurn)
        assertEquals(-100, m.guest.stake?.net)
    }

    @Test
    fun `abandon sur un match sans mise, défaite sans montant`() = runTest(dispatcher) {
        val m = Match(caps = null)
        runCurrent()
        m.guest.onAbandonOnline()
        assertEquals(com.saturne.cut.ui.screens.battle.GameResult.DEFEAT, m.guest.ui.endGame?.result)
        assertNull(m.guest.stake)
        advanceUntilIdle()
        assertEquals(1, m.server.abandons)
    }

    @Test
    fun `Clap! refusé par le serveur, il disparaît et reste possible`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.server.clapFailures = 1
        m.host.onClap()
        advanceUntilIdle()
        assertNull(m.server.match.value?.clapA)
        assertEquals(OnlineStakeUi(stake = 50, canClap = true), m.host.stake)
    }

    @Test
    fun `plus de Clap! une fois mon coup parti`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.host.endTurn()
        runCurrent()
        assertFalse(m.host.stake!!.canClap)
        assertEquals(ClapBlock.MOVE_SENT, m.host.stake?.blocked)
        m.host.onClap()
        runCurrent()
        assertNull(m.server.match.value?.clapA)
    }

    @Test
    fun `plafond de 100, un seul Clap! dans la partie`() = runTest(dispatcher) {
        val m = Match(caps = 200 to 100)
        runCurrent()
        m.guest.onClap()
        advanceUntilIdle()
        assertEquals(1, m.server.match.value?.clapB)
        assertFalse(m.host.stake!!.canClap)
        assertEquals(ClapBlock.CAP, m.host.stake?.blocked)
        m.host.onClap()
        advanceUntilIdle()
        assertNull(m.server.match.value?.clapA)
    }

    @Test
    fun `fin de partie, gain affiché au vainqueur, perte au perdant`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.guest.onClap()
        advanceUntilIdle()
        repeat(config.turns) { playTurn(m) }
        val end = requireNotNull(m.server.end)
        val stake = requireNotNull(m.server.match.value?.stake)
        assertEquals(100, stake.stake)
        val endTurn = m.server.match.value?.endTurn
        assertEquals(ClapStakes.LAST_TURN, endTurn)
        assertEquals(stake.net(Seat.HOST, end, endTurn), m.host.stake?.net)
        assertEquals(stake.net(Seat.GUEST, end, endTurn), m.guest.stake?.net)
        // 100 après le Clap!, 150 avec le bonus du dernier tour (ou 0 à l'égalité)
        assertEquals(150, stake.stakeAt(ClapStakes.LAST_TURN))
        assertTrue(kotlin.math.abs(m.host.stake?.net ?: 0) in listOf(0, 150))
    }

    @Test
    fun `passé le tour 5, Clap! grisé avec sa raison`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        repeat(ClapStakes.LAST_CLAP_TURN) { playTurn(m) }
        assertFalse(m.host.stake!!.canClap)
        assertEquals(ClapBlock.LATE, m.host.stake?.blocked)
    }

    /** Pose toutes les cartes de la main qu'elle peut (le moteur refuse les poses illégales sans rien changer). */
    private fun BattleViewModel.playHand() {
        settle()
        ui.rushes.firstOrNull()?.let { onChooseRushes(it.id) }
        ui.hand.forEach { card -> (0 until ROOMS).forEach { room -> onDropCard(card.id, room) } }
    }

    /**
     * Joue toute la partie (l'hôte pose ses cartes, l'invité passe : l'hôte gagne aux points), la fin du dernier tour
     * laissée à [advanceTimeBy] par le test ; rend le siège gagnant.
     */
    private fun TestScope.playToLastTurn(m: Match): Seat {
        repeat(config.turns - 1) {
            m.host.playHand()
            playTurn(m)
        }
        m.host.playHand()
        m.host.endTurn()
        m.guest.endTurn()
        advanceTimeBy(RESOLVE_MS)
        m.host.settle()
        m.guest.settle()
        val net = requireNotNull(m.host.stake?.net) { "fin calculée attendue" }
        assertTrue("partie à vainqueur attendue pour ce test", net != 0)
        return if (net > 0) Seat.HOST else Seat.GUEST
    }

    @Test
    fun `fin aux points, le perdant concède tout de suite, le gagnant n'écrit rien`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        val winner = playToLastTurn(m)
        assertEquals(MatchEnd(EndReason.SCORE, winner), m.server.end)
        assertEquals(listOf(winner), m.wins)
        assertEquals(1, m.closed[winner])
        assertEquals(1, m.closed[winner.opponent])
        assertFalse(m.vm(winner).stake!!.confirming)
    }

    @Test
    fun `perdant qui ne concède pas, le gagnant attend sans erreur ni écriture, gain en attente`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.server.concessionsDenied = true
        val syncsBefore = m.syncs.getValue(Seat.HOST)
        val winner = playToLastTurn(m)
        assertEquals(Seat.HOST, winner)
        advanceTimeBy(LONG_WAIT_MS)
        assertNull(m.server.end)
        assertEquals(MatchStatus.PLAYING, m.server.match.value?.status)
        assertTrue(m.vm(winner).stake!!.confirming)
        assertTrue(m.vm(winner).stake!!.net!! > 0)
        assertFalse(m.vm(winner).ui.online!!.networkError)
        assertEquals(0, m.closed[winner])
        assertTrue("le reçu de mise est assuré à la fin", m.syncs.getValue(Seat.HOST) > syncsBefore)
    }

    @Test
    fun `le gagnant quitte l'écran, le match reste enregistré, la concession tardive est enregistrée`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        m.server.concessionsDenied = true
        val winner = playToLastTurn(m)
        m.vm(winner).onLeaveBattle()
        advanceTimeBy(LONG_WAIT_MS)
        assertNull(m.server.end)
        assertEquals("pas d'abandon d'un match gagné", 0, m.server.abandons)
        assertEquals("gardé pour la reprise et le rattrapage", 0, m.closed[winner])
        // Le perdant revient et concède
        m.server.concessionsDenied = false
        m.vm(winner.opponent).onRetryOnline()
        advanceTimeBy(RESOLVE_MS)
        assertEquals(MatchEnd(EndReason.SCORE, winner), m.server.end)
    }

    @Test
    fun `coup adverse invalide sur un match misé, fin sans vainqueur écrite tout de suite, mise rendue`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        // L'hôte lit un coup illisible de l'invité au tour 2 ; l'invité, lui, lit l'hôte normalement
        m.server.tamper = { turn, seat, move -> if (turn == 2 && seat == Seat.GUEST) IncomingTurn.Malformed else IncomingTurn.Valid(move) }
        playTurn(m)
        m.host.endTurn()
        m.guest.endTurn()
        advanceTimeBy(RESOLVE_MS)
        assertEquals(MatchEnd(EndReason.INVALID_MOVE, winner = null), m.server.end)
        assertEquals(OnlineResult.NO_WINNER, m.host.ui.online?.ending?.result)
        assertEquals(0, m.host.stake?.net)
        assertEquals(0, m.guest.stake?.net)
        assertFalse(m.host.ui.online!!.networkError)
    }

    @Test
    fun `coup invalide dont je suis l'auteur sur un match misé, aussi sans vainqueur`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        // L'invité lit un coup illisible de l'hôte : fautif l'hôte ; l'hôte, lui, lit l'invité normalement
        m.server.tamper = { turn, seat, move -> if (turn == 2 && seat == Seat.HOST) IncomingTurn.Malformed else IncomingTurn.Valid(move) }
        playTurn(m)
        m.host.endTurn()
        m.guest.endTurn()
        advanceTimeBy(RESOLVE_MS)
        assertEquals(MatchEnd(EndReason.INVALID_MOVE, winner = null), m.server.end)
        assertEquals(0, m.guest.stake?.net)
    }

    @Test
    fun `dernier tour de Clap! et coup parti, la raison est le tour et non le coup`() = runTest(dispatcher) {
        val m = Match()
        runCurrent()
        repeat(ClapStakes.LAST_CLAP_TURN - 1) { playTurn(m) }
        m.host.endTurn()
        runCurrent()
        assertEquals(ClapBlock.LATE, m.host.stake?.blocked)
    }

    @Test
    fun `plafond atteint et coup parti, la raison est le plafond`() = runTest(dispatcher) {
        val m = Match(caps = 200 to 50)
        runCurrent()
        m.host.endTurn()
        runCurrent()
        assertEquals(ClapBlock.CAP, m.host.stake?.blocked)
    }

    private companion object {
        /** Temps laissé à la résolution du dernier tour (tout tourne sur le répartiteur de test). */
        const val RESOLVE_MS = 1_000L
        const val ROOMS = 3
        /** Bien plus long que tout délai du protocole : rien ne doit s'écrire tout seul. */
        const val LONG_WAIT_MS = 30 * 60 * 1_000L
    }
}
