package com.saturne.cut.ui.screens.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.saturne.cut.domain.tutorial.BattleSignal
import com.saturne.cut.domain.tutorial.FrameAttack
import com.saturne.cut.domain.tutorial.FrameSignal
import com.saturne.cut.domain.tutorial.TutorialMode
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleUiState

/**
 * Partie scriptée du tutoriel, en plein écran sur l'onglet Combat. Elle a son propre combat (decks, salles et graine du
 * tutoriel), distinct de celui du menu CinéClap, qu'elle n'appelle jamais. L'écran de combat est réutilisé tel quel
 * ([BattleContent]) avec des actions filtrées ; pendant une explication, il reçoit un état « en cours de résolution »
 * qui le fige (seulement une fois l'annonce du jour passée, sinon l'annonce attendrait). Chaque changement d'état du
 * combat est envoyé au tutoriel.
 *
 * [onFullScreenChange] : comme `CineClapHub`, prévient l'app de retirer sa barre de navigation.
 */
@Composable
fun TutorialBattleStage(tutorial: TutorialViewModel, onFullScreenChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val ui by tutorial.uiState.collectAsState()
    val motion = rememberSystemMotionEnabled()
    LaunchedEffect(motion) { tutorial.setMotionEnabled(motion) }
    LaunchedEffect(Unit) { onFullScreenChange(true) }
    DisposableEffect(Unit) { onDispose { onFullScreenChange(false) } }
    // Le combat est créé et vidé par le tutoriel (un neuf par lancement) ; l'écran ne fait que l'afficher. Partie finie,
    // il n'y en a plus : rien n'est recréé pendant les dernières recompositions avant le retour au hub
    val battle = tutorial.battle.collectAsState().value ?: return

    val state by battle.uiState.collectAsState()
    // Pas sauvegardé : après une recréation, l'écran de combat rejoue « annonce passée » et le remet à jour
    var announcedTurn by remember(battle) { mutableIntStateOf(0) }
    var advanceHeld by remember(battle) { mutableStateOf(false) }
    val bridge = remember(battle, tutorial) {
        TutorialBattleActions(battle, tutorial, onAnnounced = { announcedTurn = it }, onAdvanceHeld = { advanceHeld = true })
    }
    val signal = battleSignal(state, announced = !motion || announcedTurn >= state.turn)
    LaunchedEffect(signal) { tutorial.onBattleSignal(signal) }
    // Image retenue pendant une explication : elle repart dès que le tutoriel le permet
    LaunchedEffect(ui.advanceAllowed, advanceHeld) {
        if (ui.advanceAllowed && advanceHeld) {
            advanceHeld = false
            battle.onCombatAdvance()
        }
    }
    val frozen = ui.freezeBoard && announcedTurn >= state.turn
    val roomEffects = remember(state.rooms) { state.rooms.map { it.effectText } }
    val skipRequest = rememberSkipRequest()

    ProvideMotionEnabled(motion) {
        Box(modifier.fillMaxSize()) {
            // Pendant une explication, TalkBack ne lit que le dictaphone : le plateau figé n'offre rien à toucher. L'enveloppe
            // est côté tutoriel, l'écran de combat reçoit les mêmes paramètres
            Box(Modifier.fillMaxSize().then(if (ui.awaitsNarration) Modifier.clearAndSetSemantics { } else Modifier)) {
                BattleContent(state = if (frozen) state.copy(isResolving = true) else state, actions = bridge.actions)
            }
            TutorialBattleOverlay(
                ui = ui, roomEffects = roomEffects, motion = motion,
                onNext = tutorial::onNarrationDone,
                onDoForMe = { ui.expected?.let(bridge::perform) },
                onSkip = { skipRequest.value = true },
            )
        }
    }
    // Composé après l'écran de combat : ce retour passe avant le sien
    TutorialSkipGate(
        skipRequest, canSkip = ui.canSkip, onSkip = tutorial::onSkip, toDeck = ui.mode == TutorialMode.FIRST_RUN,
    )
}

/** L'état du combat réduit à ce que le script regarde. */
private fun battleSignal(state: BattleUiState, announced: Boolean): BattleSignal {
    val combat = state.combat
    return BattleSignal(
        turn = state.turn,
        announced = announced,
        resolving = state.isResolving,
        frame = combat?.let {
            val attack = when (it.attack) {
                RoomAttack.NONE -> FrameAttack.NONE
                RoomAttack.THEIRS -> FrameAttack.THEIRS
                RoomAttack.MINE -> FrameAttack.MINE
            }
            FrameSignal(it.focusRoom, attack, mythicIntroMine = it.intro?.mine == true)
        },
        endGame = state.endGame != null && state.endGameVisible,
    )
}
