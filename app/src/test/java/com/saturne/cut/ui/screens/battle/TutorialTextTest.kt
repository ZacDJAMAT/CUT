package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.BattleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Règles PROVISOIRES du tutoriel : tout vient de BattleConfig (regles-combat.md section 4, salles.md). */
class TutorialTextTest {
    @Test fun valeursParDefaut() {
        val t = TutorialText(BattleConfig())
        assertEquals("6 tours", t.turns)
        assertEquals("révélées aux tours 1, 2 et 3", t.revealSentence)
        assertEquals("Votre énergie est égale au numéro du tour.", t.energySentence)
        assertEquals(2, t.roomsToWin)
        assertTrue(t.crownHint.contains("tour 6"))
    }

    @Test fun suitLaConfiguration() {
        val cfg = BattleConfig(turns = 5, roomRevealTurns = intArrayOf(2, 3, 4), energyByTurn = intArrayOf(2, 3, 4, 5, 6), combatStartTurn = 2)
        val t = TutorialText(cfg)
        assertEquals("5 tours", t.turns)
        assertEquals("révélées aux tours 2, 3 et 4", t.revealSentence)
        assertTrue(t.energySentence, t.energySentence.contains("2, 3, 4, 5, 6"))
        assertTrue(t.crownHint.contains("tour 5"))
        assertEquals("Tour 1 : préparation, il n'y a pas de combat.", t.actsSentences[0])
        assertEquals("Tours 2 à 4 : les combats.", t.actsSentences[1])
    }

    // regles-combat.md section 6 : division entière, reste distribué dans l'ordre des sièges.
    @Test fun exempleDeRepartitionVientDuMoteur() {
        assertEquals("7 ATK sur 3 cibles : 3, 2 et 2.", TutorialText(BattleConfig()).atkExample())
        assertEquals("5 ATK sur 2 cibles : 3 et 2.", TutorialText(BattleConfig()).atkExample(5, 2))
    }
}
