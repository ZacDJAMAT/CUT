package com.saturne.cut.ui.screens.deck

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.OctagonShape
import com.saturne.cut.ui.components.battle.SlantedShape
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

private val GoldFace = Brush.verticalGradient(listOf(Color(0xFFFFEBA8), BattleColors.Gold, Color(0xFFD9A52B)))
private val DeckTabsHeight = 60.dp

/**
 * Les cinq decks du joueur sur des onglets numérotés, comme les cinq jeux de cartes d'un jeu de cartes à collectionner : l'onglet
 * doré est le deck affiché **et** celui avec lequel on joue. Le menu à gauche vide le deck ([onTestDecks] : outil de
 * développement, null dans une version publiée).
 */
@Composable
internal fun DeckTabs(
    decks: List<DeckSummary>,
    onSelect: (Long) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onTestDecks: (() -> Unit)? = null,
) {
    // La bande part du haut de l'écran : son fond (et non le décor avec sa fumée) couvre la zone de la barre d'état
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)))
            .drawBehind {
                drawRect(BattleColors.CinemaAmber.copy(alpha = 0.75f), topLeft = Offset(0f, size.height - 2.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            }
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(DeckTabsHeight).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DeckMenuButton(onClear, onTestDecks)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                decks.forEach { deck -> DeckTab(deck, Modifier.weight(1f), onClick = { onSelect(deck.id) }) }
            }
        }
    }
}

@Composable
private fun DeckTab(deck: DeckSummary, modifier: Modifier, onClick: () -> Unit) {
    val motion = rememberMotionEnabled()
    val selected = deck.isActive
    val scale = animateFloatAsState(
        if (selected) 1.12f else 1f,
        if (motion) spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium) else spring(stiffness = Spring.StiffnessHigh),
        label = "deckTab",
    )
    val slant = with(LocalDensity.current) { 9.dp.toPx() }
    val shape = remember(slant) { SlantedShape(slant) }
    val state = when {
        deck.isComplete -> "complet"
        deck.filled == 0 -> "vide"
        else -> "incomplet"
    }
    Box(
        modifier
            .height(54.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = "Deck ${deck.number}, $state" + if (selected) ", deck de combat" else "" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 44.dp, height = 38.dp)
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .clip(shape)
                .background(if (selected) GoldFace else Brush.verticalGradient(listOf(Color(0xFF283044), BattleColors.Panel)), shape)
                .border(if (selected) 2.dp else 1.dp, if (selected) Color.White else BattleColors.Mine.copy(alpha = 0.45f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${deck.number}", color = if (selected) Color(0xFF3A2A00) else BattleColors.OnDarkMuted,
                fontSize = 22.sp, fontWeight = FontWeight.Black,
            )
        }
        if (deck.isComplete) {
            HexBadge("✓", BattleColors.Pv, "Deck complet", Modifier.align(Alignment.TopEnd).padding(top = 1.dp), size = 17.dp, shape = OctagonShape)
        }
        if (selected) {
            // Repère sous l'onglet : la flèche dorée qui pointe vers le deck affiché
            Box(
                Modifier.align(Alignment.BottomCenter).size(width = 16.dp, height = 7.dp).drawBehind {
                    val arrow = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height); close() }
                    drawPath(arrow, BattleColors.Gold)
                },
            )
        }
    }
}

@Composable
private fun DeckMenuButton(onClear: () -> Unit, onTestDecks: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    val shape = remember { androidx.compose.foundation.shape.RoundedCornerShape(12.dp) }
    Box {
        Box(
            Modifier.size(48.dp).clip(shape).background(BattleColors.Panel).border(1.dp, BattleColors.Mine.copy(alpha = 0.45f), shape)
                .clickable(onClickLabel = "Ouvrir le menu du deck", role = Role.Button) { open = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Menu, contentDescription = "Menu du deck", tint = BattleColors.OnDark, modifier = Modifier.size(24.dp))
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = BattleColors.Panel) {
            DropdownMenuItem(
                text = { Text("Vider ce deck", color = BattleColors.OnDark, style = MaterialTheme.typography.bodyLarge) },
                onClick = { open = false; onClear() },
            )
            if (onTestDecks != null) DropdownMenuItem(
                text = { Text("Decks de test", color = BattleColors.OnDarkMuted, style = MaterialTheme.typography.bodyLarge) },
                onClick = { open = false; onTestDecks() },
            )
        }
    }
}

@Preview(widthDp = 400, name = "Onglets : deck 2 affiché")
@Composable
private fun DeckTabsPreview() = BattlePreviewSurface {
    DeckTabs(DeckPreviewData.fiveDecks(activeIndex = 1), {}, {}, onTestDecks = {})
}

@Preview(widthDp = 360, name = "Onglets : deck 1 complet affiché")
@Composable
private fun DeckTabsFirstPreview() = BattlePreviewSurface {
    DeckTabs(DeckPreviewData.fiveDecks(activeIndex = 0), {}, {})
}
