package com.saturne.cut.domain.tutorial

import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.gacha.StarterPacks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le script des scènes colle à la partie scriptée ([TutorialMatch.placements]) jour par jour. */
class TutorialScriptTest {
    private val scenes = TutorialScript.scenes

    @Test fun vingtDeuxScenes_numeroteesDansLOrdre_packsPuisPartie1PuisPartie2() {
        assertEquals((1..22).toList(), scenes.map { it.number })
        assertEquals(List(3) { TutorialPart.PACKS } + List(16) { TutorialPart.MATCH } + List(3) { TutorialPart.TOUR }, scenes.map { it.part })
        assertEquals(TutorialSceneTitle.entries.size, scenes.map { it.title }.toSet().size)
    }

    @Test fun lesPacks_resteMuetsPendantLOuverture_etEnvoientAuCombat() {
        val packs = scenes.filter { it.part == TutorialPart.PACKS }.flatMap { it.steps }
        // Aucune réplique pendant l'ouverture libre des packs
        val free = packs.single { it.focus == TutorialFocus.FreeContent }
        assertEquals(null, free.line)
        assertEquals(TutorialCondition.StarterPacksOpened(StarterPacks.COUNT), (free as TutorialStep.Await).condition)
        // La dernière étape envoie à l'onglet Combat : c'est là que la partie 1 commence
        assertEquals(TutorialCondition.TabOpened(ShellTab.COMBAT), (packs.last() as TutorialStep.Await).condition)
        assertTrue(packs.none { it is TutorialStep.Do || it is TutorialStep.HoldFrame })
    }

    @Test fun lesPosesDuScript_sontCellesDeLaPartie_jourParJour() {
        var day = 1
        val byDay = List(TutorialMatch.config.turns) { ArrayList<PlaceCard>() }
        for (step in scenes.filter { it.part == TutorialPart.MATCH }.flatMap { it.steps }) {
            when (step) {
                is TutorialStep.Do -> when (val a = step.expected) {
                    is TutorialAction.Place -> {
                        byDay[day - 1] += PlaceCard(a.cardIndex, a.roomIndex)
                        assertEquals(TutorialFocus.Placement(a.cardIndex, a.roomIndex), step.focus)
                    }
                    TutorialAction.EndTurn -> day++
                    else -> error("action inattendue : $a")
                }
                is TutorialStep.Await -> (step.condition as? TutorialCondition.DayOpen)?.let { assertEquals(day, it.day) }
                is TutorialStep.HoldFrame -> assertEquals("pause sur le déroulé du jour qui vient de finir", day - 1, step.day)
                is TutorialStep.Narrate -> Unit
            }
        }
        assertEquals(TutorialMatch.config.turns + 1, day)
        assertEquals(TutorialMatch.placements, byDay)
    }

    @Test fun chaqueReplique_nEstDiteQuUneFois() {
        val lines = scenes.flatMap { s -> s.steps + s.replaySteps.orEmpty() }.mapNotNull { it.line }
        // L'explication de l'échange de cartes (scène 21) est partagée entre premier lancement et relance
        val shared = setOf(TutorialLine.DECK_EDIT)
        assertEquals(lines.filterNot { it in shared }.size, lines.filterNot { it in shared }.toSet().size)
        // Ces deux répliques ne sont dans aucune scène : la machine les substitue selon l'état du deck
        assertEquals(TutorialLine.entries.toSet() - TutorialLine.FINALE_REPLAY - TutorialLine.DECK_MISSING_CARDS, lines.toSet())
    }

    @Test fun laPartie2_resteDansCineClap_surLaPageDeck() {
        val tour = scenes.filter { it.part == TutorialPart.TOUR }.flatMap { it.steps + it.replaySteps.orEmpty() }
        val goals = tour.filterIsInstance<TutorialStep.Await>().map { it.condition }
        // Seule page demandée : DECK ; aucune étape n'attend autre chose que cette page ou le deck prêt
        assertEquals(setOf(TutorialCondition.PageOpened(CineClapPage.DECK), TutorialCondition.DeckReady), goals.toSet())
        val targets = tour.mapNotNull { (it.focus as? TutorialFocus.Target)?.target }.toSet()
        assertEquals(setOf(TutorialTarget.CINECLAP_DECK_TAB, TutorialTarget.DECK_SLOTS, TutorialTarget.DECK_AUTO), targets)
    }
}
