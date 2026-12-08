package com.saturne.cut.ui.components.battle.effects

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.mythic.createMythicBrush
import com.saturne.cut.ui.components.battle.mythic.createMythicShader
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

/**
 * Porte fermée, ambiance Psychose (Hitchcock, noir et blanc) : l'écran se vide de ses couleurs, la salle fermée reste seule dans la lumière,
 * des lames de lumière blanche balaient l'écran comme dans la scène de la douche, et un éclair claque quand le cadenas se ferme
 * ([CHAIN_SLAM_MILLIS], les chaînes sont dessinées par [RoomChains]).
 */
const val PSYCHOSE_MILLIS = 3200

private const val SLAM_SECONDS = CHAIN_SLAM_MILLIS / 1000f

/**
 * Shader AGSL, rendu normal (il assombrit et éclaire) :
 * - le plateau est assombri hors de la salle fermée, avec une vignette sur les bords ;
 * - trois lames de lumière blanche obliques balaient l'écran au début ;
 * - un éclair blanc au claquement du cadenas ;
 * - un grain de pellicule qui scintille.
 */
private const val PSYCHOSE_AGSL = """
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
    float ramp = smoothstep(0.0, 0.12, progress) * (1.0 - smoothstep(0.88, 1.0, progress));

    // Obscurité : hors de la salle fermée, et vignette sur les bords
    float inRoom = 1.0 - smoothstep(halfWidth - 0.01, halfWidth + 0.06, abs(uv.x - center.x));
    float vignette = smoothstep(0.25, 0.95, length((uv - 0.5) * float2(1.0, 1.3))) * 0.7;
    // Projecteur : la salle fermée est éclairée d'en haut, comme sous une lampe nue, avec un léger vacillement
    float lamp = exp(-pow((uv.x - center.x) / (halfWidth * 1.3), 2.0)) * (0.85 + 0.15 * sin(seconds * 31.0 + hash21(float2(floor(seconds * 12.0), 3.0)) * 6.0));
    float flicker = 1.0 - 0.35 * step(0.9, hash21(float2(floor(seconds * 18.0), 7.0))) * (1.0 - smoothstep(0.5, 0.9, progress));
    float dark = (0.8 * (1.0 - inRoom) + 0.25 * inRoom * (1.0 - lamp) + vignette) * ramp * flicker;

    // Lames de lumière blanche (scène de la douche), au début seulement
    float slant = uv.x + uv.y * 0.35;
    float blades = 0.0;
    for (int k = 0; k < 5; k++) {
        float c = fract(seconds * 0.9 + float(k) * 0.21) * 1.7 - 0.3;
        float w = 0.010 + 0.006 * float(k % 2);
        blades += exp(-pow((slant - c) / w, 2.0));
    }
    blades *= (1.0 - smoothstep(0.26, 0.45, progress)) * 0.85;

    // Éclair au claquement du cadenas
    float flash = exp(-pow((seconds - $SLAM_SECONDS) / 0.09, 2.0)) * 0.75;

    // Grain de pellicule
    float grain = hash21(floor(coord * 0.6) + floor(seconds * 24.0)) * 0.12 * ramp;

    float light = clamp(blades * ramp + flash + grain, 0.0, 1.0);
    float a = clamp(dark + light, 0.0, 1.0);
    return half4(float3(light), a);
}
"""

/**
 * Ambiance noir et blanc de Porte fermée, plein écran, sans toucher. [centerX] et [halfWidth] : la salle fermée (fractions de la largeur).
 * [mine] : la capacité est de votre camp (la légende dit qui ne peut plus poser). Se rejoue à chaque changement de [key] ;
 * ne montre rien en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun PsychoseOverlay(
    centerX: Float, halfWidth: Float, mine: Boolean, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(PSYCHOSE_MILLIS, easing = LinearEasing))
        }
    }
    val shader = remember { createMythicShader(PSYCHOSE_AGSL) }
    Box(
        modifier.drawBehind {
            val p = frozenProgress ?: progress.value
            if (p <= 0f || p >= 1f || (frozenProgress == null && !motion)) return@drawBehind
            if (Build.VERSION.SDK_INT >= 33 && shader != null) drawPsychoseShader(shader, p, centerX, halfWidth) else drawPsychoseFallback(p, centerX, halfWidth)
        },
    ) {
        // Légende : elle apparaît après le claquement du cadenas, puis s'efface avec l'effet
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 104.dp)
                .graphicsLayer {
                    val p = frozenProgress ?: progress.value
                    alpha = if (motion || frozenProgress != null) ((p - 0.32f) / 0.07f).coerceIn(0f, 1f) * (1f - ((p - 0.88f) / 0.07f).coerceIn(0f, 1f)) else 0f
                }
                .background(Color(0xE6000000), RoundedCornerShape(4.dp))
                .border(1.dp, Color.White, RoundedCornerShape(4.dp))
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("PORTE FERMÉE", color = Color.White, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, maxLines = 1)
            Text(
                if (mine) "L'adversaire ne peut plus poser ici" else "Vous ne pouvez plus poser ici",
                color = Color(0xFFD7D9DD), fontFamily = FontFamily.Serif, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1,
            )
        }
    }
}

@RequiresApi(33)
private fun DrawScope.drawPsychoseShader(shader: RuntimeShader, progress: Float, centerX: Float, halfWidth: Float) {
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("progress", progress)
    shader.setFloatUniform("seconds", progress * PSYCHOSE_MILLIS / 1000f)
    shader.setFloatUniform("center", centerX, 0.5f)
    shader.setFloatUniform("halfWidth", halfWidth)
    drawRect(brush = createMythicBrush(shader)!!)
}

/** Avant Android 13 : un voile noir hors de la salle fermée, et l'éclair du cadenas. */
private fun DrawScope.drawPsychoseFallback(progress: Float, centerX: Float, halfWidth: Float) {
    val ramp = (progress / 0.12f).coerceAtMost(1f) * (1f - ((progress - 0.88f) / 0.12f).coerceIn(0f, 1f))
    val veil = Color.Black.copy(alpha = 0.55f * ramp)
    val left = (centerX - halfWidth) * size.width
    val right = (centerX + halfWidth) * size.width
    drawRect(veil, Offset.Zero, Size(left, size.height))
    drawRect(veil, Offset(right, 0f), Size(size.width - right, size.height))
    val sinceSlam = progress * PSYCHOSE_MILLIS - CHAIN_SLAM_MILLIS
    if (sinceSlam in 0f..120f) drawRect(Color.White.copy(alpha = 0.4f * (1f - sinceSlam / 120f)))
}

/**
 * Retire les couleurs de ce qui est dessiné dessous, à hauteur de [amount] (0 : couleurs d'origine, 1 : noir et blanc). Sans effet avant Android 12.
 * [amount] est lu au dessin : une animation n'entraîne aucune recomposition.
 */
internal fun Modifier.desaturate(amount: () -> Float): Modifier =
    if (Build.VERSION.SDK_INT < 31) this else graphicsLayer {
        val a = amount()
        renderEffect = if (a <= 0.001f) null else saturationEffect(1f - a)
    }

@RequiresApi(31)
private fun saturationEffect(saturation: Float) =
    RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })).asComposeRenderEffect()
