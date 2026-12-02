package com.saturne.cut.ui.screens.cineclap

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.OctagonShape
import kotlin.math.abs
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

private val NavBarHeight = 66.dp
private val MarkerShape = CutCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
private val BarFace = listOf(BattleColors.CinemaPetrolLight, BattleColors.FilmPerforation)
private val MarkerFace = listOf(Color(0xFF2E9BD6), Color(0xFF155A80), BattleColors.CinemaPetrolLight)
private val MarkerRim = listOf(BattleColors.Gold, BattleColors.CinemaAmber.copy(alpha = 0.6f))

/**
 * La barre de navigation du jeu CinéClap, posée au-dessus de celle de l'app : une bande de pellicule avec un repère sur la page affichée.
 * Le repère et la taille des icônes suivent le doigt pendant un glissement : [position] vaut 0 pour la première page, 1 pour
 * la deuxième, et les valeurs intermédiaires pendant le geste (lue à la mise en page et au dessin, sans recomposer).
 */
@Composable
internal fun CineClapNavBar(
    tabs: List<CineClapTab>,
    position: () -> Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth().height(NavBarHeight).filmStrip().padding(horizontal = 8.dp)) {
        val tabWidth = maxWidth / tabs.size
        val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
        // Repère : lui et son icône tiennent dans la barre
        Box(
            Modifier
                .offset { IntOffset((position() * tabWidthPx).roundToInt(), 0) }
                .width(tabWidth)
                .fillMaxHeight()
                .padding(start = 4.dp, end = 4.dp, top = 5.dp, bottom = 4.dp)
                .shadow(6.dp, MarkerShape)
                .background(Brush.verticalGradient(MarkerFace), MarkerShape)
                .border(2.dp, Brush.verticalGradient(MarkerRim), MarkerShape),
        )
        // Le repère glisse à chaque image ; l'onglet allumé ne change qu'une fois à mi-chemin, donc les onglets ne se recomposent pas
        val current by remember { derivedStateOf { position().roundToInt().coerceIn(0, tabs.lastIndex) } }
        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, tab ->
                NavTabItem(
                    tab, selected = index == current, focus = { (1f - abs(position() - index)).coerceIn(0f, 1f) },
                    Modifier.weight(1f),
                ) { onSelect(index) }
            }
        }
    }
}

/** Le fond de la barre : un morceau de pellicule, avec son liseré doré et ses deux rangées de perforations. */
private fun Modifier.filmStrip(): Modifier = drawWithCache {
    val face = Brush.verticalGradient(BarFace)
    val hole = Size(7.dp.toPx(), 3.dp.toPx())
    val step = 15.dp.toPx()
    val corner = CornerRadius(1.dp.toPx())
    val rows = floatArrayOf(5.dp.toPx(), size.height - 8.dp.toPx())
    val rim = Size(size.width, 2.dp.toPx())
    onDrawBehind {
        drawRect(face)
        drawRect(BattleColors.CinemaAmber, size = rim)
        var x = (step - hole.width) / 2f
        while (x < size.width) {
            rows.forEach { y -> drawRoundRect(Color.White.copy(alpha = 0.11f), Offset(x, y), hole, corner) }
            x += step
        }
    }
}

/** Un onglet ; [focus] (de 0 à 1, lu au dessin) : à quel point le repère est sur lui, ce qui grossit son icône. */
@Composable
private fun NavTabItem(tab: CineClapTab, selected: Boolean, focus: () -> Float, modifier: Modifier, onClick: () -> Unit) {
    val tint by animateColorAsState(if (selected) BattleColors.Gold else BattleColors.OnDarkMuted, label = "navTint")
    val text by animateColorAsState(if (selected) Color.White else BattleColors.OnDarkMuted, label = "navText")
    Box(
        modifier
            .fillMaxHeight()
            .selectable(selected = selected, interactionSource = null, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = tab.label.lowercase().replaceFirstChar { it.uppercase() } + if (tab.alert) ", ${tab.alertDescription}" else "" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                Modifier.graphicsLayer {
                    val grown = focus()
                    scaleX = 1f + 0.15f * grown
                    scaleY = 1f + 0.15f * grown
                },
            ) {
                Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
                if (tab.alert) {
                    HexBadge("!", BattleColors.Danger, tab.alertDescription, Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = 0.dp), size = 18.dp, shape = OctagonShape)
                }
            }
            Text(
                tab.label, color = text, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
