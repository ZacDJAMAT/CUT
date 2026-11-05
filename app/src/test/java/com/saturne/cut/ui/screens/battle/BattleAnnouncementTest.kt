package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.ui.components.battle.TurnAct
import org.junit.Assert.assertEquals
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
        assertEquals(
            listOf(BattleAnnouncement.Act("ACTE II", "COMBAT"), BattleAnnouncement.Turn(3, 6)),
            turnAnnouncements(actStart = true, act = TurnAct.COMBAT, turn = 3, maxTurns = 6),
        )
    }

    @Test
    fun turnWithoutActShowsOnlyTicket() {
        assertEquals(
            listOf(BattleAnnouncement.Turn(4, 6)),
            turnAnnouncements(actStart = false, act = TurnAct.COMBAT, turn = 4, maxTurns = 6),
        )
    }

    @Test
    fun turnsInsideAnActAreNotActStarts() {
        val config = BattleConfig()
        assertEquals(false, startsAct(2, config))
        assertEquals(false, startsAct(4, config))
        assertEquals(false, startsAct(5, config))
    }
}
