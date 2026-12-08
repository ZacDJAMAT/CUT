package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Champ de force de Sans pellicule, un bouclier de déflecteur de la saga : un liseré bleu qui respire un peu au-delà des bords de la carte, un voile bleuté
 * parsemé d'hexagones et un reflet qui la traverse de temps en temps. Il reste tant que la carte est en jeu (immunité aux effets de salle).
 * [deployDelayMs] > 0 : au rejeu du tour, il se déploie à cet instant de la scène (le liseré part plus large et se resserre dans un éclat) ;
 * 0 : il est déjà en place. Sans animations, il est fixe.
 */
internal const val FORCE_FIELD_DEPLOY_MS = 450

private val ShieldBlue = Color(0xFF4FB8FF)
private val ShieldPale = Color(0xFFD6F1FF)

@Composable
internal fun ForceField(motion: Boolean, corner: Dp, deployDelayMs: Int, modifier: Modifier = Modifier) {
    val deploying = motion && deployDelayMs > 0
    val deploy = remember { Animatable(if (deploying) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (deploying) {
            delay(deployDelayMs.toLong())
            deploy.animateTo(1f, tween(FORCE_FIELD_DEPLOY_MS, easing = FastOutSlowInEasing))
        }
    }
    val breath = if (motion) {
        rememberInfiniteTransition(label = "forceField").animateFloat(
            initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "forceFieldBreath",
        )
    } else null
    Box(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val dp1 = 1.dp.toPx()
            val cornerPx = corner.toPx()
            val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(cornerPx))) }
            val lattice = hexLattice(w, h)
            onDrawBehind {
                val d = deploy.value
                if (d <= 0f) return@onDrawBehind
                val phase = breath?.value ?: 0.25f
                val pulse = 0.72f + 0.28f * sin(phase * 2f * PI.toFloat())
                // Au déploiement, le liseré part plus large, s'éclaire en blanc et se resserre
                val grow = (1f - d) * 12f * dp1
                val rim = Color(
                    ShieldBlue.red + (ShieldPale.red - ShieldBlue.red) * (1f - d), ShieldBlue.green + (ShieldPale.green - ShieldBlue.green) * (1f - d),
                    ShieldBlue.blue + (ShieldPale.blue - ShieldBlue.blue) * (1f - d), 1f,
                )
                val outer = 2f * dp1 + grow
                drawRoundRect(
                    rim.copy(alpha = 0.9f * d * pulse), Offset(-outer, -outer), Size(w + 2f * outer, h + 2f * outer), CornerRadius(cornerPx + outer),
                    style = Stroke(1.6f * dp1),
                )
                val glow = 5f * dp1 + grow
                drawRoundRect(
                    ShieldBlue.copy(alpha = 0.22f * d * pulse), Offset(-glow, -glow), Size(w + 2f * glow, h + 2f * glow), CornerRadius(cornerPx + glow),
                    style = Stroke(3.2f * dp1),
                )
                clipPath(clip) {
                    drawRect(ShieldBlue.copy(alpha = 0.1f * d))
                    drawPath(lattice, ShieldPale.copy(alpha = 0.2f * d * (0.6f + 0.4f * pulse)), style = Stroke(0.8f * dp1))
                    // Reflet en biais qui traverse la carte, puis la laisse tranquille un moment
                    val sweep = (phase * 1.8f - 0.4f)
                    if (sweep in -0.3f..1.3f) {
                        val x = sweep * w
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, ShieldPale.copy(alpha = 0.3f * d), Color.Transparent),
                                Offset(x - 0.3f * w, 0f), Offset(x + 0.1f * w, h * 0.45f),
                            ),
                        )
                    }
                }
            }
        },
    )
}

/** Un pavage d'hexagones (sommets en haut et en bas) sur toute la carte, dessiné d'un seul tracé. */
private fun hexLattice(w: Float, h: Float): Path {
    val r = w / 4f
    val colStep = r * 1.5f
    val rowStep = r * 1.7320508f
    val path = Path()
    val cols = (w / colStep).toInt() + 2
    val rows = (h / rowStep).toInt() + 2
    for (c in -1 until cols) for (row in -1 until rows) {
        val cx = c * colStep
        val cy = row * rowStep + if (c % 2 != 0) rowStep / 2f else 0f
        for (k in 0 until 6) {
            val a0 = k * PI.toFloat() / 3f
            val a1 = (k + 1) * PI.toFloat() / 3f
            path.moveTo(cx + r * cos(a0), cy + r * sin(a0))
            path.lineTo(cx + r * cos(a1), cy + r * sin(a1))
        }
    }
    return path
}
