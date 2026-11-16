package com.saturne.cut.ui.components

import androidx.compose.runtime.Immutable
import com.saturne.cut.domain.model.LegendaryInfoItem

/**
 * État d'affichage d'une carte légendaire pendant sa révélation. Sans état (valeur par défaut),
 * la carte est entièrement vide : ni image, ni texte.
 */
@Immutable
data class LegendaryRevealState(
    /** Informations déjà posées sur la carte (la première est toujours le type). */
    val revealedItems: List<LegendaryInfoItem> = emptyList(),
    /** Toutes les infos, portées par une image sur deux de la pellicule qui défile. */
    val frames: List<LegendaryInfoItem> = emptyList(),
    /** Vrai une fois la révélation terminée : affiche l'affiche, le titre et la rareté. */
    val finished: Boolean = false,
    /** Faux pour les cartes encore dans la pile : on évite d'y lancer un lecteur vidéo. */
    val playVideo: Boolean = true,
    /** Compteur incrémenté à chaque « impact » d'info (une info arrive au milieu) : déclenche vibration et effets. */
    val impact: Int = 0,
    /** Compteur incrémenté quand le texte d'une info apparaît en haut de l'écran : déclenche les confettis. */
    val confetti: Int = 0,
)
