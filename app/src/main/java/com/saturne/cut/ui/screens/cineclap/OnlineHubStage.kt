package com.saturne.cut.ui.screens.cineclap

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.ui.screens.battle.BattleScreen
import com.saturne.cut.ui.screens.battle.BattleViewModel
import com.saturne.cut.ui.screens.battle.menu.VersusScreen
import com.saturne.cut.ui.screens.online.LobbyLaunch
import com.saturne.cut.ui.screens.online.OnlineLobbyScreen

/** Clé du ViewModel de combat réservé au jeu en ligne : celui du solo et sa partie préparée n'en voient rien. */
private const val ONLINE_BATTLE_KEY = "online-battle"

/**
 * L'étape « en ligne » du hub CinéClap : le salon, puis « Versus » avec les deux pseudos, puis la partie, sur un
 * ViewModel de combat qui lui est propre. [onExit] ramène au menu (fin du match, salon quitté) ; [onEditDeck] mène à la
 * page Deck.
 *
 * La partie s'affiche tant que ce ViewModel porte un match en ligne : après la mort du processus, il n'en porte plus,
 * et le salon propose de reprendre le match enregistré.
 */
@Composable
internal fun OnlineHubStage(onExit: () -> Unit, onEditDeck: () -> Unit, modifier: Modifier = Modifier, startOnFriends: Boolean = false, startSearching: Boolean = false, onMatchChange: (Boolean) -> Unit = {}) {
    val battleViewModel: BattleViewModel = viewModel(key = ONLINE_BATTLE_KEY)
    val battleState by battleViewModel.uiState.collectAsState()
    val matchShown = battleState.online != null
    val matchChange by rememberUpdatedState(onMatchChange)
    DisposableEffect(matchShown) {
        matchChange(matchShown)
        onDispose { matchChange(false) }
    }
    // « Versus » seulement pour un match neuf : une reprise retourne directement au plateau
    var inVersus by remember { mutableStateOf(false) }
    var versusSettled by remember { mutableStateOf(false) }
    // Une partie a occupé cette étape : le salon ne s'y réaffiche plus. Pendant la sortie, sa recomposition relançait une
    // recherche d'adversaire invisible, qui lançait ensuite des parties sans personne
    val matchPlayed = remember { BooleanArray(1) }
    if (battleState.online != null) matchPlayed[0] = true
    val launch: (LobbyLaunch) -> Unit = { ready ->
        when (ready) {
            is LobbyLaunch.Start -> battleViewModel.startOnline(ready.setup, ready.session)
            is LobbyLaunch.Resume -> battleViewModel.resumeOnline(ready.resume, ready.session)
        }
        inVersus = ready is LobbyLaunch.Start
        // Après une recherche, l'écran de recherche a déjà montré les deux joueurs : « Versus » reprend sans rejouer l'entrée
        versusSettled = ready is LobbyLaunch.Start && ready.afterSearch
    }
    when {
        battleState.online == null && matchPlayed[0] -> Unit
        battleState.online == null -> OnlineLobbyScreen(onLaunch = launch, onExit = onExit, onEditDeck = onEditDeck, modifier = modifier, startOnFriends = startOnFriends, startSearching = startSearching)
        inVersus -> {
            // La partie est engagée : « Retour » attend la fin de l'écran (quelques secondes) plutôt que d'abandonner
            BackHandler {}
            VersusScreen(
                playerName = battleState.playerName,
                opponentName = battleState.opponentName,
                onFinished = { inVersus = false },
                settled = versusSettled,
                modifier = modifier,
            )
        }
        else -> BattleScreen(onExit = onExit, viewModel = battleViewModel)
    }
}
