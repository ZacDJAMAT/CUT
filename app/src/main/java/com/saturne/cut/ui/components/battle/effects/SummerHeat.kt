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
import com.saturne.cut.ui.components.battle.board.IMPACT_DELAY_MILLIS
import com.saturne.cut.ui.components.battle.mythic.createMythicBrush
import com.saturne.cut.ui.components.battle.mythic.createMythicShader
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

/**
 * Sortie estivale : un soleil se lève au bord du camp qui déclenche la capacité, puis une vague de chaleur balaie tout l'écran
 * vers le camp adverse. Les dégâts des cartes touchées arrivent avec le front ([IMPACT_DELAY_MILLIS]).
 */
const val SUMMER_HEAT_MILLIS = 2200

/**
 * Shader AGSL de la vague de chaleur :
 * - un soleil à moitié sorti du bord (disque brûlant, couronne, rayons qui tournent) qui monte puis s'éteint ;
 * - un front orangé et ondulé qui avance d'un bord à l'autre ;
 * - derrière le front, une brume rouge-orangé striée de filets verticaux qui scintillent comme l'air au-dessus du bitume.
 * Rendu additif : il n'assombrit jamais le plateau.
 */
private const val SUMMER_HEAT_AGSL = """
uniform float2 size;
uniform float progress;
uniform float seconds;
uniform float down;

half4 main(float2 coord) {
    float2 uv = coord / size;
    float aspect = size.x / size.y;
    float along = down > 0.0 ? uv.y : 1.0 - uv.y;

    // Front de chaleur, ondulé
    float front = progress * 1.3 - 0.05;
    float wobble = 0.018 * sin(uv.x * 18.0 + seconds * 7.0) + 0.012 * sin(uv.x * 41.0 - seconds * 11.0);
    float edge = along - (front + wobble);
    float band = exp(-edge * edge / 0.0016);

    // Brume derrière le front, avec filets verticaux qui tremblent
    float behind = smoothstep(-0.5, 0.0, edge) * (1.0 - smoothstep(0.0, 0.03, edge));
    float shimmer = 0.55 + 0.45 * sin(uv.x * 60.0 + sin(along * 25.0 - seconds * 12.0) * 2.5);

    // Soleil à moitié sorti du bord de départ
    float2 c = float2(0.5 * aspect, down > 0.0 ? -0.04 : 1.04);
    float2 p = float2(uv.x * aspect, uv.y) - c;
    float r = length(p);
    float rise = smoothstep(0.0, 0.22, progress) * (1.0 - smoothstep(0.55, 0.95, progress));
    float disc = 1.0 - smoothstep(0.10, 0.13, r);
    float corona = exp(-r * r * 9.0);
    float rays = 0.5 + 0.5 * sin(atan(p.y, p.x) * 16.0 + seconds * 1.2);
    float sun = (disc * 1.2 + corona * 0.8 + rays * exp(-r * 2.4) * 0.5) * rise;

    float3 hot = float3(1.0, 0.78, 0.38);
    float3 orange = float3(1.0, 0.42, 0.14);
    float3 red = float3(0.85, 0.12, 0.08);
    float fade = smoothstep(0.0, 0.05, progress) * (1.0 - smoothstep(0.78, 1.0, progress));
    float3 col = (hot * sun + orange * band * 1.1 + mix(red, orange, shimmer) * behind * shimmer * 0.32) * fade;
    float a = clamp(max(max(col.r, col.g), col.b), 0.0, 1.0);
    return half4(col, a);
}
"""

private val SunHot = Color(0xFFFFC761)
private val SunOrange = Color(0xFFFF6B24)

/**
 * Vague de chaleur de Sortie estivale, plein écran, sans toucher. [fromTop] : le soleil se lève en haut (la capacité est la vôtre, la vague
 * descend vers le camp adverse) ou en bas (capacité adverse). Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites.
 * [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun SummerHeatOverlay(fromTop: Boolean, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SUMMER_HEAT_MILLIS, easing = LinearEasing))
        }
    }
    val shader = remember { createMythicShader(SUMMER_HEAT_AGSL) }
    Box(
        modifier.drawBehind {
            val p = frozenProgress ?: progress.value
            if (p <= 0f || p >= 1f || (frozenProgress == null && !motion)) return@drawBehind
            if (Build.VERSION.SDK_INT >= 33 && shader != null) drawSummerShader(shader, p, fromTop) else drawSummerFallback(p, fromTop)
        },
    )
}

@RequiresApi(33)
private fun DrawScope.drawSummerShader(shader: RuntimeShader, progress: Float, fromTop: Boolean) {
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("progress", progress)
    shader.setFloatUniform("seconds", progress * SUMMER_HEAT_MILLIS / 1000f)
    shader.setFloatUniform("down", if (fromTop) 1f else -1f)
    drawRect(brush = createMythicBrush(shader)!!, blendMode = BlendMode.Plus)
}

/** Avant Android 13 : un dégradé orangé qui avance et un soleil en halo radial. */
private fun DrawScope.drawSummerFallback(progress: Float, fromTop: Boolean) {
    val fade = (progress / 0.05f).coerceAtMost(1f) * (1f - ((progress - 0.78f) / 0.22f).coerceIn(0f, 1f))
    val front = (progress * 1.3f - 0.05f) * size.height
    val y = if (fromTop) front else size.height - front
    val tail = if (fromTop) y - size.height * 0.4f else y + size.height * 0.4f
    val bright = SunOrange.copy(alpha = 0.55f * fade)
    drawRect(
        brush = if (fromTop) Brush.verticalGradient(listOf(Color.Transparent, bright), startY = tail, endY = y)
        else Brush.verticalGradient(listOf(bright, Color.Transparent), startY = y, endY = tail),
        blendMode = BlendMode.Plus,
    )
    val rise = (progress / 0.22f).coerceAtMost(1f) * (1f - ((progress - 0.55f) / 0.4f).coerceIn(0f, 1f))
    drawRect(
        brush = Brush.radialGradient(
            listOf(SunHot.copy(alpha = 0.9f * rise), Color.Transparent),
            center = Offset(size.width / 2f, if (fromTop) 0f else size.height), radius = size.height * 0.4f,
        ),
        blendMode = BlendMode.Plus,
    )
}
