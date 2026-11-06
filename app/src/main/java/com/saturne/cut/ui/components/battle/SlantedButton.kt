package com.saturne.cut.ui.components.battle

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SlantedVariant { DANGER, ACTION }

/** Bouton oblique, cible tactile >= 48 dp, retour « pressé » immédiat (échelle). */
@Composable
fun SlantedButton(
    text: String,
    onClick: () -> Unit,
    variant: SlantedVariant,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    leaning: Boolean = true,
    /** Barre de progression sous le texte (fraction de 0 à 1, lue au dessin) ; null = pas de barre. */
    progress: (() -> Float)? = null,
    /** Clignote en rouge (urgence). */
    urgent: Boolean = false,
    /** Pulse en taille (le temps presse). */
    pulse: Boolean = false,
) {
    val motion = rememberMotionEnabled()
    val slantPx = with(LocalDensity.current) { 20.dp.toPx() }
    val shape = remember(slantPx, leaning) { SlantedShape(slantPx, leaning) }
    val brush = remember(variant) {
        when (variant) {
            SlantedVariant.DANGER -> Brush.verticalGradient(
                listOf(
                    Color(0xFFFF5245),
                    Color(0xFFE5392B),
                    BattleColors.Danger,
                    Color(0xFF5A140F),
                )
            )
            SlantedVariant.ACTION -> Brush.verticalGradient(
                listOf(
                    Color(0xFF268ABF),
                    Color(0xFF134E70),
                    BattleColors.CinemaPetrolLight,
                    BattleColors.CinemaPetrol,
                )
            )
        }
    }
    val borderColor = remember(variant) {
        if (variant == SlantedVariant.DANGER) Color(0xFFFF9E94)
        else BattleColors.CinemaAmberGlow
    }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(if (motion) 80 else 0), label = "press")
    // Battement de taille : lu au dessin (pas de recomposition à chaque image), absent hors de la fenêtre de pulsation
    val heartbeat: State<Float>? = if (pulse && motion) rememberHeartbeat() else null
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp, minWidth = 52.dp)
            .graphicsLayer {
                val beat = heartbeat?.value ?: 1f
                scaleX = scale * beat
                scaleY = scale * beat
                rotationY = if (leaning) 8f else -8f // Effet 3D isométrique orienté vers l'écran
                cameraDistance = 16f * density
            }
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(brush)
            .border(1.5.dp, borderColor.copy(alpha = 0.85f), shape)
            .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (progress != null) TurnLightening(progress)
        if (urgent) UrgentTint()
        Column(Modifier.padding(horizontal = 16.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val titleSize = if (variant == SlantedVariant.ACTION) 18.sp else 16.sp
            OutlinedLabel(text, titleSize, Color.White)
            if (subtitle != null) {
                // Sous-titre doré, comme les descriptions des salles
                OutlinedLabel(subtitle, 12.sp, BattleColors.CinemaAmberGlow)
            }
        }
    }
}

/** Battement de taille (1 → 1,06 → 1) une fois par seconde, pour le temps qui presse. */
@Composable
private fun rememberHeartbeat(): State<Float> {
    val transition = rememberInfiniteTransition(label = "heartbeat")
    return transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "heartbeat",
    )
}

/** Pulse rouge une fois par seconde (montée douce, retour doux) par-dessus le dégradé, pour signaler le temps qui presse. */
@Composable
private fun BoxScope.UrgentTint() {
    val transition = rememberInfiniteTransition(label = "urgent")
    val alpha by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1000
                0f at 0 using FastOutSlowInEasing
                0.5f at 500 using FastOutSlowInEasing
                0f at 1000
            },
        ),
        label = "pulse",
    )
    Box(Modifier.matchParentSize().background(Color(0xFFE5392B).copy(alpha = alpha)))
}

/** Le fond s'éclaircit de gauche à droite à mesure que le temps passe. [remaining] (de 1 à 0) n'est lu qu'au dessin. */
@Composable
private fun BoxScope.TurnLightening(remaining: () -> Float) {
    Box(
        Modifier
            .matchParentSize()
            .graphicsLayer {
                // Au zéro, le voile disparaît : le bouton revient à sa couleur d'origine
                val left = remaining()
                scaleX = 1f - left
                alpha = if (left > 0f) 1f else 0f
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .background(Color.White.copy(alpha = 0.3f)),
    )
}

/** Texte blanc (ou doré) avec contour noir net, sans ombre. */
@Composable
private fun OutlinedLabel(
    text: String,
    fontSize: TextUnit,
    fill: Color,
) {
    Box(contentAlignment = Alignment.Center) {
        // Contour noir
        Text(
            text, color = Color.Black, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
            style = TextStyle(drawStyle = Stroke(width = 4f, join = StrokeJoin.Round)),
        )
        // Texte rempli
        Text(
            text, color = fill, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
        )
    }
}

/** Bouton rouge « ABANDON » (à relier à une confirmation côté écran). */
@Composable
fun AbandonButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    SlantedButton("ABANDON", onClick, SlantedVariant.DANGER, modifier, leaning = true)

/** Bouton « ACTION ! » avec numéro de tour en sous-titre (style Marvel Snap). */
@Composable
fun EndTurnButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    turn: Int = 1,
    maxTurns: Int = 6,
    progress: (() -> Float)? = null,
    urgent: Boolean = false,
    pulse: Boolean = false,
) {
    SlantedButton(
        text = "ACTION !",
        onClick = onClick,
        variant = SlantedVariant.ACTION,
        modifier = modifier,
        subtitle = "TOUR $turn/$maxTurns",
        enabled = enabled,
        leaning = false,
        progress = progress,
        urgent = urgent,
        pulse = pulse,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, name = "SlantedButton")
@Composable
private fun SlantedButtonPreview() {
    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        AbandonButton({})
        EndTurnButton({})
    }
}
