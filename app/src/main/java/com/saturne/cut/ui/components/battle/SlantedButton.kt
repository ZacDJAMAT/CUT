package com.saturne.cut.ui.components.battle

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.clipPath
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
import com.saturne.cut.ui.components.battle.board.RejectShakeDegrees
import kotlin.math.PI
import kotlin.math.sin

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
    /** Secoue et envoie une onde bleue (invite à appuyer, p. ex. aucune carte jouable). */
    attention: Boolean = false,
    /** Libellé en petits, sur deux lignes au plus (séparées par « \n ») : le bouton garde sa taille. */
    small: Boolean = false,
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
    // Secousse et onde bleue : lues au dessin, comme le battement, et absentes sans animations
    val attentionMotion: AttentionMotion? = if (attention && motion) rememberAttention() else null
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp, minWidth = 52.dp)
            .graphicsLayer {
                val beat = heartbeat?.value ?: 1f
                scaleX = scale * beat
                scaleY = scale * beat
                // Même secousse que les stèles refusées (rotation amortie)
                rotationZ = attentionMotion?.shake?.value ?: 0f
                rotationY = if (leaning) 8f else -8f // Effet 3D isométrique orienté vers l'écran
                cameraDistance = 16f * density
            }
            // Libellé d'attente : moins éteint, pour que le texte et le temps restent lisibles
            .alpha(if (enabled) 1f else if (small) 0.75f else 0.45f),
        contentAlignment = Alignment.Center,
    ) {
        // Fond et voiles découpés à la forme du bouton
        Box(Modifier.matchParentSize().clip(shape).background(brush).border(1.5.dp, borderColor.copy(alpha = 0.85f), shape)) {
            if (progress != null) TurnLightening(progress)
            if (urgent) UrgentTint()
        }
        // Non découpée : l'onde sort du bouton et passe par-dessus les bords
        if (attentionMotion != null) AttentionWave(attentionMotion.wave, shape, borderColor)
        Column(Modifier.padding(horizontal = if (small) 4.dp else 16.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (small) FittedLabel(text) else OutlinedLabel(text, if (variant == SlantedVariant.ACTION) 18.sp else 16.sp, Color.White)
            if (subtitle != null) {
                // Sous-titre doré, comme les descriptions des salles
                OutlinedLabel(subtitle, 12.sp, BattleColors.CinemaAmberGlow)
            }
        }
        // Zone de toucher découpée à la forme, au-dessus de tout (ripple compris)
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), enabled = enabled, role = Role.Button, onClick = onClick),
        )
    }
}

/** Libellé sur deux lignes, à la plus grande taille (17 dp au plus) qui tient dans la largeur du bouton. */
@Composable
private fun FittedLabel(text: String) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val width = constraints.maxWidth
        val size = remember(text, width, density) {
            val max = with(density) { 17.dp.toSp() }
            val natural = measurer.measure(text, TextStyle(fontSize = max, fontWeight = FontWeight.Black), softWrap = false).size.width
            if (natural <= width) max else max * (width.toFloat() / natural)
        }
        OutlinedLabel(text, size, Color.White, lines = 2)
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

/** Mouvements d'attention : [shake] (rotation en degrés, comme une stèle refusée) et [wave] (0 à 1, onde bleue). */
private class AttentionMotion(val shake: State<Float>, val wave: State<Float>)

/** Toutes les 2 s : la secousse des salles refusées, puis une onde bleue qui sort du bouton et s'éteint, puis le repos. */
@Composable
private fun rememberAttention(): AttentionMotion {
    val transition = rememberInfiniteTransition(label = "attention")
    val shake = transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = ATTENTION_PERIOD_MILLIS
                RejectShakeDegrees.forEachIndexed { i, degrees -> degrees at i * REJECT_SHAKE_STEP_MILLIS }
                0f at ATTENTION_PERIOD_MILLIS
            },
        ),
        label = "shake",
    )
    val wave = transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = ATTENTION_PERIOD_MILLIS
                0f at 0
                0f at 200
                1f at 1800
                1f at ATTENTION_PERIOD_MILLIS
            },
        ),
        label = "wave",
    )
    return AttentionMotion(shake, wave)
}

private const val ATTENTION_PERIOD_MILLIS = 2000

/** Pas de la secousse, comme pour les stèles refusées. */
private const val REJECT_SHAKE_STEP_MILLIS = 20

/** Nombre de couches superposées de la lueur : plus il y en a, plus la décroissance est douce. */
private const val GLOW_LAYERS = 18

/**
 * Lueur dorée qui enveloppe la forme du bouton : le contour exact de [shape] est tracé en couches de plus en plus larges et de plus en plus
 * transparentes, uniquement à l'extérieur (le bouton n'est pas voilé). Elle monte, s'étale de quelques dp puis s'éteint ; un fin liseré
 * clair suit le bord. Non découpée par le bouton, elle sort de ses bords. Lue au dessin, le tracé est calculé une fois par taille.
 */
@Composable
private fun BoxScope.AttentionWave(progress: State<Float>, shape: Shape, color: Color) {
    Box(
        Modifier.matchParentSize().drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = (outline as? Outline.Generic)?.path ?: Path().apply { addOutline(outline) }
            val rim = lerp(color, Color.White, 0.55f)
            val reachMax = 18.dp.toPx()
            val rimWidth = 3.dp.toPx() // moitié intérieure masquée : 1,5 dp visibles
            onDrawBehind {
                val p = progress.value
                if (p <= 0f || p >= 1f) return@onDrawBehind
                // Montée et retombée en cloche (sin² : pente nulle aux deux bouts, aucun saut) ; la lueur s'étale en douceur en même temps
                val bell = sin(PI.toFloat() * p)
                val envelope = bell * bell
                val reach = reachMax * (0.5f + 0.5f * p * p * (3f - 2f * p))
                clipPath(path, clipOp = ClipOp.Difference) {
                    for (k in 1..GLOW_LAYERS) {
                        drawPath(
                            path,
                            color = color.copy(alpha = 0.07f * envelope),
                            style = Stroke(width = 2f * reach * k / GLOW_LAYERS, join = StrokeJoin.Round),
                        )
                    }
                    drawPath(path, color = rim.copy(alpha = 0.85f * envelope), style = Stroke(width = rimWidth, join = StrokeJoin.Round))
                }
            }
        },
    )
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
    lines: Int = 1,
) {
    Box(contentAlignment = Alignment.Center) {
        // Contour noir
        Text(
            text, color = Color.Black, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            maxLines = lines, softWrap = false, overflow = TextOverflow.Visible,
            style = TextStyle(drawStyle = Stroke(width = 4f, join = StrokeJoin.Round)),
        )
        // Texte rempli
        Text(
            text, color = fill, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            maxLines = lines, softWrap = false, overflow = TextOverflow.Visible,
        )
    }
}

/** Bouton rouge « ABANDON » (à relier à une confirmation côté écran). */
@Composable
fun AbandonButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    SlantedButton("ABANDON", onClick, SlantedVariant.DANGER, modifier, enabled = enabled, leaning = true)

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
    attention: Boolean = false,
    /** Ce qui empêche de jouer (deux lignes) : le bouton le dit à la place de « ACTION ! » et se désactive. */
    busyLabel: String? = null,
) {
    SlantedButton(
        text = busyLabel ?: "ACTION !",
        onClick = onClick,
        variant = SlantedVariant.ACTION,
        modifier = modifier,
        subtitle = "TOUR $turn/$maxTurns".takeIf { busyLabel == null },
        enabled = enabled && busyLabel == null,
        small = busyLabel != null,
        leaning = false,
        progress = progress,
        urgent = urgent,
        pulse = pulse,
        attention = attention,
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
