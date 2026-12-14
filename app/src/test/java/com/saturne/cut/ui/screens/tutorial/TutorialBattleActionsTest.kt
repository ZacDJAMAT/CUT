package com.saturne.cut.ui.screens.tutorial

import com.saturne.cut.domain.tutorial.BattleSignal
import com.saturne.cut.domain.tutorial.TutorialAction
import com.saturne.cut.domain.tutorial.TutorialMatch
import com.saturne.cut.domain.tutorial.TutorialStage
import com.saturne.cut.domain.tutorial.TutorialStageStore
import com.saturne.cut.domain.tutorial.ShellTab
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.ui.screens.battle.BattleViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le pont entre le tutoriel et un vrai combat du tutoriel (decks, salles, graine) : seule l'action attendue passe, et le
 * tutoriel n'avance que si le combat l'a jouée. Comme BattleViewModelTest, sans coroutine : la résolution d'un tour
 * n'est pas attendue (seul son départ, synchrone, compte).
 */
class TutorialBattleActionsTest {
    /** Packs de bienvenue déjà ouverts : le tutoriel reprend à l'onglet Combat. */
    private class MemoryStore(
        override var stage: TutorialStage = TutorialStage.PACKS_DONE,
        override val starterPacksOpened: Int = StarterPacks.COUNT,
    ) : TutorialStageStore

    private fun battle(motion: Boolean) =
        BattleViewModel(TutorialMatch.config, listOf(TutorialMatch.playerDeck, TutorialMatch.opponentDeck)).apply {
            setMotionEnabled(motion)
            onNewGame(TutorialMatch.TUTORIAL_SEED)
        }

    /** Tutoriel amené à la première pose (Batman & Robin dans la salle 1), jour 1 ouvert. */
    private fun tutorialAtFirstPlacement(): TutorialViewModel {
        val tutorial = TutorialViewModel(MemoryStore())
        tutorial.onAppReady()
        tutorial.onTabOpened(ShellTab.COMBAT)
        tutorial.onBattleSignal(BattleSignal(turn = 1, announced = true, resolving = false))
        var guard = 0
        while (tutorial.uiState.value.expected == null) {
            tutorial.onNarrationDone()
            check(guard++ < 30) { "première pose jamais atteinte" }
        }
        return tutorial
    }

    private val firstPlacement = TutorialAction.Place(TutorialMatch.BATMAN_ROBIN, TutorialMatch.ROOM_IMAX)

    @Test fun canPlace_seulementPourLaCarteEtLaSalleAttendues() {
        val tutorial = tutorialAtFirstPlacement()
        assertEquals(firstPlacement, tutorial.uiState.value.expected)
        val actions = TutorialBattleActions(battle(motion = false), tutorial, {}, {}).actions
        val card = TutorialMatch.BATMAN_ROBIN.toString()
        assertTrue(actions.canPlace(card, TutorialMatch.ROOM_IMAX, null))
        assertFalse(actions.canPlace(card, TutorialMatch.ROOM_RETROSPECTIVE, null))
        assertFalse(actions.canPlace(TutorialMatch.CATWOMAN.toString(), TutorialMatch.ROOM_IMAX, null))
        assertFalse(actions.canPlace(card, TutorialMatch.ROOM_IMAX, "cible"))
    }

    @Test fun poseHorsScript_ignoree_poseAttendue_jouee() {
        val tutorial = tutorialAtFirstPlacement()
        val battle = battle(motion = false)
        val actions = TutorialBattleActions(battle, tutorial, {}, {}).actions
        actions.onDropCard(TutorialMatch.CATWOMAN.toString(), TutorialMatch.ROOM_IMAX, null)
        actions.onSelectCard(TutorialMatch.CATWOMAN.toString())
        assertNull(battle.uiState.value.selectedCardId)
        assertEquals(0, battle.uiState.value.pendingCount)
        assertEquals(firstPlacement, tutorial.uiState.value.expected)

        actions.onSelectCard(TutorialMatch.BATMAN_ROBIN.toString())
        actions.onPlaceInRoom(TutorialMatch.ROOM_IMAX)
        assertEquals(1, battle.uiState.value.pendingCount)
        assertEquals(TutorialAction.EndTurn, tutorial.uiState.value.expected)
    }

    @Test fun poseRefuseeParLeCombat_leTutorielNAvancePas() {
        val tutorial = tutorialAtFirstPlacement()
        // Avec animations, le combat attend la fin de l'annonce du jour : il refuse toute pose
        val battle = battle(motion = true)
        val bridge = TutorialBattleActions(battle, tutorial, {}, {})
        bridge.perform(firstPlacement)
        assertEquals(0, battle.uiState.value.pendingCount)
        assertEquals(firstPlacement, tutorial.uiState.value.expected)
    }

    /**
     * Fin de tour hors de son étape : ignorée, rien ne part au combat. Le cas permis n'est pas joué ici : la résolution du
     * combat part sur le fil principal, absent des tests JVM (comme dans BattleViewModelTest).
     */
    @Test fun finDeTour_ignoreeHorsDeSonEtape() {
        val tutorial = tutorialAtFirstPlacement()
        val battle = battle(motion = false)
        val bridge = TutorialBattleActions(battle, tutorial, {}, {})
        bridge.actions.onEndTurn()
        bridge.perform(TutorialAction.EndTurn)
        assertFalse(battle.uiState.value.isResolving)
        assertEquals(firstPlacement, tutorial.uiState.value.expected)
        // Après la pose, l'étape suivante l'attend bien
        bridge.perform(firstPlacement)
        assertTrue(tutorial.allows(TutorialAction.EndTurn))
        assertFalse(tutorial.allows(firstPlacement))
    }

    @Test fun imageRetenuePendantUneExplication_puisRelachee() {
        val tutorial = TutorialViewModel(MemoryStore())
        tutorial.onAppReady()
        tutorial.onTabOpened(ShellTab.COMBAT)
        tutorial.onBattleSignal(BattleSignal(turn = 1, announced = true, resolving = false))
        var held = 0
        val bridge = TutorialBattleActions(battle(motion = false), tutorial, {}, { held++ })
        // Explication pendant un déroulé : l'image attend « Suite »
        tutorial.onBattleSignal(BattleSignal(turn = 1, announced = true, resolving = true))
        assertTrue(tutorial.uiState.value.awaitsNarration)
        assertFalse(tutorial.uiState.value.advanceAllowed)
        bridge.actions.onCombatAdvance()
        assertEquals(1, held)
        // Déroulé fini : le passage d'image est libre et part au combat
        tutorial.onBattleSignal(BattleSignal(turn = 1, announced = true, resolving = false))
        assertTrue(tutorial.uiState.value.advanceAllowed)
        bridge.actions.onCombatAdvance()
        assertEquals(1, held)
    }
}
