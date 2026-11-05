package com.saturne.cut.ui.screens.battle

import androidx.compose.runtime.Stable

/** Actions de l'écran : l'interface ne contient aucune règle, elle transmet des intentions au ViewModel. */
@Stable
class BattleActions(
    val onSelectCard: (String) -> Unit = {},
    val onPlaceInRoom: (Int) -> Unit = {},
    val onDropCard: (String, Int) -> Unit = { _, _ -> },
    val canPlace: (String, Int) -> Boolean = { _, _ -> true },
    val onClearError: () -> Unit = {},
    val onInvalidPlacement: (String, Int) -> Unit = { _, _ -> },
    val refusalShowsFeedback: (String, Int) -> Boolean = { _, _ -> true },
    val onUndoCard: (String) -> Unit = {},
    val onEndTurn: () -> Unit = {},
    val onReplayAdvance: () -> Unit = {},
    val onSkipReplay: () -> Unit = {},
    val onShowDetail: (String) -> Unit = {},
    val onDismissDetail: () -> Unit = {},
    val onDismissRecap: () -> Unit = {},
    val onShowRecap: () -> Unit = {},
    val onDismissEndGame: () -> Unit = {},
    val onShowEndGame: () -> Unit = {},
    val onNewGame: () -> Unit = {},
    val onReplaySameSeed: () -> Unit = {},
    val onSelectPlayerDeck: (String) -> Unit = {},
    val onSelectOpponentDeck: (String) -> Unit = {},
    val onExit: () -> Unit = {},
)

/** Mode du tutoriel : NONE = fermé, INTRO = trois cartes du premier lancement, HELP = aide complète (bouton « ? »). */
enum class TutorialMode { NONE, INTRO, HELP }
