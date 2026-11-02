package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.BoosterPackTemplate
import com.saturne.cut.ui.components.BoosterStyle
import com.saturne.cut.ui.theme.toPalette
import kotlin.math.abs

@Composable
fun SealedBoosterPackView(
    glowRarity: CardRarity,
    isGodPack: Boolean,
    onTearOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = glowRarity.toPalette()
    val haptic = LocalHapticFeedback.current

    // Progression de la déchirure (de 0f à 1f)
    var tearProgress by remember { mutableFloatStateOf(0f) }

    // Animation de pulsation de l'aura lumineuse derrière le pack
    val infiniteTransition = rememberInfiniteTransition(label = "packGlow")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 280.dp, height = 440.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (tearProgress > 0.45f) {
                                onTearOpen()
                            } else {
                                tearProgress = 0f
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val delta = abs(dragAmount) / (size.width * 0.55f)
                            tearProgress = (tearProgress + delta).coerceIn(0f, 1f)
                            if (tearProgress > 0.15f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (tearProgress >= 0.95f) {
                                onTearOpen()
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onTearOpen()
                }
        ) {
            // Aura lumineuse pulsante derrière le paquet
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .scale(pulseScale + (tearProgress * 0.4f))
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.background.copy(alpha = 0.45f + tearProgress * 0.45f),
                                palette.accent.copy(alpha = 0.15f + tearProgress * 0.35f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            // Modèle de Booster Pack dynamique (Image de fond Cinema + Métal)
            BoosterPackTemplate(
                style = BoosterStyle.Silver,
                subtitle = "CINÉ ULTIMATE TEAM",
                modifier = Modifier.graphicsLayer {
                    rotationZ = (tearProgress * 3f)
                }
            )

            // Ligne de découpe / effraction visuelle lors de la déchirure du haut
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationX = tearProgress * 140f
                        translationY = -tearProgress * 50f
                        rotationZ = tearProgress * 18f
                        alpha = 1f - (tearProgress * 0.9f)
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (tearProgress > 0.02f) {
                        drawLine(
                            color = palette.accent.copy(alpha = 0.6f),
                            start = Offset(0f, size.height / 2),
                            end = Offset(size.width * tearProgress, size.height / 2),
                            strokeWidth = 4.dp.toPx()
                        )
                    }
                }
            }
        }

    }
}
