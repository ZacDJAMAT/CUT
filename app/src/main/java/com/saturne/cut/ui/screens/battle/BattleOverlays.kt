package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import kotlin.math.sin

/**
 * Annonce d'acte façon cinéma : extinction des lumières, projecteur en cône lumineux braqué sur l'écran et titre percutant.
 */
@Composable
internal fun CinemaActSpotlight(title: String, subtitle: String) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(targetValue = 1f, animationSpec = tween(1800, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .drawWithCache {
                val w = size.width
                val h = size.height

                // Flicker effet au démarrage, se stabilise ensuite
                val flicker = if (progress.value < 0.2f) {
                    sin(progress.value * 50f) * 0.5f + 0.5f
                } else 1f

                val intensity = if (progress.value > 0.8f) (1f - progress.value) * 5f else 1f
                val activeAlpha = (flicker * intensity).coerceIn(0f, 1f)

                // Le halo s'agrandit
                val spotRadius = (w * 0.7f) * (0.8f + 0.2f * progress.value)

                val spotBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF6D6).copy(alpha = 0.95f * activeAlpha),
                        Color(0x99FFE899).copy(alpha = 0.6f * activeAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(w / 2f, h / 2f),
                    radius = spotRadius,
                )

                onDrawBehind {
                    drawRect(spotBrush)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    val s = 0.8f + 0.3f * progress.value
                    scaleX = s
                    scaleY = s
                    // Le texte apparaît après le flicker et s'estompe à la fin
                    alpha = if (progress.value < 0.25f) 0f else if (progress.value > 0.8f) (1f - progress.value) * 5f else 1f
                }
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Contour noir
                Text(
                    text = title,
                    color = Color.Black,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(drawStyle = Stroke(width = 8f, join = StrokeJoin.Round)),
                )
                // Texte doré
                Text(
                    text = title,
                    color = BattleColors.Gold,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Box(
                Modifier
                    .width(220.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                BattleColors.CinemaChrome,
                                BattleColors.Gold,
                                BattleColors.CinemaChrome,
                                Color.Transparent,
                            )
                        )
                    )
            )
            Box(contentAlignment = Alignment.Center) {
                // Contour noir
                Text(
                    text = subtitle,
                    color = Color.Black,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 8.sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(drawStyle = Stroke(width = 6f, join = StrokeJoin.Round)),
                )
                // Texte blanc
                Text(
                    text = subtitle,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 8.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Annonce du dernier jour : plein écran, ~700 ms, sans bloquer le jeu (ignorée si animations réduites). */
@Composable
internal fun LastDayBanner() {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).graphicsLayer { alpha = (p.value * 2f).coerceIn(0f, 1f) },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.graphicsLayer { scaleX = 0.7f + 0.3f * p.value; scaleY = 0.7f + 0.3f * p.value }.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("DERNIER JOUR", color = BattleColors.Gold, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, softWrap = false)
            Text("Bonus des personnes renforcés", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}
