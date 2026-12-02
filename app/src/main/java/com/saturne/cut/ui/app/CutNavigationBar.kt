package com.saturne.cut.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Onglets de l'app, dans l'ordre de la barre. */
enum class AppTab { BOOSTERS, COLLECTION, DEV_TESTS, COMBAT, PROFILE }

/** Couleurs de la barre de navigation. */
private object NavigationBarColors {
    val Container = Color(0xFF14111D)
    val Content = Color.White
    val AvatarBackground = Color(0xFF3A3150)
}

private val AVATAR_SIZE_DP = 24.dp
private val AVATAR_TEXT_SIZE_SP = 13.sp

/**
 * Barre de navigation principale.
 * @param showDevTab onglet « Tests DEV » visible (selon [com.saturne.cut.domain.account.Access.devTab])
 * @param onCollectionTabPositioned centre de l'onglet Collection, cible des cartes envoyées depuis un pack
 */
@Composable
fun CutNavigationBar(
    currentTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    showDevTab: Boolean,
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
            icon = { Icon(Icons.Default.LocalActivity, contentDescription = "Packs") },
            label = { Text("Boosters") },
        )
        NavigationBarItem(
            selected = currentTab == AppTab.COLLECTION,
            onClick = { onTabSelected(AppTab.COLLECTION) },
            modifier = Modifier.onGloballyPositioned { onCollectionTabPositioned(it.boundsInRoot().center) },
            icon = { Icon(Icons.Default.Collections, contentDescription = "Collection") },
            label = { Text("Collection") },
        )
        if (showDevTab) NavigationBarItem(
            selected = currentTab == AppTab.DEV_TESTS,
            onClick = { onTabSelected(AppTab.DEV_TESTS) },
            icon = { Icon(Icons.Default.Analytics, contentDescription = "Tests") },
            label = { Text("Tests DEV") },
        )
        NavigationBarItem(
            selected = currentTab == AppTab.COMBAT,
            onClick = { onTabSelected(AppTab.COMBAT) },
            icon = { Icon(Icons.Default.MovieFilter, contentDescription = "CinéClap") },
            label = { Text("CinéClap") },
        )
        val profileLabel = profileTabLabel(chrome.session)
        NavigationBarItem(
            selected = currentTab == AppTab.PROFILE,
            onClick = { onTabSelected(AppTab.PROFILE) },
            icon = { ProfileTabIcon(chrome.avatarInitial, profileLabel) },
            label = { Text(profileLabel) },
        )
    }
}

/** En invité, l'onglet invite à se connecter ; sans comptes dans la build, il reste « Profil ». */
private fun profileTabLabel(session: ChromeSession): String = when (session) {
    ChromeSession.GUEST -> "Connexion"
    ChromeSession.SIGNED_IN, ChromeSession.UNAVAILABLE -> "Profil"
}

/** Avatar à l'initiale du pseudo une fois connecté, icône de personne sinon. */
@Composable
private fun ProfileTabIcon(initial: String?, contentDescription: String) {
    if (initial == null) {
        Icon(Icons.Default.Person, contentDescription = contentDescription)
        return
    }
    Box(
        modifier = Modifier
            .size(AVATAR_SIZE_DP)
            .background(NavigationBarColors.AvatarBackground, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, color = LocalContentColor.current, fontSize = AVATAR_TEXT_SIZE_SP, fontWeight = FontWeight.Bold)
    }
}
