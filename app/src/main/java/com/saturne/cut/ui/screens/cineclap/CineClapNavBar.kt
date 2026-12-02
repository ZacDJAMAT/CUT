package com.saturne.cut.ui.screens.cineclap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.OctagonShape
import com.saturne.cut.ui.components.battle.SlantedShape
import kotlin.math.roundToInt

/** Un onglet de la barre du jeu. [alert] : une pastille « ! » demande de s'y rendre. */
internal data class CineClapTab(val label: String, val icon: ImageVector, val alert: Boolean = false, val alertDescription: String = "")

/** Les onglets de CinéClap, dans l'ordre des pages : le deck puis le mode de jeu. */
internal fun cineClapTabs(deckAlert: Boolean) = listOf(
    CineClapTab("DECK", Icons.Filled.Style, deckAlert, "Deck incomplet"),
    CineClapTab(BATTLE_TAB_LABEL, Icons.Filled.Theaters),
)

/** Nom du mode de combat dans la barre. Tout le jeu le lit ici. */
internal const val BATTLE_TAB_LABEL = "BATAILLE DE SALLES"

private val NavBarHeight = 60.dp

/**
 * La barre de navigation du jeu CinéClap, posée au-dessus de celle de l'app. Le repère doré suit le doigt pendant un glissement de
 * page : [position] vaut 0 pour la première page, 1 pour la deuxième, et les valeurs intermédiaires pendant le geste (lue au dessin).
 */
@Composable
internal fun CineClapNavBar(
    tabs: List<CineClapTab>,
    position: () -> Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slant = with(LocalDensity.current) { 14.dp.toPx() }
    val shape = remember(slant) { SlantedShape(slant, leaning = false) }
    Box(
        modifier
            .fillMaxWidth()
            .height(NavBarHeight)
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.FilmPerforation)))
            .drawBehind { drawRect(BattleColors.CinemaAmber.copy(alpha = 0.8f), size = Size(size.width, 2.dp.toPx())) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / tabs.size
            val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
            Box(
                Modifier
                    .offset { IntOffset((position() * tabWidthPx).roundToInt(), 0) }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 3.dp)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF268ABF), Color(0xFF134E70), BattleColors.CinemaPetrolLight)), shape)
                    .border(1.5.dp, BattleColors.CinemaAmberGlow.copy(alpha = 0.9f), shape),
            )
            // Le repère glisse à chaque image ; l'onglet allumé ne change qu'une fois à mi-chemin, donc les onglets ne se recomposent pas
            val current by remember { derivedStateOf { position().roundToInt().coerceIn(0, tabs.lastIndex) } }
            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, tab ->
                    NavTabItem(tab, selected = index == current, Modifier.weight(1f)) { onSelect(index) }
                }
            }
        }
    }
}

@Composable
private fun NavTabItem(tab: CineClapTab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint by animateColorAsState(if (selected) BattleColors.Gold else BattleColors.OnDarkMuted, label = "navTint")
    val text by animateColorAsState(if (selected) Color.White else BattleColors.OnDarkMuted, label = "navText")
    Box(
        modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = tab.label.lowercase().replaceFirstChar { it.uppercase() } + if (tab.alert) ", ${tab.alertDescription}" else "" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            }
            Text(
                tab.label, color = text, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        if (tab.alert) {
            HexBadge("!", BattleColors.Danger, tab.alertDescription, Modifier.align(Alignment.TopCenter).offset(x = 26.dp, y = (-1).dp), size = 20.dp, shape = OctagonShape)
        }
    }
}

@Preview(widthDp = 400, name = "Barre du jeu : Deck, alerte")
@Composable
private fun NavBarDeckPreview() = Box(Modifier.background(BattleColors.Ink)) { CineClapNavBar(cineClapTabs(deckAlert = true), { 0f }, {}) }

@Preview(widthDp = 400, name = "Barre du jeu : Bataille de salles")
@Composable
private fun NavBarBattlePreview() = Box(Modifier.background(BattleColors.Ink)) { CineClapNavBar(cineClapTabs(deckAlert = false), { 1f }, {}) }

@Preview(widthDp = 400, name = "Barre du jeu : en plein glissement")
@Composable
private fun NavBarSwipePreview() = Box(Modifier.background(BattleColors.Ink)) { CineClapNavBar(cineClapTabs(deckAlert = false), { 0.45f }, {}) }
