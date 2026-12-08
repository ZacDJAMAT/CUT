package com.saturne.cut.ui.screens.cineclap

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.tutorial.TutorialTarget
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.OctagonShape
import com.saturne.cut.ui.screens.tutorial.tutorialTarget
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
private val BarFace = listOf(BattleColors.CinemaPetrolLight, BattleColors.FilmPerforation)
private val SelectedFace = listOf(Color(0xFF2E9BD6), Color(0xFF155A80), BattleColors.CinemaPetrolLight)
/** Tracé de la fissure, de haut en bas : écart horizontal (en dp) de chaque point, répartis régulièrement. */
private val CrackJags = floatArrayOf(2f, -3f, 4f, 0f, -5f, 3f, -2f, 4f, -3f)

/**
 * La barre de navigation du jeu CinéClap, posée au-dessus de celle de l'app : une bande de pellicule dont une fissure sépare les
 * onglets, celui de la page affichée étant sur fond bleu. Le bleu et la taille des icônes suivent le doigt pendant un glissement :
 * [position] vaut 0 pour la première page, 1 pour la deuxième, et les valeurs intermédiaires pendant le geste (lue au dessin, sans
 * recomposer).
 */
@Composable
internal fun CineClapNavBar(
    tabs: List<CineClapTab>,
    position: () -> Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // L'onglet allumé ne change qu'une fois à mi-chemin, donc les onglets ne se recomposent pas à chaque image
    val current by remember { derivedStateOf { position().roundToInt().coerceIn(0, tabs.lastIndex) } }
    Row(modifier.fillMaxWidth().height(NavBarHeight).crackedFilmStrip(tabs.size, position)) {
        tabs.forEachIndexed { index, tab ->
            NavTabItem(
                tab, selected = index == current, focus = { focusOf(index, position()) },
                Modifier.weight(1f).tutorialTarget(if (index == 0) TutorialTarget.CINECLAP_DECK_TAB else TutorialTarget.CINECLAP_BATTLE_TAB),
            ) { onSelect(index) }
        }
    }
}

/** À quel point la page [index] est affichée, de 0 à 1. */
private fun focusOf(index: Int, position: Float): Float = (1f - abs(position - index)).coerceIn(0f, 1f)

/**
 * Le fond de la barre : un morceau de pellicule (liseré doré, perforations) coupé en [count] parts par des fissures. La part de
 * l'onglet affiché passe au bleu, en fondu pendant un glissement.
 */
private fun Modifier.crackedFilmStrip(count: Int, position: () -> Float): Modifier = drawWithCache {
    val face = Brush.verticalGradient(BarFace)
    val selectedFace = Brush.verticalGradient(SelectedFace)
    val hole = Size(7.dp.toPx(), 3.dp.toPx())
    val step = 15.dp.toPx()
    val corner = CornerRadius(1.dp.toPx())
    val rows = floatArrayOf(5.dp.toPx(), size.height - 8.dp.toPx())
    val rim = Size(size.width, 2.dp.toPx())
    val part = size.width / count
    val jagStep = size.height / (CrackJags.size - 1)
    // Points de la fissure de rang [border] (entre les parts border - 1 et border) ; les bords de l'écran restent droits
    fun jag(border: Int, i: Int) = border * part + if (border == 0 || border == count) 0f else CrackJags[i].dp.toPx()
    val areas = List(count) { index ->
        Path().apply {
            moveTo(jag(index, 0), 0f)
            for (i in CrackJags.indices) lineTo(jag(index + 1, i), i * jagStep)
            for (i in CrackJags.indices.reversed()) lineTo(jag(index, i), i * jagStep)
            close()
        }
    }
    val cracks = List(count - 1) { border ->
        Path().apply {
            moveTo(jag(border + 1, 0), 0f)
            for (i in 1..CrackJags.lastIndex) lineTo(jag(border + 1, i), i * jagStep)
        }
    }
    val gap = Stroke(4.dp.toPx())
    val edge = Stroke(1.dp.toPx())
    onDrawBehind {
        drawRect(face)
        areas.forEachIndexed { index, area ->
            val focus = focusOf(index, position())
            if (focus > 0f) drawPath(area, selectedFace, alpha = focus)
        }
        var x = (step - hole.width) / 2f
        while (x < size.width) {
            rows.forEach { y -> drawRoundRect(Color.White.copy(alpha = 0.11f), Offset(x, y), hole, corner) }
            x += step
        }
        cracks.forEach { crack ->
            drawPath(crack, BattleColors.Ink, style = gap)
            drawPath(crack, BattleColors.CinemaAmberGlow.copy(alpha = 0.7f), style = edge)
        }
        drawRect(BattleColors.CinemaAmber, size = rim)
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
