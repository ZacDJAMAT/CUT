package com.saturne.cut.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

/**
 * Navigation entre les onglets de l'app, sans bibliothèque de navigation.
 *
 * L'onglet courant et la partie en cours survivent à la rotation et à la mort du processus ;
 * la position de l'onglet Collection et le plein écran de l'ouverture de pack sont recalculés
 * par les écrans eux-mêmes, ils ne sont donc pas sauvegardés.
 */
@Stable
class AppNavigationState internal constructor(
    currentTabState: MutableState<AppTab>,
    inBattleState: MutableState<Boolean>,
) {
    /** Onglet affiché ; modifié par [selectTab]. */
    var currentTab: AppTab by currentTabState
        private set

    /** Onglet Combat : menu (false) ou partie en cours (true). */
    var inBattle: Boolean by inBattleState

    /** Centre de l'onglet Collection : les cartes d'un pack ouvert s'y envolent. */
    var collectionTabCenter: Offset? by mutableStateOf(null)

    /** Ouverture de pack (révélation et bilan) : la barre de navigation est retirée, l'écran prend toute la hauteur. */
    var packOpeningFullScreen: Boolean by mutableStateOf(false)

    /** Partie de combat affichée : la barre de navigation est masquée. */
    val inGame: Boolean
        get() = currentTab == AppTab.COMBAT && inBattle

    fun selectTab(tab: AppTab) {
        currentTab = tab
    }
}

/** État de navigation de l'app, conservé à la rotation et à la recréation du processus. */
@Composable
fun rememberAppNavigationState(): AppNavigationState {
    val currentTabState = rememberSaveable { mutableStateOf(AppTab.BOOSTERS) }
    val inBattleState = rememberSaveable { mutableStateOf(false) }
    return remember(currentTabState, inBattleState) { AppNavigationState(currentTabState, inBattleState) }
}

/** Onglet vers lequel « Retour » ramène depuis la racine des autres onglets. */
val ROOT_BACK_TARGET: AppTab = AppTab.BOOSTERS

/**
 * « Retour » à la racine ramène aux boosters depuis les autres onglets ; sur les boosters, il laisse
 * Android fermer l'app. Pendant une partie, c'est l'écran de combat qui gère le retour.
 */
fun rootBackEnabled(tab: AppTab, inGame: Boolean): Boolean = tab != ROOT_BACK_TARGET && !inGame

/**
 * Onglets dont les pages posent leur propre coque (`CutTabScaffold`) : la coque de l'app leur consomme l'inset du bas,
 * déjà occupé par la barre de navigation. Boosters et Combat gèrent leurs insets eux-mêmes et ne reçoivent rien de plus.
 */
fun tabOwnsShellInsets(tab: AppTab): Boolean = tab == AppTab.COLLECTION || tab == AppTab.PROFILE
