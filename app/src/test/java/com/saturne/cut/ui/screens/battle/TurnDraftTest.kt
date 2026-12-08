package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.StatChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnDraftTest {
    private val draft = TurnDraft()
        .withPlacement(PlaceCard(1, 0))
        .withPlacement(PlaceCard(2, 1))
        .copy(choiceFor = 2)

    @Test fun choice_answers_the_pending_card() {
        val answered = draft.withChoice(StatChoice.ATK)
        assertEquals(mapOf(2 to StatChoice.ATK), answered.choices)
        assertNull(answered.choiceFor)
    }

    @Test fun choice_without_pending_card_changes_nothing() {
        val none = TurnDraft()
        assertSame(none, none.withChoice(StatChoice.PV))
    }

    @Test fun removing_a_placement_drops_its_choice() {
        val answered = draft.withChoice(StatChoice.PV)
        val undone = answered.withoutPlacement(2)
        assertEquals(listOf(PlaceCard(1, 0)), undone.placements)
        assertTrue(undone.choices.isEmpty())
    }

    @Test fun removing_the_last_placement_closes_its_pending_choice() {
        val undone = draft.withoutLastPlacement()
        assertEquals(listOf(PlaceCard(1, 0)), undone.placements)
        assertNull(undone.choiceFor)
    }

    @Test fun turn_plan_keeps_only_choices_of_cards_still_placed() {
        val stale = draft.withChoice(StatChoice.ATK).copy(choices = mapOf(2 to StatChoice.ATK, 9 to StatChoice.PV))
        assertEquals(mapOf(2 to StatChoice.ATK), stale.toTurnPlan().choices)
    }

    @Test fun moves_are_undone_one_by_one() {
        val moved = TurnDraft().withMove(MoveCard(5, 2)).withMove(MoveCard(6, 0))
        assertEquals(listOf(MoveCard(5, 2)), moved.withoutLastMove().moves)
        assertEquals(listOf(MoveCard(6, 0)), moved.withoutMove(5).moves)
        assertTrue(TurnDraft().isEmpty)
    }
}
