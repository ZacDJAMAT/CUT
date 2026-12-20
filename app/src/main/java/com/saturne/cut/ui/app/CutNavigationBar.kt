package com.saturne.cut.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.tutorial.TutorialTarget
import com.saturne.cut.ui.screens.tutorial.tutorialTarget

/** Onglets de l'app, dans l'ordre de la barre (fixe : les outils de test sont dans le Profil). */
enum class AppTab { BOOSTERS, SHOP, COLLECTION, COMBAT, PROFILE }

/** Couleurs de la barre de navigation. */
private object NavigationBarColors {
    val Container = Color(0xFF14111D)
    val Content = Color.White
    val AvatarBackground = Color(0xFF3A3150)
}

private val AVATAR_SIZE_DP = 24.dp
private val AVATAR_TEXT_SIZE_SP = 13.sp

/**
 * Barre de navigation principale, à cinq onglets fixes. Chaque icône est accompagnée de son libellé :
 * elle n'a donc pas de description propre (le lecteur d'écran lirait le nom deux fois).
 * @param onCollectionTabPositioned centre de l'onglet Collection, cible des cartes envoyées depuis un pack
 */
@Composable
fun CutNavigationBar(
    currentTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    chrome: AppChromeState,
    onCollectionTabPositioned: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier,
        containerColor = NavigationBarColors.Container,
        contentColor = NavigationBarColors.Content,
    ) {
        NavigationBarItem(
            selected = currentTab == AppTab.BOOSTERS,
            onClick = { onTabSelected(AppTab.BOOSTERS) },
            // Montré par le tutoriel (packs de bienvenue)
            modifier = Modifier.tutorialTarget(TutorialTarget.BOOSTERS_TAB),
            icon = { Icon(Icons.Default.LocalActivity, contentDescription = null) },
            label = { Text(stringResource(R.string.tab_boosters)) },
        )
        NavigationBarItem(
            selected = currentTab == AppTab.SHOP,
            onClick = { onTabSelected(AppTab.SHOP) },
            icon = { Icon(Icons.Default.Storefront, contentDescription = null) },
            label = { Text(stringResource(R.string.tab_shop)) },
        )
        NavigationBarItem(
            selected = currentTab == AppTab.COLLECTION,
            onClick = { onTabSelected(AppTab.COLLECTION) },
            modifier = Modifier.onGloballyPositioned { onCollectionTabPositioned(it.boundsInRoot().center) },
            icon = { Icon(Icons.Default.Collections, contentDescription = null) },
            label = { Text(stringResource(R.string.tab_collection)) },
        )
        NavigationBarItem(
            selected = currentTab == AppTab.COMBAT,
            onClick = { onTabSelected(AppTab.COMBAT) },
            modifier = Modifier.tutorialTarget(TutorialTarget.COMBAT_TAB),
            icon = { Icon(Icons.Default.MovieFilter, contentDescription = null) },
            label = { Text(stringResource(R.string.tab_combat)) },
        )
        // Toujours « Profil », même en invité : l'onglet garde le même nom quelle que soit la session
        NavigationBarItem(
            selected = currentTab == AppTab.PROFILE,
            onClick = { onTabSelected(AppTab.PROFILE) },
            icon = { ProfileTabIcon(chrome.avatarInitial) },
            label = { Text(stringResource(R.string.tab_profile)) },
        )
    }
}

/** Avatar à l'initiale du pseudo une fois connecté, icône de personne sinon ; décoratif, le libellé suffit. */
@Composable
private fun ProfileTabIcon(initial: String?) {
    if (initial == null) {
        Icon(Icons.Default.Person, contentDescription = null)
        return
    }
    Box(
        modifier = Modifier
            .size(AVATAR_SIZE_DP)
            .background(NavigationBarColors.AvatarBackground, CircleShape)
            // Décoratif : l'initiale n'est jamais lue par TalkBack, que le libellé soit affiché ou non
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, color = LocalContentColor.current, fontSize = AVATAR_TEXT_SIZE_SP, fontWeight = FontWeight.Bold)
    }
}
