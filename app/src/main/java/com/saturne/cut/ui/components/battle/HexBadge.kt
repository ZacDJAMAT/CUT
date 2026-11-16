package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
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

/** Dégradé de la face : reflet clair en haut, ombre en bas, pour un volume plutôt qu'un aplat. */
private fun badgeFace(color: Color): Brush = Brush.verticalGradient(
    listOf(lerp(color, Color.White, 0.45f), color, lerp(color, Color.Black, 0.4f)),
)

/**
 * Épaisseur du badge : la forme est empilée vers le bas dans une teinte plus sombre que la face,
 * pour un volume de pièce plutôt qu'un aplat.
 */
@Composable
private fun BoxScope.BadgeThickness(shape: Shape, color: Color, depth: Dp = 1.5.dp) {
    val side = lerp(color, Color.Black, 0.55f)
    val step = 0.2.dp
    repeat((depth / step).toInt()) { i ->
        Box(Modifier.matchParentSize().offset(y = step * (i + 1)).background(side, shape))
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
    shape: Shape = OctagonShape,
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
                ) {
        BadgeThickness(shape, color)
        Box(
            modifier = Modifier
                .matchParentSize()
                .shadow(elevation = 10.dp, shape = shape, clip = false)
                .background(badgeFace(color), shape)
                .border(1.5.dp, borderColor, shape),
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
}

enum class StatKind { ATK, PV }

/**
 * ATK (octogone orange) ou PV (octogone vert). Même forme : le type se lit à la couleur, au libellé
 * et à la position sur la carte.
 */
@Composable
fun StatBadge(
    kind: StatKind,
    value: Int,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    /** Vrai pour le bonus d'une personne : « +3 » (c'est un ajout, pas un total). */
    plus: Boolean = false,
    /** Couleur du chiffre : vert si bonus, rouge si malus, blanc sinon. */
    textColor: Color = Color.White,
) {
    val fill = if (kind == StatKind.ATK) BattleColors.Atk else BattleColors.Pv
    val shape = OctagonShape
    val label = (if (kind == StatKind.ATK) "Attaque " else "Points de vie ") + (if (plus) "plus $value" else "$value")
    val text = if (plus) "+$value" else value.toString()
    EffectBox(
        size = size,
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = label },
        // ATK : flamme rouge ; PV : « + » verts flottants
        flame = if (kind == StatKind.ATK) InfernoFlame else null,
        sparks = kind == StatKind.PV,
    ) {
        Box(modifier = Modifier.size(size)) {
            BadgeThickness(shape, fill)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .shadow(elevation = 10.dp, shape = shape, clip = false)
                    .background(badgeFace(fill), shape)
                    .border(1.25.dp, Color.Black.copy(alpha = 0.55f), shape),
                contentAlignment = Alignment.Center,
            ) {
                OutlinedBadgeText(
                    text = text,
                    textColor = textColor,
                    fontSize = fixedSp(size * (if (text.length > 2) 0.46f else 0.62f)),
                    outlineWidth = size * 0.1f,
                )
            }
        }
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
    }
}
