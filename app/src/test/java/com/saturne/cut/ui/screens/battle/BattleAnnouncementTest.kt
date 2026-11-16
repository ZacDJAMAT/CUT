package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.ui.components.battle.TurnAct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quels tours ouvrent un acte (bobine qui brûle) et quels tours ne sont qu'un ticket. */
class BattleAnnouncementTest {
    private fun actStarts(config: BattleConfig): List<Int> =
        (1..config.turns).filter { startsAct(it, config) }

    @Test
    fun defaultConfigOpensActsOneTwoThreeAndLastDay() {
        // Acte I au tour 1, acte II au tour combatStartTurn (3), dernier jour (acte III) au tour 6
        assertEquals(listOf(1, 3, 6), actStarts(BattleConfig()))
    }

    @Test
    fun actTwoFollowsCombatStartTurn() {
        assertEquals(listOf(1, 2, 6), actStarts(BattleConfig(combatStartTurn = 2)))
    }

    @Test
    fun actStartShowsActThenTicketInOrder() {
        val announcements = turnAnnouncements(actStart = true, act = TurnAct.COMBAT, turn = 3, maxTurns = 6)
        assertEquals(2, announcements.size)
        assertEquals("ACTE II", (announcements[0] as BattleAnnouncement.Act).numeral)
        assertEquals(BattleAnnouncement.Turn(3, 6), announcements[1])
    }

    @Test
    fun turnWithoutActShowsOnlyTicket() {
        assertEquals(
            listOf(BattleAnnouncement.Turn(4, 6)),
            turnAnnouncements(actStart = false, act = TurnAct.COMBAT, turn = 4, maxTurns = 6),
        )
    }

    @Test
    fun everyActNamesItselfAndSaysWhatChanges() {
        for (act in TurnAct.entries) {
            val announcement = turnAnnouncements(actStart = true, act = act, turn = 1, maxTurns = 6)[0] as BattleAnnouncement.Act
            assertTrue("$act : numéro vide", announcement.numeral.isNotBlank())
            assertTrue("$act : titre vide", announcement.title.isNotBlank())
            assertTrue("$act : règle vide", announcement.tagline.isNotBlank())
        }
    }

    @Test
    fun turnsInsideAnActAreNotActStarts() {
        val config = BattleConfig()
        assertEquals(false, startsAct(2, config))
        assertEquals(false, startsAct(4, config))
        assertEquals(false, startsAct(5, config))
    }
}
