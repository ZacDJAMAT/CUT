package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.catalog.MythicTestDecks
import com.saturne.cut.domain.battle.catalog.RealCardCatalog
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnPresenter
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner
import com.saturne.cut.ui.screens.battle.sequence.PreparedTurn
import com.saturne.cut.ui.screens.battle.toUiState
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel

/*
 * Aperçu du Projet Blair Witch joué par l'adversaire (360 x 800 dp, thème sombre), avec le vrai moteur et le vrai déroulé :
 * tour 4, la carte arrive face cachée ; fin du tour 5, elle se dévoile et sa présentation attend un toucher ; tour 6, bonus actif.
 * La boucle repart ensuite du début.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val ROOM = 1
private const val BLAIR_ID = 20

/** Temps pour regarder le plateau entre deux tours. */
private const val PAUSE_MILLIS = 6000L

private val config = BattleConfig()

private fun blairWitch(): CardDef = MythicTestDecks.all.flatMap { it.cards }
    .first { (it as? FilmDef)?.ability == MythicAbility.CASSETTE_RETROUVEE }

private fun card(id: Int, slug: String) = CardInstance(id, RealCardCatalog.card(slug))

private fun seat(id: Int, slug: String) = SeatedCard(card(id, slug))

/** Début du tour 4 : quelques cartes de chaque côté, Blair Witch dans la main adverse. */
private fun beforeBlair() = BattleState(
    turn = 4, phase = TurnPhase.PLANNING,
    playerA = PlayerState(
        deck = listOf(card(8, "catwoman"), card(9, "spectre")),
        hand = listOf(card(5, "halle-berry"), card(6, "george-clooney"), card(7, "ang-lee")),
        energy = 4,
    ),
    playerB = PlayerState(deck = emptyList(), hand = listOf(CardInstance(BLAIR_ID, blairWitch())), energy = 4),
    rooms = listOf(
        RoomState(0, RoomEffect.NEUTRAL, true, listOf(seat(0, "hulk")), listOf(seat(10, "batman-robin"))),
        RoomState(ROOM, RoomEffect.NEUTRAL, true, listOf(seat(1, "green-lantern")), emptyList()),
        RoomState(2, RoomEffect.NEUTRAL, true, listOf(seat(2, "batman-forever")), listOf(seat(12, "spectre"))),
    ),
    outcome = null,
)

private fun resolveTurn(before: BattleState, opponent: TurnPlan): PreparedTurn {
    val outcome = BattleTurnRunner.resolve(before, TurnPlan.EMPTY, BattleAi { _, _ -> opponent }, Random(1), config)
    return BattleTurnPresenter.prepare(outcome as BattleTurnRunner.TurnOutcome.Done, config, motion = true)
}

/** Plateau au repos (tour de préparation). */
private fun planning(state: BattleState): BattleTestUiState =
    toUiState(state, TurnPlan.EMPTY, config, emptyList()).copy(playerName = "Vous", opponentName = "Adversaire")

/** Image [index] du déroulé, composée comme dans le ViewModel : l'état résolu, mais mains et énergie d'avant la pioche du tour suivant. */
private fun playing(turn: PreparedTurn, index: Int): BattleTestUiState {
    val frame = turn.frames[index]
    val held = turn.outcome.beforeTurnStart
    val base = planning(turn.outcome.state.copy(playerA = held.playerA, playerB = held.playerB))
    return base.copy(
        rooms = frame.rooms, hand = frame.hand ?: base.hand, drawnIds = frame.drawn, isResolving = true,
        combat = CombatUi(index, turn.frames.size, frame.holdMillis, frame.focusRoom, frame.attack, frame.damage, frame.intro, frame.ignite, frame.scene),
    )
}

@Composable
private fun CassetteLoop() {
    var run by remember { mutableIntStateOf(0) }
    // key(run) : tout l'écran est recréé à chaque tour de boucle
    key(run) {
        val turns = remember {
            val fourth = resolveTurn(beforeBlair(), TurnPlan(listOf(PlaceCard(BLAIR_ID, ROOM))))
            listOf(fourth, resolveTurn(fourth.outcome.state, TurnPlan.EMPTY))
        }
        var state by remember { mutableStateOf(planning(beforeBlair())) }
        val advance = remember { Channel<Unit>(Channel.CONFLATED) }
        LaunchedEffect(Unit) {
            delay(PAUSE_MILLIS)
            for (turn in turns) {
                for (index in turn.frames.indices) {
                    state = playing(turn, index)
                    // L'écran demande la suite après la pause de l'image (ou au toucher, pour la présentation)
                    advance.receive()
                }
                state = planning(turn.outcome.state)
                delay(PAUSE_MILLIS)
            }
            delay(PAUSE_MILLIS)
            run++
        }
        BattleContent(state, BattleActions(onCombatAdvance = { advance.trySend(Unit) }))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Blair Witch adverse, en boucle")
@Composable private fun CassetteTheirsLoopPreview() = CassetteLoop()
