package com.saturne.cut.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.domain.tutorial.AppSignal
import com.saturne.cut.domain.tutorial.CineClapPage
import com.saturne.cut.domain.tutorial.ShellTab
import com.saturne.cut.ui.screens.deck.DeckViewModel
import com.saturne.cut.ui.screens.tutorial.TourHoles
import com.saturne.cut.ui.screens.tutorial.TourShortcut
import com.saturne.cut.ui.screens.tutorial.TutorialHost
import com.saturne.cut.ui.screens.tutorial.TutorialUiState
import com.saturne.cut.ui.screens.tutorial.TutorialViewModel

/**
 * Page de l'onglet CinéClap vue de l'app : celle que le hub affiche ([current], null hors du hub) et celle que le tutoriel
 * demande ([request], effacée dès qu'elle est atteinte : un hub recomposé plus tard ne la rejoue pas).
 */
@Stable
class CineClapPageLink {
    var current: CineClapPage? by mutableStateOf(null)
        private set
    var request: CineClapPage? by mutableStateOf(null)
        private set

    fun onPageChange(page: CineClapPage?) {
        current = page
        if (page != null && page == request) request = null
    }

    /** Demande servie ou interrompue : effacée, sauf si une autre l'a remplacée entre-temps. */
    fun onRequestHandled(page: CineClapPage) {
        if (request == page) request = null
    }

    /** Une page déjà affichée n'est pas demandée : la demande ne serait jamais effacée et resservirait plus tard. */
    fun request(page: CineClapPage) {
        request = if (page == current) null else page
    }
}

/** Onglet de l'app vu du tutoriel, et inversement. */
internal fun AppTab.toShellTab(): ShellTab = when (this) {
    AppTab.BOOSTERS -> ShellTab.BOOSTERS
    AppTab.SHOP -> ShellTab.SHOP
    AppTab.COLLECTION -> ShellTab.COLLECTION
    AppTab.COMBAT -> ShellTab.COMBAT
    AppTab.PROFILE -> ShellTab.PROFILE
}

internal fun ShellTab.toAppTab(): AppTab = when (this) {
    ShellTab.BOOSTERS -> AppTab.BOOSTERS
    ShellTab.SHOP -> AppTab.SHOP
    ShellTab.COLLECTION -> AppTab.COLLECTION
    ShellTab.COMBAT -> AppTab.COMBAT
    ShellTab.PROFILE -> AppTab.PROFILE
}

/**
 * Les parties du tutoriel hors combat autour de l'app (packs de bienvenue, partie 2) : envoie au tutoriel la page CinéClap
 * et l'état du deck (observé, jamais modifié, sauf par le bouton DECK AUTO via « Faites-le pour moi »), joue les raccourcis
 * et ramène à la page Bataille à la fin.
 */
@Composable
internal fun AppTutorialHost(
    tutorial: TutorialViewModel,
    nav: AppNavigationState,
    pages: CineClapPageLink,
    content: @Composable () -> Unit,
) {
    val ui by tutorial.uiState.collectAsState()
    // Le deck n'est lu que pendant la partie 2 : hors tutoriel, rien ne le garde en mémoire de plus
    val autoBuild = if (ui.inTour) tourSignals(tutorial, nav, pages) else null
    val shortcut = if (ui.coversApp) TourHoles.shortcut(ui.tourGoal, canAutoBuild = autoBuild != null) else null
    BattlePageAfterTour(ui, nav, pages)
    TutorialHost(
        ui = ui,
        onNext = tutorial::onNarrationDone,
        onDoForMe = shortcut?.let { { perform(it, tutorial, nav, pages, autoBuild) } },
        onSkip = tutorial::onSkip,
        screenKey = nav.currentTab to pages.current,
        content = content,
    )
}

/** Envoie l'état de l'app au tutoriel ; rend l'action du bouton DECK AUTO quand il est utilisable, null sinon. */
@Composable
private fun tourSignals(tutorial: TutorialViewModel, nav: AppNavigationState, pages: CineClapPageLink): (() -> Unit)? {
    // Même instance que celle de la page Deck (portée de l'activité)
    val deckViewModel: DeckViewModel = viewModel()
    val deck by deckViewModel.uiState.collectAsState()
    val playable by deckViewModel.playable.collectAsState()
    val decks = playable
    // Rien avant le chargement : un deck lu vide ferait croire qu'il manque des cartes
    val signal = if (deck.isLoading || decks == null) null else AppSignal(
        cineClapPage = pages.current.takeIf { nav.currentTab == AppTab.COMBAT },
        deckReady = decks.active?.ready == true,
        canAutoBuild = deck.canAutoBuild,
        autoBuilding = deck.isAutoBuilding,
    )
    LaunchedEffect(signal) { signal?.let(tutorial::onAppSignal) }
    return if (deck.canAutoBuild) deckViewModel::onAutoBuild else null
}

private fun perform(
    shortcut: TourShortcut,
    tutorial: TutorialViewModel,
    nav: AppNavigationState,
    pages: CineClapPageLink,
    autoBuild: (() -> Unit)?,
) {
    when (shortcut) {
        is TourShortcut.OpenTab -> {
            nav.selectTab(shortcut.tab.toAppTab())
            // Comme un toucher sur l'onglet : le menu CinéClap ne s'affiche pas une image avant la partie du tutoriel
            tutorial.onTabOpened(shortcut.tab)
        }
        is TourShortcut.OpenPage -> {
            // La partie 2 se joue dans CinéClap : ce raccourci n'en sort jamais, il y ramène au besoin
            nav.selectTab(AppTab.COMBAT)
            pages.request(shortcut.page)
        }
        TourShortcut.AutoBuild -> autoBuild?.invoke()
    }
}

/** Fin de la partie 2 (terminée ou passée) : retour à la page Bataille de CinéClap. */
@Composable
private fun BattlePageAfterTour(ui: TutorialUiState, nav: AppNavigationState, pages: CineClapPageLink) {
    var wasTour by remember { mutableStateOf(false) }
    LaunchedEffect(ui.active, ui.inTour) {
        if (wasTour && !ui.active) {
            nav.selectTab(AppTab.COMBAT)
            pages.request(CineClapPage.BATTLE)
        }
        wasTour = ui.inTour
    }
}
