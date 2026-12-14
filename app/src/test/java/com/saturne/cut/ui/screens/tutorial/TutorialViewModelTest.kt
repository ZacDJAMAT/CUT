package com.saturne.cut.ui.screens.tutorial

import com.saturne.cut.domain.tutorial.AppSignal
import com.saturne.cut.domain.tutorial.CineClapPage
import com.saturne.cut.domain.tutorial.TutorialAction
import com.saturne.cut.domain.tutorial.TutorialCondition
import com.saturne.cut.domain.tutorial.TutorialFocus
import com.saturne.cut.domain.tutorial.TutorialLine
import com.saturne.cut.domain.tutorial.TutorialMachine
import com.saturne.cut.domain.tutorial.TutorialMode
import com.saturne.cut.domain.tutorial.TutorialPart
import com.saturne.cut.domain.tutorial.TutorialScene
import com.saturne.cut.domain.tutorial.TutorialSceneTitle
import com.saturne.cut.domain.tutorial.TutorialStage
import com.saturne.cut.domain.tutorial.TutorialStageStore
import com.saturne.cut.domain.tutorial.TutorialStep
import com.saturne.cut.domain.tutorial.TutorialTarget
import com.saturne.cut.domain.tutorial.ShellTab
import com.saturne.cut.domain.gacha.StarterPacks
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.isActive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialViewModelTest {
    private class MemoryStore(
        override var stage: TutorialStage = TutorialStage.NOT_STARTED,
        override val starterPacksOpened: Int = 0,
    ) : TutorialStageStore

    /** Script minuscule : une scène de partie (une explication, une action), une scène de partie 2 (une explication). */
    private val scenes = listOf(
        TutorialScene(
            1, TutorialSceneTitle.ROLLING, TutorialPart.MATCH,
            listOf(
                TutorialStep.Narrate(TutorialLine.WELCOME, TutorialFocus.None),
                TutorialStep.Do(TutorialLine.END_TURN_SECRET, TutorialFocus.EndTurn, TutorialAction.EndTurn),
            ),
        ),
        TutorialScene(2, TutorialSceneTitle.WRAP, TutorialPart.TOUR, listOf(TutorialStep.Narrate(TutorialLine.FINALE, TutorialFocus.None))),
    )

    private fun viewModel(store: TutorialStageStore) = TutorialViewModel(store, TutorialMachine(scenes))

    @Test fun premierLancement_passer_meneALaPartie2_obligatoire() {
        val store = MemoryStore()
        val vm = viewModel(store)
        vm.onAppReady()
        vm.onSkip()
        assertTrue(vm.uiState.value.inTour)
        assertNull(vm.battle.value)
        assertEquals(TutorialStage.MATCH_DONE, store.stage)
        assertFalse(vm.uiState.value.canSkip)
        vm.onSkip()
        assertTrue(vm.uiState.value.active)
    }

    @Test fun premierLancement_jouéEnEntier_puisAvancementEnregistre() {
        val store = MemoryStore()
        val vm = viewModel(store)
        vm.onAppReady()
        var ui = vm.uiState.value
        assertTrue(ui.inMatch)
        assertEquals(TutorialMode.FIRST_RUN, ui.mode)
        assertTrue(ui.canSkip)
        assertTrue(ui.freezeBoard && ui.awaitsNarration)

        vm.onNarrationDone()
        ui = vm.uiState.value
        assertEquals(TutorialAction.EndTurn, ui.expected)
        assertFalse(ui.freezeBoard)
        assertFalse(vm.allows(TutorialAction.Place(0, 0)))
        assertTrue(vm.allows(TutorialAction.EndTurn))

        vm.onPerformed(TutorialAction.EndTurn)
        assertEquals(TutorialPart.TOUR, vm.uiState.value.part)
        assertFalse(vm.uiState.value.inMatch)
        assertEquals(TutorialStage.MATCH_DONE, store.stage)

        vm.onNarrationDone()
        assertFalse(vm.uiState.value.active)
        assertEquals(TutorialStage.DONE, store.stage)
    }

    @Test fun ongletRouvert_pendantUnTutoriel_neRecommencePas() {
        val vm = viewModel(MemoryStore())
        vm.onAppReady()
        val run = vm.uiState.value.run
        vm.onNarrationDone()
        vm.onAppReady()
        assertEquals(run, vm.uiState.value.run)
        assertEquals(TutorialLine.END_TURN_SECRET, vm.uiState.value.line)
    }

    @Test fun tutorielFini_neSeRelancePasSeul() {
        val vm = viewModel(MemoryStore(TutorialStage.DONE))
        vm.onAppReady()
        assertFalse(vm.uiState.value.active)
        assertFalse(vm.allows(TutorialAction.EndTurn))
    }

    @Test fun relance_avecPasser_neReculeNiNAvanceLEnregistrement() {
        val store = MemoryStore(TutorialStage.DONE)
        val vm = viewModel(store)
        vm.onReplayRequested()
        val ui = vm.uiState.value
        assertTrue(ui.inMatch)
        assertTrue(ui.canSkip)
        assertEquals(1, ui.run)
        vm.onSkip()
        assertFalse(vm.uiState.value.active)
        assertEquals(TutorialStage.DONE, store.stage)
        // Une nouvelle relance repart d'un combat neuf
        vm.onReplayRequested()
        assertEquals(2, vm.uiState.value.run)
    }

    /** « Revoir » avant la fin du premier tutoriel : c'est lui qui reprend là où il en était. */
    @Test fun relanceAvantLaFinDuPremier_reprendLePremier() {
        val fresh = viewModel(MemoryStore(TutorialStage.NOT_STARTED))
        fresh.onReplayRequested()
        assertEquals(TutorialMode.FIRST_RUN, fresh.uiState.value.mode)
        assertTrue(fresh.uiState.value.inMatch)

        val store = MemoryStore(TutorialStage.MATCH_DONE)
        val afterMatch = viewModel(store)
        afterMatch.onReplayRequested()
        var ui = afterMatch.uiState.value
        assertEquals(TutorialMode.FIRST_RUN, ui.mode)
        assertTrue(ui.inTour)
        assertFalse(ui.canSkip)
        afterMatch.onSkip()
        assertTrue(afterMatch.uiState.value.active)
        // Pendant ce premier tutoriel, un nouvel appui ne recommence rien
        val run = ui.run
        afterMatch.onReplayRequested()
        ui = afterMatch.uiState.value
        assertEquals(run, ui.run)
        afterMatch.onNarrationDone()
        assertEquals(TutorialStage.DONE, store.stage)
    }

    /**
     * Le combat de la partie scriptée appartient au tutoriel : créé à l'entrée dans la partie, vidé et retiré dès qu'elle
     * est finie ou relancée. Après le retrait, rien ne peut en recréer un (l'écran ne le crée jamais).
     */
    @Test fun combatDuTutoriel_creeALEntree_videARelanceEtEnFinDePartie() {
        val vm = viewModel(MemoryStore())
        assertNull(vm.battle.value)
        vm.onAppReady()
        val first = checkNotNull(vm.battle.value)
        vm.onNarrationDone()
        assertTrue(first === vm.battle.value)
        assertTrue(first.viewModelScope.isActive)
        vm.onPerformed(TutorialAction.EndTurn)
        // Partie finie : partie 2, plus aucun combat
        assertNull(vm.battle.value)
        assertFalse(first.viewModelScope.isActive)
        vm.onNarrationDone()
        assertNull(vm.battle.value)

        val replay = viewModel(MemoryStore(TutorialStage.DONE))
        replay.onReplayRequested()
        val a = checkNotNull(replay.battle.value)
        replay.onReplayRequested()
        val b = checkNotNull(replay.battle.value)
        assertTrue(a !== b)
        assertFalse(a.viewModelScope.isActive)
        assertTrue(b.viewModelScope.isActive)
        replay.onSkip()
        assertNull(replay.battle.value)
        assertFalse(b.viewModelScope.isActive)
    }

    @Test fun repriseApresLaPartie_commenceALaPartie2() {
        val vm = viewModel(MemoryStore(TutorialStage.MATCH_DONE))
        vm.onAppReady()
        assertEquals(TutorialPart.TOUR, vm.uiState.value.part)
        assertNull(vm.uiState.value.expected)
    }

    @Test fun partie2_premierLancement_raccourcisPuisFinEnregistrée() {
        val store = MemoryStore(TutorialStage.MATCH_DONE)
        val vm = TutorialViewModel(store)
        vm.onAppReady()
        var ui = vm.uiState.value
        assertTrue(ui.inTour)
        assertFalse(ui.canSkip)
        assertEquals(TutorialCondition.PageOpened(CineClapPage.DECK), ui.tourGoal)
        vm.onAppSignal(app(page = CineClapPage.DECK, canAutoBuild = true))
        ui = vm.uiState.value
        // Explication sur les cases : rien à faire à la place du joueur
        assertTrue(ui.awaitsNarration)
        assertNull(ui.tourGoal)
        repeat(3) { vm.onNarrationDone() }
        assertEquals(TutorialCondition.DeckReady, vm.uiState.value.tourGoal)
        assertEquals(TutorialLine.DECK_AUTO, vm.uiState.value.line)
        vm.onAppSignal(app(page = CineClapPage.DECK, ready = true))
        assertEquals(TutorialLine.DECK_EDIT, vm.uiState.value.line)
        vm.onNarrationDone()
        assertEquals(TutorialLine.FINALE, vm.uiState.value.line)
        assertEquals(TutorialStage.MATCH_DONE, store.stage)
        vm.onNarrationDone()
        assertFalse(vm.uiState.value.active)
        assertEquals(TutorialStage.DONE, store.stage)
    }

    @Test fun partie2_relance_deckAutoRaconte_sansRaccourciSurLeDeck() {
        val deckScene = TutorialScene(
            18, TutorialSceneTitle.DECK_CASTING, TutorialPart.TOUR,
            steps = listOf(
                TutorialStep.Await(TutorialLine.DECK_AUTO, TutorialFocus.Target(TutorialTarget.DECK_AUTO), TutorialCondition.DeckReady),
            ),
            replaySteps = listOf(TutorialStep.Narrate(TutorialLine.DECK_AUTO_TOLD, TutorialFocus.Target(TutorialTarget.DECK_AUTO))),
        )
        val machine = TutorialMachine(listOf(deckScene))
        val first = TutorialViewModel(MemoryStore(), machine)
        first.onAppReady()
        assertEquals(TutorialCondition.DeckReady, first.uiState.value.tourGoal)

        val store = MemoryStore(TutorialStage.DONE)
        val replay = TutorialViewModel(store, machine)
        replay.onReplayRequested()
        val ui = replay.uiState.value
        assertTrue(ui.inTour && ui.canSkip && ui.awaitsNarration)
        assertNull(ui.tourGoal)
        replay.onSkip()
        assertFalse(replay.uiState.value.active)
        assertEquals(TutorialStage.DONE, store.stage)
    }

    /** Script réduit des packs : ouverture libre, puis envoi vers l'onglet Combat, puis une scène de partie. */
    private val packScenes = listOf(
        TutorialScene(
            1, TutorialSceneTitle.FIRST_PACKS, TutorialPart.PACKS,
            listOf(TutorialStep.Await(null, TutorialFocus.FreeContent, TutorialCondition.StarterPacksOpened(StarterPacks.COUNT))),
        ),
        TutorialScene(
            2, TutorialSceneTitle.TO_THE_SET, TutorialPart.PACKS,
            listOf(
                TutorialStep.Await(
                    TutorialLine.GO_TO_COMBAT, TutorialFocus.Target(TutorialTarget.COMBAT_TAB), TutorialCondition.TabOpened(ShellTab.COMBAT),
                ),
            ),
        ),
    ) + scenes

    @Test fun packs_barreVerrouillee_ouvertureLibre_puisCombatSeulAccepte() {
        val store = MemoryStore()
        val vm = TutorialViewModel(store, TutorialMachine(packScenes))
        vm.onTabOpened(ShellTab.BOOSTERS)
        vm.onAppReady()
        var ui = vm.uiState.value
        assertTrue(ui.inPacks && ui.wantsStarterPacks && ui.freeContent)
        // Ouverture libre : pas de calque sur l'app, dictaphone muet, barre réservée aux boosters
        assertFalse(ui.coversApp)
        assertNull(ui.line)
        assertEquals(ShellTab.BOOSTERS, ui.lockedTab)
        assertFalse(ui.canSkip)
        assertNull(vm.battle.value)

        vm.onStarterPacksOpened()
        ui = vm.uiState.value
        assertEquals(TutorialLine.GO_TO_COMBAT, ui.line)
        assertTrue(ui.coversApp)
        assertEquals(ShellTab.COMBAT, ui.lockedTab)
        assertEquals(TutorialStage.NOT_STARTED, store.stage)

        vm.onTabOpened(ShellTab.COMBAT)
        ui = vm.uiState.value
        assertTrue(ui.inMatch)
        assertNull(ui.lockedTab)
        assertFalse(ui.wantsStarterPacks)
        assertTrue(vm.battle.value != null)
        assertEquals(TutorialStage.PACKS_DONE, store.stage)
    }

    @Test fun packs_dejaCoupesAuLancementPrecedent_neSontPasRedemandes() {
        val vm = TutorialViewModel(MemoryStore(starterPacksOpened = StarterPacks.COUNT), TutorialMachine(packScenes))
        vm.onAppReady()
        assertEquals(TutorialLine.GO_TO_COMBAT, vm.uiState.value.line)
    }

    @Test fun relance_neRedonneJamaisLesPacks() {
        val vm = TutorialViewModel(MemoryStore(TutorialStage.DONE), TutorialMachine(packScenes))
        vm.onReplayRequested()
        val ui = vm.uiState.value
        assertTrue(ui.inMatch)
        assertFalse(ui.wantsStarterPacks)
    }

    private fun app(page: CineClapPage? = null, ready: Boolean = false, canAutoBuild: Boolean = false) =
        AppSignal(cineClapPage = page, deckReady = ready, canAutoBuild = canAutoBuild)
}
