package com.saturne.cut.ui.components.battle

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Clap de cinéma 3D stylisé : équivalent cinéphile du Cube Cosmique de Marvel Snap.
 * Flotte doucement au centre supérieur de l'arène de combat avec l'inscription « Clap! ».
 */
@Composable
fun ClapBadge(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    onClick: () -> Unit = {},
) {
    val motion = rememberMotionEnabled()
    val transition = rememberInfiniteTransition(label = "clap_float")
    val floatY by transition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "float_y",
    )
    val tiltZ by transition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tilt_z",
    )

    val textMeasurer = rememberTextMeasurer()
    val source = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Clap de cinéma 3D : Clap!" }
            .graphicsLayer {
                if (motion) {
                    translationY = floatY * density
                    rotationZ = tiltZ
                    cameraDistance = 12f * density
                    rotationX = 8f
                }
            }
            .clickable(
                interactionSource = source,
                indication = ripple(bounded = false, radius = size / 1.5f),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height

            // 1. Halo lumineux arrière (inspiration Marvel Snap Cube & Booster CUT)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BattleColors.CinemaAmberGlow.copy(alpha = 0.45f),
                        BattleColors.CinemaAmber.copy(alpha = 0.20f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * 0.65f,
                ),
            )

            // 2. Corps du clap (partie inférieure rectangulaire biseautée)
            val bodyTop = h * 0.36f
            val bodyHeight = h * 0.58f
            val bodyWidth = w * 0.88f
            val bodyLeft = (w - bodyWidth) / 2f
            val bodyRadius = 5.dp.toPx()

            // Ombre portée 3D
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.65f),
                topLeft = Offset(bodyLeft + 2.dp.toPx(), bodyTop + 3.dp.toPx()),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
            )

            // Dégradé métallique sombre du corps
            val bodyBrush = Brush.verticalGradient(
                colors = listOf(
                    BattleColors.CinemaPetrolLight,
                    BattleColors.CinemaPetrol,
                    Color(0xFF040A0E),
                ),
                startY = bodyTop,
                endY = bodyTop + bodyHeight,
            )
            drawRoundRect(
                brush = bodyBrush,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
            )

            // Contour chromé biseauté
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        BattleColors.CinemaChrome,
                        BattleColors.CinemaSilverDark,
                        BattleColors.CinemaSilver,
                    ),
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
                style = Stroke(width = 1.5.dp.toPx()),
            )

            // 3. Texte « Clap! » gravé en or / chrome feutré
            drawClapText(textMeasurer, bodyLeft, bodyTop, bodyWidth, bodyHeight)

            // 4. Bras inférieur fixe de la charnière
            val barHeight = h * 0.12f
            drawStripedBar(
                left = bodyLeft,
                top = bodyTop,
                width = bodyWidth,
                height = barHeight,
                stripeCount = 5,
            )

            // 5. Bras supérieur articulé (ouvert à ~18° pour l'effet 3D réaliste)
            rotate(
                degrees = -18f,
                pivot = Offset(bodyLeft + 4.dp.toPx(), bodyTop + barHeight / 2f),
            ) {
                drawStripedBar(
                    left = bodyLeft,
                    top = bodyTop - barHeight * 0.95f,
                    width = bodyWidth,
                    height = barHeight,
                    stripeCount = 5,
                )
            }

            // 6. Vis / Pivot métallique en haut à gauche
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, BattleColors.CinemaSilver, Color.Black),
                    center = Offset(bodyLeft + 5.dp.toPx(), bodyTop + 1.dp.toPx()),
                    radius = 3.5.dp.toPx(),
                ),
                radius = 3.2.dp.toPx(),
                center = Offset(bodyLeft + 5.dp.toPx(), bodyTop + 1.dp.toPx()),
            )
        }
    }
}

/** Dessine une barre zébrée cinéma (bandes argentées et sombres alternées). */
private fun DrawScope.drawStripedBar(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    stripeCount: Int,
) {
    // Fond sombre
    drawRoundRect(
        color = BattleColors.CinemaPetrol,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )

    // Bandes diagonales chromées
    val segmentWidth = width / stripeCount
    for (i in 0 until stripeCount step 2) {
        val path = Path().apply {
            val startX = left + i * segmentWidth
            moveTo(startX, top + height)
            lineTo(startX + segmentWidth * 0.55f, top)
            lineTo(startX + segmentWidth * 1.05f, top)
            lineTo(startX + segmentWidth * 0.50f, top + height)
            close()
        }
        drawPath(path, color = BattleColors.CinemaSilver)
    }

    // Contour fin argenté
    drawRoundRect(
        color = BattleColors.CinemaChrome.copy(alpha = 0.8f),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )
}

/** Dessine le mot « Clap! » au centre du corps avec un style relief. */
private fun DrawScope.drawClapText(
    textMeasurer: TextMeasurer,
    bodyLeft: Float,
    bodyTop: Float,
    bodyWidth: Float,
    bodyHeight: Float,
) {
    val textStyle = TextStyle(
        color = BattleColors.Gold,
        fontSize = 11.sp,
        fontWeight = FontWeight.Black,
        fontFamily = FontFamily.SansSerif,
    )
    val textLayoutResult = textMeasurer.measure("Clap!", textStyle)
    val textX = bodyLeft + (bodyWidth - textLayoutResult.size.width) / 2f
    val textY = bodyTop + (bodyHeight - textLayoutResult.size.height) / 2f + 5.dp.toPx()

    // Ombre du texte (effet 3D gravé)
    drawText(
        textLayoutResult = textLayoutResult,
        topLeft = Offset(textX + 1.dp.toPx(), textY + 1.dp.toPx()),
        color = Color.Black.copy(alpha = 0.85f),
    )
    // Texte doré principal
    drawText(
        textLayoutResult = textLayoutResult,
        topLeft = Offset(textX, textY),
        color = BattleColors.Gold,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0B1920, name = "ClapBadge 3D Preview")
@Composable
private fun ClapBadgePreview() {
    Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
        ClapBadge(size = 64.dp)
    }
}
