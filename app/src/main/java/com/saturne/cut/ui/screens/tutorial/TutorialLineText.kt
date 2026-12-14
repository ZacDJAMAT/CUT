package com.saturne.cut.ui.screens.tutorial

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.tutorial.TutorialLine
import com.saturne.cut.domain.tutorial.TutorialLine as L
import com.saturne.cut.domain.tutorial.TutorialMatch
import com.saturne.cut.domain.tutorial.TutorialSceneTitle
import com.saturne.cut.domain.tutorial.TutorialSceneTitle as T
import java.util.Locale

/**
 * Texte d'une réplique. Les effets des salles sont lus sur le plateau ([roomEffects], index de salle) et les chiffres sur
 * les réglages du moteur, du deck et des boosters : le tutoriel ne peut pas contredire ce que le joueur voit.
 */
@Composable
fun tutorialLineText(line: TutorialLine, roomEffects: List<String>): String {
    val config = TutorialMatch.config
    // L'effet suit un point dans la réplique : sa première lettre passe en majuscule (« les dégâts… » → « Les dégâts… »)
    fun room(index: Int) = roomEffects.getOrNull(index).orEmpty().replaceFirstChar { it.titlecase(Locale.FRENCH) }
    return when (line) {
        L.ROOM_IMAX -> stringResource(R.string.tuto_room_imax, room(TutorialMatch.ROOM_IMAX))
        L.ROOM_RETROSPECTIVE -> stringResource(R.string.tuto_room_retrospective, room(TutorialMatch.ROOM_RETROSPECTIVE))
        L.ROOM_BIG_SCREEN -> stringResource(R.string.tuto_room_big_screen, room(TutorialMatch.ROOM_BIG_SCREEN))
        L.ROOMS_SEATS -> stringResource(R.string.tuto_rooms_seats, config.seatsPerSide)
        L.ENERGY -> stringResource(R.string.tuto_energy, config.energyAt(1), config.energyAt(config.turns))
        L.HAND_COST_DRAW -> stringResource(R.string.tuto_hand_cost_draw, config.startingHandSize)
        L.RECETTE_DU_JOUR -> stringResource(R.string.tuto_recette_du_jour, MythicValues.RECETTE_ENERGY, MythicValues.RECETTE_ALLY_PV)
        L.ENERGY_BONUS -> {
            val day = config.energyAt(config.combatStartTurn)
            stringResource(R.string.tuto_energy_bonus, day, MythicValues.RECETTE_ENERGY, day + MythicValues.RECETTE_ENERGY)
        }
        L.SAGA_BONUS -> stringResource(R.string.tuto_saga_bonus, config.sagaValues.maxPartners)
        L.ACTOR_FULL_ROOM -> stringResource(R.string.tuto_actor_full_room, config.seatsPerSide)
        L.LAST_DAY -> stringResource(R.string.tuto_last_day, config.maxPersonMultiplier)
        L.WELCOME_APP -> stringResource(R.string.tuto_welcome_app, StarterPacks.COUNT)
        L.GO_TO_BOOSTERS -> stringResource(R.string.tuto_go_to_boosters)
        L.TAP_THE_PACK -> stringResource(R.string.tuto_tap_the_pack)
        L.PACKS_DONE -> stringResource(R.string.tuto_packs_done)
        L.GO_TO_COMBAT -> stringResource(R.string.tuto_go_to_combat)
        L.WELCOME -> stringResource(R.string.tuto_welcome)
        L.GOAL -> stringResource(R.string.tuto_goal)
        L.ACT_ONE -> stringResource(R.string.tuto_act_one)
        L.ACT_TWO -> stringResource(R.string.tuto_act_two)
        L.ACT_THREE -> stringResource(R.string.tuto_act_three)
        L.PLACE_BATMAN_ROBIN -> stringResource(R.string.tuto_place_batman_robin)
        L.END_TURN_SECRET -> stringResource(R.string.tuto_end_turn_secret)
        L.REVEAL_NO_COMBAT -> stringResource(R.string.tuto_reveal_no_combat)
        L.MYTHIC_RARITY -> stringResource(R.string.tuto_mythic_rarity)
        L.PLACE_LUMIERE_HIDDEN_ROOM -> stringResource(R.string.tuto_place_lumiere)
        L.END_TURN_DAY_TWO -> stringResource(R.string.tuto_end_turn_day_two)
        L.MYTHIC_TOUCH -> stringResource(R.string.tuto_mythic_touch)
        L.PLACE_BATMAN_FOREVER -> stringResource(R.string.tuto_place_batman_forever)
        L.PLACE_SCHUMACHER -> stringResource(R.string.tuto_place_schumacher)
        L.CASTING_BONUS -> stringResource(R.string.tuto_casting_bonus)
        L.CASTING_LINK -> stringResource(R.string.tuto_casting_link)
        L.PLACE_INDEPENDENCE_DAY -> stringResource(R.string.tuto_place_independence_day)
        L.END_TURN_FIGHT -> stringResource(R.string.tuto_end_turn_fight)
        L.COMBAT_ROOM_BY_ROOM -> stringResource(R.string.tuto_combat_room_by_room)
        L.COMBAT_DAMAGE_SPLIT -> stringResource(R.string.tuto_combat_damage_split)
        L.FLOP_KEEPS_SEAT -> stringResource(R.string.tuto_flop_keeps_seat)
        L.PLACE_CLOONEY -> stringResource(R.string.tuto_place_clooney)
        L.END_TURN_DAY_FOUR -> stringResource(R.string.tuto_end_turn_day_four)
        L.PLACE_EMMERICH -> stringResource(R.string.tuto_place_emmerich)
        L.PLACE_RESURGENCE -> stringResource(R.string.tuto_place_resurgence)
        L.RETROSPECTIVE_SAGA -> stringResource(R.string.tuto_retrospective_saga)
        L.END_TURN_DAY_FIVE -> stringResource(R.string.tuto_end_turn_day_five)
        L.PLACE_CASINO -> stringResource(R.string.tuto_place_casino)
        L.END_TURN_LAST -> stringResource(R.string.tuto_end_turn_last)
        L.CAPTURE -> stringResource(R.string.tuto_capture)
        L.TIEBREAK -> stringResource(R.string.tuto_tiebreak)
        L.TOUR_OPEN_DECK -> stringResource(R.string.tuto_tour_open_deck)
        L.DECK_SLOTS -> stringResource(
            R.string.tuto_deck_slots, DeckStructure.SIZE, DeckStructure.FILM_MAX_COSTS.size, DeckStructure.PERSON_MAX_COSTS.size,
        )
        L.DECK_COST_CAP -> stringResource(R.string.tuto_deck_cost_cap)
        L.DECK_ONE_MYTHIC -> stringResource(R.string.tuto_deck_one_mythic)
        L.DECK_AUTO -> stringResource(R.string.tuto_deck_auto)
        L.DECK_AUTO_TOLD -> stringResource(R.string.tuto_deck_auto_told)
        L.DECK_EDIT -> stringResource(R.string.tuto_deck_edit)
        L.DECK_MISSING_CARDS -> stringResource(R.string.tuto_deck_missing_cards, BoosterGachaEngine.CARDS_PER_PACK)
        L.FINALE -> stringResource(R.string.tuto_finale)
        L.FINALE_REPLAY -> stringResource(R.string.tuto_finale_replay)
    }
}

@StringRes
fun sceneTitleRes(title: TutorialSceneTitle): Int = when (title) {
    T.OPENING -> R.string.tuto_scene_opening
    T.FIRST_PACKS -> R.string.tuto_scene_first_packs
    T.TO_THE_SET -> R.string.tuto_scene_to_the_set
    T.ROLLING -> R.string.tuto_scene_rolling
    T.ROOMS -> R.string.tuto_scene_rooms
    T.ACTS -> R.string.tuto_scene_acts
    T.ENERGY -> R.string.tuto_scene_energy
    T.FIRST_TAKE -> R.string.tuto_scene_first_take
    T.REVEAL -> R.string.tuto_scene_reveal
    T.MYTHIC -> R.string.tuto_scene_mythic
    T.PROJECTION -> R.string.tuto_scene_projection
    T.ACT_TWO -> R.string.tuto_scene_act_two
    T.SAGA -> R.string.tuto_scene_saga
    T.CASTING -> R.string.tuto_scene_casting
    T.COMBAT -> R.string.tuto_scene_combat
    T.DAY_FOUR -> R.string.tuto_scene_day_four
    T.DAY_FIVE -> R.string.tuto_scene_day_five
    T.LAST_DAY -> R.string.tuto_scene_last_day
    T.CUT -> R.string.tuto_scene_cut
    T.SCOUTING_DECK -> R.string.tuto_scene_scouting_deck
    T.DECK_CASTING -> R.string.tuto_scene_deck_casting
    T.WRAP -> R.string.tuto_scene_wrap
}
