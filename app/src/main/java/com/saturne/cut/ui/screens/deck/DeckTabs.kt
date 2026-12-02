package com.saturne.cut.ui.screens.deck

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

private val DeckTabsHeight = 60.dp
private val TabsLineHeight = 3.dp
private val SelectedTabHeight = 52.dp
private val RestTabHeight = 42.dp
private val TabGap = 2.dp
private val TabCorner = 12.dp

/** L'onglet choisi finit sur l'or du liseré : les deux ne font qu'une seule forme, ouverte sur la page. */
private val SelectedTabFace = listOf(Color(0xFFFFEBA8), BattleColors.Gold, BattleColors.Gold)

/**
 * Les cinq decks du joueur sur des intercalaires numérotés : l'onglet doré, plus haut et fondu dans le liseré, est le deck affiché
 * **et** celui avec lequel on joue. Un deck vide est en pointillés, un deck complet porte une coche. Le menu à gauche vide le deck
 * ([onTestDecks] : outil de développement, null dans une version publiée).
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
                val line = TabsLineHeight.toPx()
                drawRect(BattleColors.Gold, topLeft = Offset(0f, size.height - line), size = Size(size.width, line))
            }
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(DeckTabsHeight).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.fillMaxHeight().padding(bottom = TabsLineHeight), contentAlignment = Alignment.Center) {
                DeckMenuButton(onClear, onTestDecks)
            }
            DeckTabStrip(decks, onSelect, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** Les onglets sont dessinés d'un seul tenant : le fond doré glisse par-dessus les autres d'un deck à l'autre. */
@Composable
private fun DeckTabStrip(decks: List<DeckSummary>, onSelect: (Long) -> Unit, modifier: Modifier) {
    val motion = rememberMotionEnabled()
    val position = animateFloatAsState(
        decks.indexOfFirst { it.isActive }.coerceAtLeast(0).toFloat(),
        if (motion) spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow) else snap(),
        label = "deckTabPosition",
    )
    Row(
        modifier.drawBehind {
            if (decks.isEmpty()) return@drawBehind
            val slot = size.width / decks.size
            val gap = TabGap.toPx()
            val line = TabsLineHeight.toPx()
            val corner = CornerRadius(TabCorner.toPx())
            fun tab(index: Float, height: Float, bottom: Float) = Path().apply {
                val left = index * slot + gap
                addRoundRect(RoundRect(Rect(left, size.height - height, left + slot - 2 * gap, bottom), topLeft = corner, topRight = corner))
            }

            val dashes = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
            val solid = Stroke(1.dp.toPx())
            decks.forEachIndexed { index, deck ->
                val path = tab(index.toFloat(), RestTabHeight.toPx(), size.height - line)
                val empty = deck.filled == 0 && deck.unplaced.isEmpty()
                if (!empty) drawPath(path, BattleColors.Panel)
                drawPath(path, BattleColors.Mine.copy(alpha = if (empty) 0.35f else 0.55f), style = if (empty) dashes else solid)
            }
            val height = SelectedTabHeight.toPx()
            drawPath(tab(position.value, height, size.height), Brush.verticalGradient(SelectedTabFace, size.height - height, size.height))
        },
    ) {
        decks.forEach { deck -> DeckTab(deck, Modifier.weight(1f).fillMaxHeight(), onClick = { onSelect(deck.id) }) }
    }
}

/** Le numéro et la coche d'un onglet, au-dessus du fond dessiné par la bande ; toute la case est touchable. */
@Composable
private fun DeckTab(deck: DeckSummary, modifier: Modifier, onClick: () -> Unit) {
    val selected = deck.isActive
    val empty = deck.filled == 0 && deck.unplaced.isEmpty()
    val state = when {
        deck.isComplete -> "complet"
        empty -> "vide"
        else -> "incomplet"
    }
    val color by animateColorAsState(
        when {
            selected -> Color(0xFF3A2A00)
            empty -> BattleColors.OnDarkMuted.copy(alpha = 0.6f)
            else -> BattleColors.OnDark
        },
        label = "deckTabNumber",
    )
    val height by animateDpAsState(if (selected) SelectedTabHeight else RestTabHeight, label = "deckTabHeight")
    Box(
        modifier
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = "Deck ${deck.number}, $state" + if (selected) ", deck de combat" else "" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text("${deck.number}", color = color, fontSize = 22.sp, fontWeight = FontWeight.Black)
            if (deck.isComplete) {
                HexBadge("✓", BattleColors.Pv, "Deck complet", Modifier.align(Alignment.TopEnd), size = 17.dp, shape = OctagonShape)
            }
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
