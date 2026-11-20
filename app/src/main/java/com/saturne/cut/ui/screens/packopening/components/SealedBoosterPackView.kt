package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.BoosterPackTemplate
import com.saturne.cut.ui.components.BoosterStyle
import com.saturne.cut.ui.theme.toPalette

@Composable
fun SealedBoosterPackView(
    glowRarity: CardRarity,
    onTearOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = glowRarity.toPalette()

    // Animation de pulsation de l'aura lumineuse derrière le pack
    val infiniteTransition = rememberInfiniteTransition(label = "packGlow")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 280.dp, height = 440.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTearOpen
                )
        ) {
            // Aura lumineuse pulsante derrière le paquet
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .scale(pulseScale)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.background.copy(alpha = 0.45f),
                                palette.accent.copy(alpha = 0.15f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            // Modèle de Booster Pack dynamique (Image de fond Cinema + Métal)
            BoosterPackTemplate(style = BoosterStyle.Silver, subtitle = "CINÉ ULTIMATE TEAM")
        }
    }
}
