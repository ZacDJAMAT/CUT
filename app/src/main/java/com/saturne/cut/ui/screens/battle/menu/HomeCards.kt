package com.saturne.cut.ui.screens.battle.menu

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.height
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.BilletAmount
import com.saturne.cut.domain.battle.online.ClapStakes
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material.icons.filled.Public
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.OctagonShape
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.screens.deck.ActiveDeckStatus
import com.saturne.cut.ui.screens.deck.DeckSummary

/** Teintes des cartes de la page : l'ami en violet, le local en ambre, le jeu en ligne en bleu. */
internal val FriendsTint = Color(0xFFA868E8)
internal val LocalTint = Color(0xFFC8743C)
internal val OnlineTint = Color(0xFF5FB0E8)

private val CARD_CORNER = 18.dp
private val BRONZE = Color(0xFF8A6F48)
private val GlassBase = Color(0x8C120E1E)

/**
 * Effet « verre » d'une carte : un halo de la [tint] déborde derrière elle, la carte est un voile sombre translucide avec un
 * spot de lumière teinté qui descend du coin haut gauche, un reflet blanc en diagonale, un liseré de la teinte et un filet clair
 * en haut. [pressed] avive le spot et le reflet. [base] et [spot] règlent le voile et l'intensité du spot.
 */
internal fun Modifier.glass(
    tint: Color,
    shape: Shape,
    pressed: Boolean = false,
    base: Color = GlassBase,
    spot: Float = 0.55f,
): Modifier = this
    .clip(shape)
    .drawBehind {
        drawRect(base)
        drawRect(
            Brush.radialGradient(
                listOf(tint.copy(alpha = if (pressed) spot + 0.2f else spot), tint.copy(alpha = spot * 0.25f), Color.Transparent),
                center = Offset(size.width * 0.18f, 0f), radius = size.width * 0.85f,
            ),
        )
        drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = if (pressed) 0.2f else 0.13f), Color.White.copy(alpha = 0.02f), Color.Transparent), start = Offset(0f, 0f), end = Offset(size.width * 0.5f, size.height)))
    }
    .border(1.dp, tint.copy(alpha = 0.5f), shape)
    .drawWithContent {
        drawContent()
        // Filet de lumière sur le bord haut, entre les arrondis
        val corner = CARD_CORNER.toPx()
        drawLine(Color.White.copy(alpha = 0.26f), Offset(corner, 0.5.dp.toPx()), Offset(size.width - corner, 0.5.dp.toPx()), 1.dp.toPx())
    }

/**
 * Une carte de la page Bataille, en verre teinté, avec son titre, une icône et [trailing] à droite. [body] vient sous le titre.
 * Avec [onClick], toute la carte est un bouton : elle s'enfonce sous le doigt (légère réduction, spot plus vif, ondulation).
 */
@Composable
internal fun ModeCard(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    body: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(CARD_CORNER)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "cardPress")
    Column(
        modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glass(tint, shape, pressed)
            .then(if (onClick != null) Modifier.clickable(source, ripple(color = Color.White), role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = BattleColors.OnDark, modifier = Modifier.size(24.dp))
            Text(
                title, color = BattleColors.OnDark, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            trailing()
        }
        body?.invoke(this)
    }
}

/** Gros bouton de la page : le bouton principal de l'app (cadre et libellé dorés), sur un fond sombre opaque. */
@Composable
internal fun HomeButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    subline: (@Composable () -> Unit)? = null,
) {
    SheetPrimaryButton(
        text, onClick,
        modifier.background(Color(0xFF0E0D16), RoundedCornerShape(10.dp)).heightIn(min = 54.dp),
        enabled = enabled,
        subline = subline,
    )
}

/** Un deck : octogone doré et plus grand s'il est retenu, sombre cerclé de bronze sinon ; le chiffre reste fin. */
@Composable
private fun DeckOctagon(number: Int, selected: Boolean) {
    val size = if (selected) 40.dp else 32.dp
    Box(Modifier.size(size).background(if (selected) Color.White else BRONZE, OctagonShape), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size - 4.dp).background(
                if (selected) Brush.verticalGradient(listOf(Color(0xFFFFE49F), Color(0xFFFFD25A), Color(0xFFB8923A)))
                else Brush.verticalGradient(listOf(Color(0xFF2B3A42), Color(0xFF0E1920))),
                OctagonShape,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$number", color = if (selected) Color(0xFF2A1E06) else Color(0xFFD3D5E0),
                fontSize = if (selected) 20.sp else 16.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

/**
 * La barre du deck : son état, les cinq decks en octogones (le doré, plus grand, est celui avec lequel on joue) et le crayon qui
 * ouvre la page Deck. Les cinq octogones sont des boutons de 44 dp de large.
 */
@Composable
internal fun DeckBar(deck: ActiveDeckStatus?, decks: List<DeckSummary>, onSelect: (Long) -> Unit, onEditDeck: () -> Unit) {
    val ready = deck?.ready == true
    val state = when {
        deck == null -> "…"
        ready -> stringResource(R.string.home_deck_ready)
        else -> stringResource(R.string.home_deck_incomplete)
    }
    Row(
        // Hauteur fixe, decks chargés ou non : la barre ne grandit pas quand les octogones arrivent
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFF1B2B33), Color(0xFF111A20))), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0x5778A0AF), RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            state, color = if (ready) BattleColors.ValidDrop else BattleColors.PvHurt, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).padding(end = 4.dp),
        )
        decks.forEach { summary ->
            val label = stringResource(R.string.home_deck_description, summary.number)
            Box(
                Modifier.size(width = 40.dp, height = 56.dp)
                    .clickable(role = Role.RadioButton, onClickLabel = label) { onSelect(summary.id) }
                    .semantics { contentDescription = label; selected = summary.isActive },
                contentAlignment = Alignment.Center,
            ) { DeckOctagon(summary.number, summary.isActive) }
        }
        IconButton(onClick = onEditDeck) {
            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.home_deck_edit), tint = BattleColors.Gold, modifier = Modifier.size(20.dp))
        }
    }
}

private val PreviewDecks = (1..5).map { DeckSummary(it.toLong(), it, isActive = it == 2, slots = emptyList(), unplaced = emptyList(), isComplete = true) }

/** La carte « En ligne » : le bouton Jouer, et la mise une ligne en dessous, plus petite (le montant et l'icône des billets). */
@Composable
internal fun OnlineModeCard(onPlay: () -> Unit, modifier: Modifier = Modifier, amount: Int = ClapStakes.BASE) {
    val stakeDescription = stringResource(R.string.stake_description, amount)
    ModeCard(title = stringResource(R.string.home_online_title), icon = Icons.Filled.Public, tint = OnlineTint, modifier = modifier) {
        HomeButton(
            stringResource(R.string.home_online_play), onClick = onPlay,
            subline = {
                BilletAmount(
                    amount, fontSize = 12.sp, color = BattleColors.Gold, iconSize = 13.dp,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = stakeDescription },
                )
            },
        )
    }
}

@Preview(widthDp = 360, name = "Carte En ligne")
@Composable
private fun OnlineModeCardPreview() = BattlePreviewSurface { OnlineModeCard(onPlay = {}) }

@Preview(widthDp = 360, fontScale = 2f, name = "Carte En ligne x2")
@Composable
private fun OnlineModeCardLargePreview() = BattlePreviewSurface { OnlineModeCard(onPlay = {}) }

@Preview(widthDp = 360, name = "Barre du deck")
@Composable
private fun DeckBarPreview() = BattlePreviewSurface {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DeckBar(ActiveDeckStatus(2, 12, true), PreviewDecks, {}, {})
        DeckBar(ActiveDeckStatus(2, 9, false), PreviewDecks, {}, {})
    }
}
