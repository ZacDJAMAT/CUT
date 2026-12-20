package com.saturne.cut.ui.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.tutorial.TutorialTarget
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.screens.tutorial.tutorialTarget

/** Onglets de l'app, dans l'ordre de la barre (fixe : les outils de test sont dans le Profil). */
enum class AppTab { BOOSTERS, SHOP, COLLECTION, COMBAT, PROFILE }

/** Couleurs de la barre de navigation : fond sombre, onglet actif en or, les autres en gris-mauve. */
private object NavigationBarColors {
    val Container = Color(0xFF0D0D14)
    val Tile = Color(0xFF14131C)
    val TileBorder = Color(0xFF272634)
    val Inactive = Color(0xFF8E8BA3)
    val Active = BattleColors.Gold
    val AvatarBackground = Color(0xFF3A3150)
}

// Cinq onglets sur 360 dp : tuile et libellé assez étroits pour que « COLLECTION » tienne dans sa part de largeur
private val TILE_WIDTH = 58.dp
private val TILE_HEIGHT = 38.dp
private val TILE_SHAPE = RoundedCornerShape(12.dp)
private val ICON_SIZE = 22.dp
private val LABEL_SIZE_SP = 10.sp
private val LABEL_SPACING_SP = 0.5.sp
private val AVATAR_SIZE_DP = 24.dp
private val AVATAR_TEXT_SIZE_SP = 13.sp

/**
 * Barre de navigation principale, à cinq onglets fixes : une tuile par onglet (icône) et son libellé en capitales dessous ;
 * l'onglet actif passe en or, bordure lumineuse comprise. Chaque onglet est annoncé comme tel (rôle, sélection) avec son libellé :
 * l'icône n'a donc pas de description propre (le lecteur d'écran lirait le nom deux fois).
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
    Column(modifier.fillMaxWidth().background(NavigationBarColors.Container)) {
        // Filet doré en haut, qui s'efface vers les bords
        Box(
            Modifier.fillMaxWidth().height(1.5.dp).background(
                Brush.horizontalGradient(listOf(Color.Transparent, NavigationBarColors.Active, NavigationBarColors.Active, Color.Transparent)),
            ),
        )
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 10.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            NavigationItem(
                selected = currentTab == AppTab.BOOSTERS, onClick = { onTabSelected(AppTab.BOOSTERS) },
                label = stringResource(R.string.tab_boosters),
                // Montré par le tutoriel (packs de bienvenue)
                modifier = Modifier.weight(1f).tutorialTarget(TutorialTarget.BOOSTERS_TAB),
            ) { tint -> TabIcon(Icons.Default.ConfirmationNumber, tint) }
            NavigationItem(
                selected = currentTab == AppTab.SHOP, onClick = { onTabSelected(AppTab.SHOP) },
                label = stringResource(R.string.tab_shop),
                modifier = Modifier.weight(1f),
            ) { tint -> TabIcon(Icons.Default.Storefront, tint) }
            NavigationItem(
                selected = currentTab == AppTab.COLLECTION, onClick = { onTabSelected(AppTab.COLLECTION) },
                label = stringResource(R.string.tab_collection),
                modifier = Modifier.weight(1f).onGloballyPositioned { onCollectionTabPositioned(it.boundsInRoot().center) },
            ) { tint -> TabIcon(Icons.Default.Collections, tint) }
            NavigationItem(
                selected = currentTab == AppTab.COMBAT, onClick = { onTabSelected(AppTab.COMBAT) },
                label = stringResource(R.string.tab_combat),
                modifier = Modifier.weight(1f).tutorialTarget(TutorialTarget.COMBAT_TAB),
            ) { tint -> TabIcon(Icons.Default.Movie, tint) }
            // Toujours « Profil », même en invité : l'onglet garde le même nom quelle que soit la session
            NavigationItem(
                selected = currentTab == AppTab.PROFILE, onClick = { onTabSelected(AppTab.PROFILE) },
                label = stringResource(R.string.tab_profile),
                modifier = Modifier.weight(1f),
            ) { tint -> ProfileTabIcon(chrome.avatarInitial, tint) }
        }
    }
}

/** Un onglet : la tuile (bordure et lueur dorées quand il est actif) et son libellé ; [icon] reçoit la couleur du moment. */
@Composable
private fun NavigationItem(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    icon: @Composable (tint: Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.92f else 1f, label = "appui")
    val tint by animateColorAsState(if (selected) NavigationBarColors.Active else NavigationBarColors.Inactive, tween(200), label = "teinte")
    val border by animateColorAsState(if (selected) NavigationBarColors.Active else NavigationBarColors.TileBorder, tween(200), label = "bordure")
    val glow by animateFloatAsState(if (selected) 14f else 0f, tween(200), label = "lueur")
    Column(
        modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer { scaleX = press; scaleY = press }
            .selectable(selected, interaction, indication = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(TILE_WIDTH, TILE_HEIGHT)
                .shadow(glow.dp, TILE_SHAPE, ambientColor = NavigationBarColors.Active, spotColor = NavigationBarColors.Active)
                .background(if (selected) NavigationBarColors.Container else NavigationBarColors.Tile, TILE_SHAPE)
                .border(if (selected) 2.dp else 1.dp, border, TILE_SHAPE),
            contentAlignment = Alignment.Center,
        ) { icon(tint) }
        Text(
            label.uppercase(), color = tint, fontSize = LABEL_SIZE_SP, fontWeight = FontWeight.Black, letterSpacing = LABEL_SPACING_SP,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun TabIcon(icon: ImageVector, tint: Color) = Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(ICON_SIZE))

/** Avatar à l'initiale du pseudo une fois connecté, icône de personne sinon ; décoratif, le libellé suffit. */
@Composable
private fun ProfileTabIcon(initial: String?, tint: Color) {
    if (initial == null) {
        TabIcon(Icons.Default.Person, tint)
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
        Text(initial, color = Color.White, fontSize = AVATAR_TEXT_SIZE_SP, fontWeight = FontWeight.Bold)
    }
}
