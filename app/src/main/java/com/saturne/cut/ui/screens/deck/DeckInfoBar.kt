package com.saturne.cut.ui.screens.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.tutorial.TutorialTarget
import com.saturne.cut.ui.screens.tutorial.tutorialTarget
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.board.EnergyOrb
import java.util.Locale

/** Coût moyen à la française, une décimale : « 3,2 ». */
internal fun formatAverageCost(average: Double): String = String.format(Locale.FRANCE, "%.1f", average)

/**
 * Bande entre le deck et la collection. Au repos : le coût moyen du deck, le bouton qui le complète tout seul (grisé quand
 * [canAutoBuild] est faux : deck complet ou collection insuffisante) et celui qui replie ou déploie les places. Quand une carte
 * du deck est choisie ([selected]) : ses deux actions. Quand on cherche quelle carte remplacer ([replacing] : la carte à placer) : la
 * consigne et le moyen d'annuler.
 */
@Composable
internal fun DeckInfoBar(
    deck: DeckSummary,
    compact: Boolean,
    selected: DeckCardItem?,
    replacing: DeckCardItem?,
    onToggleCompact: () -> Unit,
    onRemove: () -> Unit,
    onDetail: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    canAutoBuild: Boolean = false,
    onAutoBuild: () -> Unit = {},
    isAutoBuilding: Boolean = false,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            replacing != null -> {
                Column(Modifier.weight(1f)) {
                    Text("REMPLACER", color = BattleColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    Text(
                        "Touche la carte qui laisse sa place à « ${replacing.title} »", color = BattleColors.OnDark, fontSize = 13.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                PillButton("ANNULER", PillStyle.NEUTRAL, onCancel)
            }
            selected != null -> {
                Column(Modifier.weight(1f)) {
                    Text("CARTE CHOISIE", color = BattleColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    Text(selected.title, color = BattleColors.OnDark, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                PillButton("FICHE", PillStyle.NEUTRAL, onDetail)
                PillButton("RETIRER", PillStyle.DANGER, onRemove)
            }
            else -> {
                AverageCost(deck.averageCost)
                Box(Modifier.weight(1f))
                PillButton("DECK AUTO", PillStyle.NEUTRAL, onAutoBuild, Modifier.tutorialTarget(TutorialTarget.DECK_AUTO), enabled = canAutoBuild, loading = isAutoBuilding)
                CollapseButton(compact, onToggleCompact)
            }
        }
    }
}

/** Coût moyen du deck : le chiffre dans une orbe d'énergie, comme les coûts du filtre. */
@Composable
private fun AverageCost(average: Double) {
    val text = formatAverageCost(average)
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(BattleColors.Panel.copy(alpha = 0.9f)).border(1.dp, BattleColors.Mine.copy(alpha = 0.45f), shape)
            .padding(start = 3.dp, end = 14.dp, top = 2.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Coût moyen du deck : $text" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EnergyOrb(remaining = 0, label = text, animated = false, size = 44.dp, description = "Coût moyen $text")
        Text("COÛT MOYEN", color = BattleColors.OnDarkMuted, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

@Composable
private fun CollapseButton(compact: Boolean, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    val label = if (compact) "Déployer le deck" else "Replier le deck"
    Box(
        Modifier.size(48.dp).clip(shape).background(BattleColors.Panel.copy(alpha = 0.9f)).border(1.dp, BattleColors.Mine.copy(alpha = 0.45f), shape)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (compact) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp, contentDescription = label,
            tint = BattleColors.OnDark, modifier = Modifier.size(28.dp),
        )
    }
}

internal enum class PillStyle { NEUTRAL, DANGER }

/** Bouton arrondi d'action, de la hauteur minimale d'une cible tactile. */
@Composable
internal fun PillButton(label: String, style: PillStyle, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    val brush = when (style) {
        PillStyle.DANGER -> Brush.verticalGradient(listOf(Color(0xFFFF5245), BattleColors.Danger))
        PillStyle.NEUTRAL -> Brush.verticalGradient(listOf(Color(0xFF2B3550), BattleColors.Panel))
    }
    Box(
        modifier.heightIn(min = 48.dp).alpha(if (enabled || loading) 1f else 0.38f).clip(shape).background(brush).border(1.5.dp, if (style == PillStyle.DANGER) Color(0xFFFF9E94) else BattleColors.Mine.copy(alpha = 0.6f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp)
            .semantics { if (loading) stateDescription = "Recherche en cours" },
        contentAlignment = Alignment.Center,
    ) {
        // Le libellé reste mesuré sous le spinner : le bouton ne change pas de largeur
        Text(label, Modifier.alpha(if (loading) 0f else 1f), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        if (loading) CircularProgressIndicator(Modifier.size(24.dp), color = BattleColors.Gold, strokeWidth = 3.dp)
    }
}

@Preview(widthDp = 400, name = "Bande d'info : au repos, choix, remplacement")
@Composable
private fun DeckInfoBarPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DeckInfoBar(DeckPreviewData.partialDeck, false, null, null, {}, {}, {}, {}, canAutoBuild = true)
        DeckInfoBar(DeckPreviewData.emptyDeck, true, null, null, {}, {}, {}, {})
        DeckInfoBar(DeckPreviewData.fullDeck, false, DeckPreviewData.films[4], null, {}, {}, {}, {})
        DeckInfoBar(DeckPreviewData.fullDeck, false, null, DeckPreviewData.mythic, {}, {}, {}, {})
    }
}
