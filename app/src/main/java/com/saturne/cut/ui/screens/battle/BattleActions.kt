package com.saturne.cut.ui.screens.battle

import androidx.compose.runtime.Stable
import com.saturne.cut.domain.battle.model.StatChoice

/** Actions de l'écran : l'interface ne contient aucune règle, elle transmet des intentions au ViewModel. */
@Stable
class BattleActions(
    val onSelectCard: (String) -> Unit = {},
    val onPlaceInRoom: (Int) -> Unit = {},
    /** Carte, salle, et carte flop visée (Doublure) ou null. */
    val onDropCard: (String, Int, String?) -> Unit = { _, _, _ -> },
    val canPlace: (String, Int, String?) -> Boolean = { _, _, _ -> true },
    val onClearError: () -> Unit = {},
    val onUndoCard: (String) -> Unit = {},
    val onEndTurn: () -> Unit = {},
    /** « ACTION ! » touché par le joueur, avant [onEndTurn]. */
    val onActionPressed: () -> Unit = {},
    val onCombatAdvance: () -> Unit = {},
    val onTurnAnnounced: () -> Unit = {},
    val onTurnClockStarted: () -> Unit = {},
    val onShowDetail: (String) -> Unit = {},
    val onDismissDetail: () -> Unit = {},
    val onDismissEndGame: () -> Unit = {},
    val onShowEndGame: () -> Unit = {},
    val onNewGame: () -> Unit = {},
    val onChooseStat: (StatChoice) -> Unit = {},
    val onExit: () -> Unit = {},
    val onChooseRushes: (String) -> Unit = {},
    val onRoomTestStep: (Int) -> Unit = {},
    /** Partie en ligne : abandonner pour inactivité, réessayer l'échange réseau en échec. */
    val onIdleForfeit: () -> Unit = {},
    /** Le chrono d'un tour en ligne s'ouvre : l'inactivité est jugée (par le ViewModel, qui garde le compteur). */
    val onIdleClockOpened: (Int) -> Unit = {},
    val onRetryOnline: () -> Unit = {},
    /** Abandon confirmé d'un match en ligne : l'écran de défaite s'ouvre (solo : [onExit]). */
    val onAbandon: () -> Unit = {},
    /** Clap! d'un match en ligne misé : ajoute 50 à la mise de chaque joueur. */
    val onClap: () -> Unit = {},
)
