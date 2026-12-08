package com.saturne.cut.domain.tutorial

import com.saturne.cut.domain.battle.model.PlaceCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le script des scènes colle à la partie scriptée ([TutorialMatch.placements]) jour par jour. */
class TutorialScriptTest {
    private val scenes = TutorialScript.scenes

    @Test fun dixNeufScenes_numeroteesDansLOrdre_partie1PuisPartie2() {
        assertEquals((1..19).toList(), scenes.map { it.number })
        assertEquals(16, scenes.count { it.part == TutorialPart.MATCH })
        assertTrue(scenes.takeWhile { it.part == TutorialPart.MATCH }.size == 16)
        assertEquals(TutorialSceneTitle.entries.size, scenes.map { it.title }.toSet().size)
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
        // L'explication de l'échange de cartes (scène 18) est partagée entre premier lancement et relance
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
