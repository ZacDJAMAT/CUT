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
 * la position de l'onglet Collection, le plein écran de l'ouverture de pack et l'envoi de ses cartes
 * sont recalculés par les écrans eux-mêmes, ils ne sont donc pas sauvegardés.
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

    /**
     * Cartes d'un pack en vol vers l'onglet Collection : la barre de navigation ignore les touchers, sinon changer
     * d'onglet interromprait l'envoi et ferait réapparaître le bilan au retour.
     */
    var packCardsInFlight: Boolean by mutableStateOf(false)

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
 * Onglets dont la coque de l'app consomme l'inset du bas, déjà occupé par la barre de navigation : leurs pages ne le
 * comptent pas une seconde fois. Collection et Profil posent leur propre coque (`CutTabScaffold`) ; Boosters garde sa
 * marge de barre système, qui tombe ainsi à zéro sous la barre de navigation et reprend l'inset complet en plein écran
 * (la coque ne consomme alors plus rien). La Boutique fait de même : son ouverture de pack est celle des Boosters.
 * Combat gère ses insets lui-même et ne reçoit rien de plus.
 */
fun tabOwnsShellInsets(tab: AppTab): Boolean = when (tab) {
    AppTab.BOOSTERS, AppTab.SHOP, AppTab.COLLECTION, AppTab.PROFILE -> true
    AppTab.COMBAT -> false
}
