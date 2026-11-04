package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** Taille de texte indexée sur un contenant de taille fixe (badge) : ne déborde pas avec la police agrandie. */
@Composable
internal fun fixedSp(size: Dp): TextUnit = with(LocalDensity.current) { size.toSp() }

/** Badge hexagonal (coût, score de salle, avatar). [contentDescription] est lu à la place du texte. */
@Composable
fun HexBadge(
    value: String,
    color: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    textColor: Color = Color.White,
    borderColor: Color = Color.White.copy(alpha = 0.85f),
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
            .background(color, HexagonShape)
            .border(1.5.dp, borderColor, HexagonShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = value,
            color = textColor,
            fontSize = fixedSp(size * 0.46f),
            fontWeight = FontWeight.Black,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

enum class StatKind { ATK, PV }

/**
 * ATK (octogone orange, bas gauche) ou PV (disque vert, bas droite). Forme ET position différentes :
 * la couleur n'est jamais la seule information. Les PV passent ambre puis rouge quand la carte est blessée.
 */
@Composable
fun StatBadge(
    kind: StatKind,
    value: Int,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    gauge: HealthGaugeState = HealthGaugeState.FULL,
    /** Vrai pour le bonus d'une personne : « +3 » (c'est un ajout, pas un total). */
    plus: Boolean = false,
) {
    val fill = when (kind) {
        StatKind.ATK -> BattleColors.Atk
        StatKind.PV -> when (gauge) {
            HealthGaugeState.FULL -> BattleColors.Pv
            HealthGaugeState.HURT -> BattleColors.PvHurt
            HealthGaugeState.CRITICAL -> BattleColors.PvCritical
            HealthGaugeState.FLOP -> BattleColors.Flop
        }
    }
    val dark = fill == BattleColors.PvCritical || fill == BattleColors.Flop
    val shape = if (kind == StatKind.ATK) CutCornerShape(30) else CircleShape
    val label = (if (kind == StatKind.ATK) "Attaque " else "Points de vie ") + (if (plus) "plus $value" else "$value")
    val text = if (plus) "+$value" else value.toString()
    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .background(fill, shape)
            .border(1.25.dp, Color.Black.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (dark) Color.White else BattleColors.Ink,
            fontSize = fixedSp(size * (if (text.length > 2) 0.42f else 0.55f)),
            fontWeight = FontWeight.Black,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, name = "HexBadge + StatBadge")
@Composable
private fun BadgesPreview() {
    Row(Modifier.padding(12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        HexBadge("3", BattleColors.Energy, "Coût 3", size = 32.dp)
        HexBadge("12", BattleColors.Mine, "Score 12", size = 40.dp)
        StatBadge(StatKind.ATK, 4, size = 28.dp)
        StatBadge(StatKind.PV, 5, size = 28.dp)
        StatBadge(StatKind.PV, 3, size = 28.dp, gauge = HealthGaugeState.HURT)
        StatBadge(StatKind.PV, 1, size = 28.dp, gauge = HealthGaugeState.CRITICAL)
        StatBadge(StatKind.PV, 0, size = 28.dp, gauge = HealthGaugeState.FLOP)
    }
}
