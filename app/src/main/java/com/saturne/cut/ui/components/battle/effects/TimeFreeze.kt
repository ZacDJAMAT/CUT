package com.saturne.cut.ui.components.battle.effects

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import com.saturne.cut.ui.components.battle.mythic.createMythicBrush
import com.saturne.cut.ui.components.battle.mythic.createMythicShader
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.exp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Temps figé, aux couleurs de Matrix : une pluie de code vert tombe sur l'écran, puis une onde part de la salle et fige tout sur son
 * passage (la pluie s'arrête en plein vol, comme le « bullet time »). La salle se couvre d'un verre vert, balayé d'une ligne de scan.
 */
const val TIME_FREEZE_MILLIS = 4400

/** La pluie tombe seule pendant ce temps (secondes), sans aucune onde visible : on a le temps de voir le code. */
private const val FREEZE_DELAY_SECONDS = 1.8f

/** Vitesse de l'onde de gel (hauteurs d'écran par seconde) ; les cartes de la salle se figent quand elle les atteint. */
private const val FREEZE_SPEED = 0.45f

/** Instant (ms) où l'onde atteint les cartes de la salle : leur cadre de givre apparaît à ce moment ([FrostOverlay]). */
const val TIME_FREEZE_CARD_MILLIS = 2250

/** Vert Matrix et sa variante claire. */
internal val MatrixGreen = Color(0xFF00FF41)
internal val MatrixPale = Color(0xFFB8FFC9)

/**
 * Shader AGSL du gel :
 * - pluie de code : colonnes de glyphes aléatoires dont une tête claire tombe en laissant une traîne ;
 * - onde de gel centrée sur la salle : le temps de la pluie s'arrête au passage du front (chaque pixel garde l'instant où l'onde l'a atteint) ;
 * - sur la salle figée, un voile vert, des bords lumineux, un grain de givre et une ligne de scan lente.
 * La pluie est atténuée au-dessus de la salle pour ne pas gêner la lecture des cartes. Rendu additif.
 */
private const val TIME_FREEZE_AGSL = """
uniform float2 size;
uniform float progress;
uniform float seconds;
uniform float2 center;
uniform float halfWidth;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 coord) {
    float2 uv = coord / size;
    float aspect = size.x / size.y;
    float2 q = float2((uv.x - center.x) * aspect, uv.y - center.y);
    float dist = length(q);

    // Onde de gel : le temps de chaque pixel s'arrête quand l'onde l'atteint
    float speed = $FREEZE_SPEED;
    float radius = max(seconds - $FREEZE_DELAY_SECONDS, 0.0) * speed;
    float arrive = $FREEZE_DELAY_SECONDS + dist / speed;
    float frozen = step(arrive, seconds);
    float localTime = min(seconds, arrive);

    // Pluie de code
    float cols = 26.0;
    float rows = cols / aspect;
    float2 g = float2(uv.x * cols, uv.y * rows);
    float col = floor(g.x);
    float row = floor(g.y);
    float fall = 0.12 + 0.18 * hash21(float2(col, 1.7));
    float head = fract(hash21(float2(col, 0.3)) + localTime * fall) * (rows + 14.0) - 14.0;
    float behind = head - g.y;
    float trail = behind >= 0.0 ? exp(-behind * 0.32) : 0.0;
    float2 cellPos = fract(g);
    float2 pix = floor(cellPos * float2(3.0, 5.0));
    float flicker = floor(localTime * 4.0 + hash21(float2(col, 5.0)) * 10.0);
    float bit = step(0.5, hash21(float2(col, row) + pix * 7.1 + flicker * 0.37));
    float inner = step(0.12, cellPos.x) * step(cellPos.x, 0.88) * step(0.1, cellPos.y) * step(cellPos.y, 0.9);
    float glyph = bit * inner;
    float isHead = step(behind, 1.0) * step(0.0, behind);

    // Salle figée : bandeau vertical autour de son centre
    float inRoom = 1.0 - smoothstep(halfWidth - 0.012, halfWidth + 0.012, abs(uv.x - center.x));
    float rain = glyph * trail * mix(1.0, 0.18, inRoom);

    // Anneau de l'onde, avec un halo large
    // L'onde reste cachée jusqu'à son départ, puis naît au centre de la salle
    float ringTime = max(seconds - $FREEZE_DELAY_SECONDS, 0.0);
    float appear = smoothstep($FREEZE_DELAY_SECONDS, $FREEZE_DELAY_SECONDS + 0.05, seconds);
    float ringFade = (1.0 - smoothstep(0.7, 1.5, radius)) * appear;
    float ring = exp(-pow((dist - radius) / 0.012, 2.0)) * ringFade;
    float halo = exp(-pow((dist - radius) / 0.07, 2.0)) * 0.35 * ringFade;

    // Lumière intense à l'intérieur de l'onde : un cœur éblouissant qui s'étale avec le cercle puis s'apaise
    float r = radius + 0.01;
    float body = 1.0 - smoothstep(r * 0.55, r, dist);
    float core = exp(-pow(dist / (r * 0.8 + 0.03), 2.0) * 1.5);
    float glowDecay = 0.08 + 0.92 * exp(-ringTime * 1.3);
    float light = (body * 0.7 + core * 0.9) * glowDecay * appear;
    float3 lightColor = mix(float3(0.3, 1.0, 0.5), float3(0.92, 1.0, 0.94), core);

    // Verre vert de la salle : voile, bords lumineux, grain de givre, ligne de scan
    float veil = inRoom * frozen * 0.09;
    float edgeGlow = exp(-pow((abs(uv.x - center.x) - halfWidth) / 0.006, 2.0)) * frozen * 0.8;
    float frost = hash21(floor(coord * 0.5)) * 0.07 * inRoom * frozen;
    float scan = exp(-pow((uv.y - fract(seconds * 0.35)) / 0.012, 2.0)) * inRoom * frozen * 0.5;

    float3 green = float3(0.0, 1.0, 0.25);
    float3 pale = float3(0.72, 1.0, 0.8);
    float fade = smoothstep(0.0, 0.04, progress) * (1.0 - smoothstep(0.85, 1.0, progress));
    float3 color = (green * rain * 0.75 + pale * rain * isHead * 0.9 + pale * ring + green * halo + lightColor * light * 1.2 + green * (veil + edgeGlow + frost) + pale * scan) * fade;
    float a = clamp(max(max(color.r, color.g), color.b), 0.0, 1.0);
    return half4(color, a);
}
"""

/**
 * Animation de Temps figé, plein écran, sans toucher. [centerX] : centre horizontal de la salle figée (0 à 1), [halfWidth] : sa demi-largeur
 * (fraction de la largeur de l'écran). Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites.
 * [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun TimeFreezeOverlay(centerX: Float, halfWidth: Float, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(TIME_FREEZE_MILLIS, easing = LinearEasing))
        }
    }
    val shader = remember { createMythicShader(TIME_FREEZE_AGSL) }
    Box(
        modifier.drawBehind {
            val p = frozenProgress ?: progress.value
            if (p <= 0f || p >= 1f || (frozenProgress == null && !motion)) return@drawBehind
            if (Build.VERSION.SDK_INT >= 33 && shader != null) drawFreezeShader(shader, p, centerX, halfWidth) else drawFreezeFallback(p, centerX, halfWidth)
        },
    ) {
        // Légende : elle apparaît quand l'onde a figé la salle, puis s'efface avec l'effet
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 104.dp)
                .graphicsLayer {
                    val p = frozenProgress ?: progress.value
                    alpha = if (motion || frozenProgress != null) (((p - 0.55f) / 0.07f).coerceIn(0f, 1f)) * (1f - ((p - 0.88f) / 0.07f).coerceIn(0f, 1f)) else 0f
                }
                .background(Color(0xCC001A05), RoundedCornerShape(10.dp))
                .border(1.dp, MatrixGreen.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("TEMPS FIGÉ", color = MatrixGreen, fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp, maxLines = 1)
            Text("Aucun dégât dans cette salle", color = MatrixPale, fontFamily = FontFamily.Monospace, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@RequiresApi(33)
private fun DrawScope.drawFreezeShader(shader: RuntimeShader, progress: Float, centerX: Float, halfWidth: Float) {
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("progress", progress)
    shader.setFloatUniform("seconds", progress * TIME_FREEZE_MILLIS / 1000f)
    shader.setFloatUniform("center", centerX, FREEZE_CENTER_Y)
    shader.setFloatUniform("halfWidth", halfWidth)
    drawRect(brush = createMythicBrush(shader)!!, blendMode = BlendMode.Plus)
}

/** Hauteur (fraction de l'écran) du centre des salles, d'où part l'onde. */
private const val FREEZE_CENTER_Y = 0.45f

/** Avant Android 13 : un anneau vert qui s'étend et le voile vert de la salle. */
private fun DrawScope.drawFreezeFallback(progress: Float, centerX: Float, halfWidth: Float) {
    val fade = (progress / 0.04f).coerceAtMost(1f) * (1f - ((progress - 0.85f) / 0.15f).coerceIn(0f, 1f))
    val seconds = progress * TIME_FREEZE_MILLIS / 1000f
    val radius = (seconds - FREEZE_DELAY_SECONDS).coerceAtLeast(0f) * FREEZE_SPEED * size.height
    val center = Offset(centerX * size.width, FREEZE_CENTER_Y * size.height)
    if (seconds >= FREEZE_DELAY_SECONDS) {
        // Lumière verte intense qui s'étale avec l'onde et s'apaise
        val glow = (0.08f + 0.92f * exp(-(seconds - FREEZE_DELAY_SECONDS) * 1.3f)) * fade
        drawCircle(
            Brush.radialGradient(listOf(MatrixPale.copy(alpha = 0.95f * glow), MatrixGreen.copy(alpha = 0.55f * glow), Color.Transparent), center, radius + 1f),
            radius + 1f, center, blendMode = BlendMode.Plus,
        )
        drawCircle(MatrixPale.copy(alpha = 0.8f * fade), radius, center, style = Stroke(size.height * 0.008f), blendMode = BlendMode.Plus)
    }
    val left = (centerX - halfWidth) * size.width
    val veilAlpha = ((progress * TIME_FREEZE_MILLIS - TIME_FREEZE_CARD_MILLIS) / 400f).coerceIn(0f, 1f) * 0.12f * fade
    drawRect(MatrixGreen.copy(alpha = veilAlpha), Offset(left, 0f), Size(halfWidth * 2f * size.width, size.height), blendMode = BlendMode.Plus)
}
