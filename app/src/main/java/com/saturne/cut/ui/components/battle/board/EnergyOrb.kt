package com.saturne.cut.ui.components.battle.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.EffectBox
import com.saturne.cut.ui.components.battle.ElectricFlame
import com.saturne.cut.ui.components.battle.fixedSp
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

/**
 * Orbe d'énergie avec aura de flamme bleue :
 * Affiche uniquement le chiffre d'énergie restante en grand format sur une aura de plasma bleu électrique.
 * Une flamme et des éclairs AGSL animés l'entourent (API 33+ uniquement).
 */
@Composable
fun EnergyOrb(
    remaining: Int,
    total: Int = remaining,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    /** Ce que le nombre compte, pour le lecteur d'écran. */
    description: String = "Énergie restante : $remaining",
    /** Texte affiché dans l'orbe, quand ce n'est pas un simple entier (« 5+ », « 3,2 »). */
    label: String = remaining.toString(),
    /** Faux : l'orbe seule, sans flamme, éclairs ni pulsation, pour les écrans qui en montrent plusieurs. */
    animated: Boolean = true,
) {
    val motion = rememberMotionEnabled()
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(remaining) {
        if (motion && animated) {
            pulse.animateTo(1.18f, tween(70))
            pulse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    EffectBox(
        size = size,
        modifier = modifier,
        flame = if (animated) ElectricFlame else null,
        lightning = animated,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                }
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                    if (animated) shadowElevation = 10.dp.toPx()
                }
                .drawWithCache {
                    val c = Offset(this.size.width / 2f, this.size.height / 2f)
                    val minDim = this.size.minDimension
                    val orbR = minDim * 0.44f

                    // 1. Aura extérieure de flamme bleue électrique rayonnante
                    val flameAura = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00E5FF).copy(alpha = 0.65f), // Cyan étincelant
                            Color(0xFF2E8BFF).copy(alpha = 0.45f), // Bleu flamme
                            Color(0xFF0A3A8F).copy(alpha = 0.20f), // Bleu profond
                            Color.Transparent,
                        ),
                        center = c,
                        radius = minDim / 1.6f,
                    )

                    // 2. Coeur de flamme plasma bleu profond
                    val plasmaCore = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF80E5FF),
                            Color(0xFF00B0FF),
                            Color(0xFF1565C0),
                            Color(0xFF0D2554),
                            Color(0xFF040E22),
                        ),
                        center = Offset(c.x - orbR * 0.25f, c.y - orbR * 0.35f),
                        radius = orbR * 1.4f,
                    )

                    onDrawBehind {
                        // Dessin de l'aura
                        drawCircle(flameAura)
                        // Dessin du coeur de flamme
                        drawCircle(plasmaCore, radius = orbR)
                        // Cerclage néon extérieur
                        drawCircle(
                            color = Color.White,
                            radius = orbR,
                            style = Stroke(2.2.dp.toPx()),
                        )
                        // Anneau interne cyan
                        drawCircle(
                            color = Color(0xFF00E5FF).copy(alpha = 0.75f),
                            radius = orbR - 1.8.dp.toPx(),
                            style = Stroke(1.2.dp.toPx()),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val textSize = fixedSp(size * if (label.length > 2) 0.38f else 0.48f)

            Box(contentAlignment = Alignment.Center) {
                // Contour noir
                Text(
                    text = label,
                    color = Color.Black,
                    fontSize = textSize,
                    fontWeight = FontWeight.Black,
                    style = androidx.compose.ui.text.TextStyle(
                        drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 4f,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    ),
                )
                // Texte blanc
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = textSize,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, name = "EnergyOrb Flame Preview")
@Composable
private fun EnergyOrbPreview() {
    EnergyOrb(remaining = 5, size = 68.dp)
}
