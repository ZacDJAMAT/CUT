package com.saturne.cut.ui.components.battle.effects

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.saturne.cut.ui.components.battle.mythic.createMythicBrush
import com.saturne.cut.ui.components.battle.mythic.createMythicShader
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.sin

/**
 * Vague 3D, aux couleurs d'Avatar (Pandora la nuit) : une vague de lumière bioluminescente traverse l'écran de gauche à droite,
 * réveille des spores lumineuses sur son passage et laisse un réseau de veines cyan. Les bonus de bonus jaillissent sur chaque
 * carte au moment où le front passe ([pandoraArrivalMillis]).
 */
const val PANDORA_WAVE_MILLIS = 2400

/** Position du front (0 = bord gauche, 1 = bord droit) à l'avancement [progress] : il part avant l'écran et finit après. */
private fun pandoraFront(progress: Float) = progress * 1.3f - 0.15f

/** Instant (ms) où le front atteint la position horizontale [fraction] de l'écran (0 à 1) : sert à caler les bonus des cartes. */
fun pandoraArrivalMillis(fraction: Float): Int = (((fraction + 0.15f) / 1.3f).coerceIn(0f, 1f) * PANDORA_WAVE_MILLIS).toInt()

/**
 * Shader AGSL de la vague :
 * - un front lumineux ondulé (cœur menthe, halo cyan) ;
 * - derrière lui, une brume bleu-violet et des veines qui coulent, comme les racines lumineuses de l'Arbre des Âmes ;
 * - des spores flottantes (esprits de l'arbre) qui s'allument à son passage, montent en scintillant puis s'éteignent.
 * La vague est pleine sur le camp concerné, plus discrète sur l'autre. Rendu additif.
 */
private const val PANDORA_WAVE_AGSL = """
uniform float2 size;
uniform float progress;
uniform float seconds;
uniform float lower;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 coord) {
    float2 uv = coord / size;
    float aspect = size.x / size.y;

    // Camp concerné : moitié basse (le nôtre) ou haute (adverse)
    float side = mix(1.0 - smoothstep(0.3, 0.6, uv.y), smoothstep(0.4, 0.7, uv.y), lower);
    float weight = 0.3 + 0.7 * side;

    // Front ondulé : négatif derrière lui (à gauche)
    float front = progress * 1.3 - 0.15;
    float curve = 0.035 * sin(uv.y * 9.0 + seconds * 6.0) + 0.015 * sin(uv.y * 23.0 - seconds * 10.0);
    float edge = uv.x - (front + curve);
    float core = exp(-edge * edge / 0.0006);
    float aura = exp(-edge * edge / 0.012);
    float behind = (1.0 - smoothstep(0.0, 0.02, edge)) * smoothstep(-0.45, 0.0, edge);

    // Veines lumineuses qui coulent derrière le front
    float flow = uv.y * 38.0 + sin(uv.x * 14.0 + seconds * 3.0) * 2.2;
    float veins = pow(1.0 - abs(sin(flow)), 10.0) * behind;

    // Spores : une par cellule au plus, qui monte et scintille, allumée après le passage du front
    float2 g = float2(uv.x * aspect, uv.y) * 16.0;
    g.y += seconds * 1.6;
    float2 cell = floor(g);
    float2 local = fract(g) - 0.5;
    float2 jitter = float2(hash21(cell) - 0.5, hash21(cell + 7.3) - 0.5) * 0.5;
    float present = step(0.55, hash21(cell + 3.1));
    float twinkle = 0.5 + 0.5 * sin(seconds * 5.0 + hash21(cell) * 40.0);
    float dist = length(local - jitter);
    float spore = exp(-dist * dist * 120.0) * present * twinkle;
    float cellX = (cell.x + 0.5) / (16.0 * aspect);
    float awake = smoothstep(0.0, 0.08, front + curve - cellX) * (1.0 - smoothstep(0.25, 0.7, front - cellX));

    float3 mint = float3(0.55, 1.0, 0.85);
    float3 cyan = float3(0.15, 0.9, 1.0);
    float3 teal = float3(0.0, 0.55, 0.75);
    float3 violet = float3(0.55, 0.35, 1.0);
    float fade = smoothstep(0.0, 0.05, progress) * (1.0 - smoothstep(0.8, 1.0, progress));
    float3 col = (mint * core * 1.3 + cyan * aura * 0.35 + mix(teal, violet, uv.y) * behind * 0.18 + cyan * veins * 0.7 + mint * spore * awake * 1.6) * weight * fade;
    float a = clamp(max(max(col.r, col.g), col.b), 0.0, 1.0);
    return half4(col, a);
}
"""

private val PandoraMint = Color(0xFF8CFFDB)
private val PandoraCyan = Color(0xFF26E6FF)
private val PandoraViolet = Color(0xFF8C59FF)

/**
 * Vague de lumière de Vague 3D, plein écran, sans toucher. [lower] : la vague est pleine sur la moitié basse (capacité de votre camp) ou haute
 * (capacité adverse). Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites.
 * [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun PandoraWaveOverlay(lower: Boolean, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(PANDORA_WAVE_MILLIS, easing = LinearEasing))
        }
    }
    val shader = remember { createMythicShader(PANDORA_WAVE_AGSL) }
    Box(
        modifier.drawBehind {
            val p = frozenProgress ?: progress.value
            if (p <= 0f || p >= 1f || (frozenProgress == null && !motion)) return@drawBehind
            if (Build.VERSION.SDK_INT >= 33 && shader != null) drawPandoraShader(shader, p, lower) else drawPandoraFallback(p, lower)
        },
    )
}

@RequiresApi(33)
private fun DrawScope.drawPandoraShader(shader: RuntimeShader, progress: Float, lower: Boolean) {
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("progress", progress)
    shader.setFloatUniform("seconds", progress * PANDORA_WAVE_MILLIS / 1000f)
    shader.setFloatUniform("lower", if (lower) 1f else 0f)
    drawRect(brush = createMythicBrush(shader)!!, blendMode = BlendMode.Plus)
}

/** Avant Android 13 : un front cyan dégradé qui balaie l'écran, avec sa traîne bleu-violet. */
private fun DrawScope.drawPandoraFallback(progress: Float, lower: Boolean) {
    val fade = (progress / 0.05f).coerceAtMost(1f) * (1f - ((progress - 0.8f) / 0.2f).coerceIn(0f, 1f))
    val x = pandoraFront(progress) * size.width
    val trail = size.width * 0.4f
    val top = if (lower) size.height * 0.35f else 0f
    val bottom = if (lower) size.height else size.height * 0.65f
    val wobble = sin(progress * 40f) * size.width * 0.01f
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, PandoraViolet.copy(alpha = 0.25f * fade), PandoraCyan.copy(alpha = 0.7f * fade), PandoraMint.copy(alpha = fade), Color.Transparent),
            startX = x - trail + wobble, endX = x + size.width * 0.03f + wobble,
        ),
        topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(size.width, bottom - top),
        blendMode = BlendMode.Plus,
    )
}
