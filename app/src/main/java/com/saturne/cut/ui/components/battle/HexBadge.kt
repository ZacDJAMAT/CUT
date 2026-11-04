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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** Taille de texte indexée sur un contenant de taille fixe (badge) : ne déborde pas avec la police agrandie. */
@Composable
internal fun fixedSp(size: Dp): TextUnit = with(LocalDensity.current) { size.toSp() }

/**
 * Texte de badge avec contour : un premier texte dessiné en trait ([outlineColor]) sous le texte plein,
 * pour rester lisible quelle que soit la couleur de fond.
 */
@Composable
private fun OutlinedBadgeText(
    text: String,
    textColor: Color,
    fontSize: TextUnit,
    outlineWidth: Dp,
    modifier: Modifier = Modifier,
    outlineColor: Color = Color.Black,
) {
    val outlinePx = with(LocalDensity.current) { outlineWidth.toPx() }
    val style = TextStyle(
        fontSize = fontSize,
        fontWeight = FontWeight.Black,
        textAlign = TextAlign.Center,
    )
    Box(
        modifier = modifier.clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = outlineColor,
            maxLines = 1,
            style = style.copy(drawStyle = Stroke(width = outlinePx, join = StrokeJoin.Round)),
        )
        Text(
            text = text,
            color = textColor,
            maxLines = 1,
            style = style,
        )
    }
}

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
            .background(color, OctagonShape)
            .border(1.5.dp, borderColor, OctagonShape),
        contentAlignment = Alignment.Center,
    ) {
        OutlinedBadgeText(
            text = value,
            textColor = textColor,
            fontSize = fixedSp(size * 0.58f),
            outlineWidth = size * 0.07f,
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
        OutlinedBadgeText(
            text = text,
            textColor = if (dark) Color.White else BattleColors.Ink,
            fontSize = fixedSp(size * (if (text.length > 2) 0.46f else 0.62f)),
            outlineWidth = size * 0.07f,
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

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, name = "Test couleur de texte")
@Composable
private fun BadgeTextColorPreview() {
    Row(Modifier.padding(12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        HexBadge("3", BattleColors.Energy, "Texte vert", size = 40.dp, textColor = BattleColors.Pv)
        HexBadge("3", BattleColors.Energy, "Texte rouge", size = 40.dp, textColor = BattleColors.PvCritical)
        HexBadge("3", BattleColors.Energy, "Texte blanc", size = 40.dp, textColor = Color.White)
    }
}
