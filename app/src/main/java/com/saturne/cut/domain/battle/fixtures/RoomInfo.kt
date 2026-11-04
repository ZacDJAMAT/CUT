package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomValues

/**
 * Présentation d'une salle pour un joueur novice : nom de cinéma, effet en une phrase, repère visuel.
 * CineClap/02-regles/salles.md. Les chiffres du texte viennent de [RoomValues] ([PROVISOIRE]) pour ne pas diverger du moteur.
 */
data class RoomInfo(
    val effect: RoomEffect,
    /** Nom d'affichage de la salle. */
    val cinemaName: String,
    /** Effet court en français, à afficher tel quel. */
    val effectText: String,
    /** Émoji de repère rapide. */
    val emoji: String,
    /** Effet en 2 ou 3 mots pour la tuile de salle (le détail reste dans [effectText]). */
    val shortText: String = "",
) {
    companion object {
        /** Effets de salle implémentés, dans l'ordre d'affichage (NEUTRAL en dernier : salle sans effet). */
        val IMPLEMENTED: List<RoomEffect> = listOf(
            RoomEffect.IMAX, RoomEffect.ART_HOUSE, RoomEffect.DRIVE_IN, RoomEffect.ARMORED,
            RoomEffect.OPEN_CASTING, RoomEffect.SILENT_FILM, RoomEffect.NEUTRAL,
        )

        fun of(effect: RoomEffect, values: RoomValues = RoomValues()): RoomInfo = when (effect) {
            RoomEffect.NEUTRAL -> RoomInfo(effect, "Salle standard", "Aucun effet particulier.", "🎞️", "Aucun effet")
            RoomEffect.IMAX -> RoomInfo(
                effect, "IMAX", "IMAX : +${values.imaxAtkBonus} ATK à tous les films et séries posés ici.", "🎥", "+${values.imaxAtkBonus} ATK",
            )
            RoomEffect.ART_HOUSE -> RoomInfo(
                effect, "Art et Essai",
                "Art et Essai : +${values.artHousePvBonus} PV aux films et séries communs et rares posés ici.", "🎨", "+${values.artHousePvBonus} PV",
            )
            RoomEffect.DRIVE_IN -> RoomInfo(
                effect, "Drive-in", "Drive-in : aucun combat dans cette salle.", "🚗", "Pas de combat",
            )
            RoomEffect.ARMORED -> RoomInfo(
                effect, "Salle Blindée",
                "Salle Blindée : une carte perd au plus ${values.armoredMaxLossPerTurn} PV par tour ici.", "🛡️", "Max −${values.armoredMaxLossPerTurn} PV/tour",
            )
            RoomEffect.OPEN_CASTING -> RoomInfo(
                effect, "Casting Ouvert",
                "Casting Ouvert : les bonus des acteurs et réalisateurs posés ici sont plus forts (multiplicateur +${values.openCastingMultiplierBonus}, ×3 maximum).", "🎭", "Bonus personnes +${values.openCastingMultiplierBonus}",
            )
            RoomEffect.SILENT_FILM -> RoomInfo(
                effect, "Film Muet", "Film Muet : les bonus des acteurs et réalisateurs sont désactivés ici.", "🔇", "Bonus personnes coupés",
            )
        }

        /** Tour où la salle d'index [roomIndex] (0, 1, 2) est révélée : 1, 2, 3 avec la configuration par défaut. */
        fun revealTurn(roomIndex: Int, config: BattleConfig = BattleConfig()): Int = config.roomRevealTurns[roomIndex]
    }
}
