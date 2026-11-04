package com.saturne.cut.ui.screens.battle

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/*
 * Aperçus de l'écran complet (BattleTestContent), sans ViewModel.
 * Une vraie partie est jouée par l'IA gloutonne jusqu'au tour voulu, puis traduite par le mapper de l'écran réel.
 * Pour changer le scénario, modifie les paramètres de previewState ; ne touche pas au moteur ici.
 */

/**
 * @param resolvedTurns nombre de tours entièrement joués avant l'aperçu.
 * @param openTurn ouvre le tour suivant (phase de préparation) si la partie n'est pas terminée.
 * @param pending pose une carte (la moins chère) dans la première salle, sans la valider.
 */
private fun previewState(resolvedTurns: Int, openTurn: Boolean = true, pending: Boolean = false): BattleTestUiState {
    val config = RealBattleConfig.WITH_ROOMS
    var state: BattleState = BattleEngine.newGame(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, Random(7))
    repeat(resolvedTurns) { turn ->
        state = BattleEngine.beginTurn(state, config)
        val planA = GreedyAi().plan(PlayerView.of(state, Side.A, config), Random(turn.toLong()))
        val planB = GreedyAi().plan(PlayerView.of(state, Side.B, config), Random(turn + 100L))
        state = (BattleEngine.resolveTurn(state, planA, planB, config) as TurnResolution.Resolved).state
    }
    if (openTurn && state.outcome == null) state = BattleEngine.beginTurn(state, config)
    val card = state.playerA.hand.minByOrNull { it.def.cost }
    val plan = if (pending && card != null) TurnPlan(listOf(PlaceCard(card.instanceId, 0))) else TurnPlan.EMPTY
    return toUiState(state, plan, config, log = emptyList())
}

@Composable
private fun PreviewScreen(state: BattleTestUiState, tutorial: TutorialMode = TutorialMode.NONE) =
    BattleTestContent(
        state = state,
        actions = BattleActions(),
        tutorial = tutorial,
        onTutorialOpen = {},
        onTutorialClose = {},
    )

@Preview(name = "Écran : tour 1 (préparation)", device = "spec:width=411dp,height=891dp", showBackground = true, backgroundColor = 0xFF0D0F17)
@Composable
private fun BattleTestScreenStartPreview() = PreviewScreen(previewState(resolvedTurns = 0))

@Preview(name = "Écran : tour 3 (combat)", device = "spec:width=411dp,height=891dp", showBackground = true, backgroundColor = 0xFF0D0F17)
@Composable
private fun BattleTestScreenCombatPreview() = PreviewScreen(previewState(resolvedTurns = 2))

@Preview(name = "Écran : pose en attente", device = "spec:width=411dp,height=891dp", showBackground = true, backgroundColor = 0xFF0D0F17)
@Composable
private fun BattleTestScreenPendingPreview() = PreviewScreen(previewState(resolvedTurns = 2, pending = true))

@Preview(name = "Écran : dernier jour", device = "spec:width=411dp,height=891dp", showBackground = true, backgroundColor = 0xFF0D0F17)
@Composable
private fun BattleTestScreenLastDayPreview() = PreviewScreen(previewState(resolvedTurns = 5))

@Preview(name = "Écran : partie terminée", device = "spec:width=411dp,height=891dp", showBackground = true, backgroundColor = 0xFF0D0F17)
@Composable
private fun BattleTestScreenEndPreview() = PreviewScreen(previewState(resolvedTurns = 6, openTurn = false))

@Preview(name = "Écran : tutoriel d'introduction", device = "spec:width=411dp,height=891dp", showBackground = true, backgroundColor = 0xFF0D0F17)
@Composable
private fun BattleTestScreenTutorialPreview() = PreviewScreen(previewState(resolvedTurns = 0), TutorialMode.INTRO)
