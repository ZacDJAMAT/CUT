package com.saturne.cut.ui.components.battle.board

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas

/**
 * Durée de l'explosion, en millisecondes : les particules partent vite, puis flottent avant de s'éteindre. Publique : la
 * mise attend la fin du Clap! avant de recevoir les billets.
 */
const val CLAP_BURST_MS = 2400
private const val BURST_COUNT = 36

/** Part de l'explosion pendant laquelle la lueur du clap brille. */
private const val GLOW_SHARE = 0.3f

/**
 * Shader AGSL de la lueur du clap : un cœur blanc brûlé, un halo à chute douce, et des rayons de lumière effilés
 * qui tournent lentement en sens inverse. Pas de plateau ni de bord net. Un bruit léger par pixel (dithering)
 * casse les paliers que ferait un dégradé 8 bits. Prévu pour un mélange additif (BlendMode.Plus).
 */
private const val GLOW_AGSL = """
uniform float2 origin;
uniform float radius;       // rayon de la lueur, en pixels
uniform float intensity;    // éclat global : dépasse 1 au pic pour éblouir
uniform float spin;         // rotation des rayons, en radians

float hash(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

half4 main(float2 fragCoord) {
    float2 d = fragCoord - origin;
    float x = length(d) / radius;           // 0 au centre, 1 au bord
    if (x >= 1.0) {
        return half4(0.0);
    }
    float edge = 1.0 - smoothstep(0.55, 1.0, x);
    float core = exp(-x * x * 90.0);                 // cœur éblouissant
    float halo = edge / (1.0 + 14.0 * x * x);        // chute douce et longue

    // Rayons effilés : deux gerbes qui tournent en sens inverse, plus fortes près du centre
    float ang = atan(d.y, d.x);
    float rays1 = pow(abs(sin(ang * 6.0 + spin)), 12.0);
    float rays2 = pow(abs(sin(ang * 4.0 - spin * 0.7 + 1.3)), 18.0);
    float rays = (rays1 + 0.6 * rays2) * exp(-x * 2.4) * edge;

    float lum = (core * 1.6 + halo * 0.9 + rays * 0.8) * intensity;

    // Blanc brûlé au centre, or en s'éloignant
    float3 white = float3(1.0, 0.97, 0.9);
    float3 gold = float3(1.0, 0.78, 0.3);
    float3 col = mix(gold, white, clamp(core * 1.5 + halo * 0.5, 0.0, 1.0));

    float noise = (fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
    float a = clamp(lum + noise, 0.0, 1.0);
    // Prémultiplié : la couleur ne dépasse jamais l'alpha
    return half4(half3(min(clamp(col * a + noise, 0.0, 1.0), float3(a))), half(a));
}
"""

/** Côté du sprite des particules, en pixels : dessiné une seule fois puis réutilisé pour chaque particule. */
private const val SPRITE_PX = 96

private val SparkleGold = Color(0xFFFFC83D)
private val SparklePale = Color(0xFFFFF4C9)

/** Réglages des particules, tirés une seule fois : le dessin ne fait ensuite aucune allocation. */
private class BurstParticles {
    val angle = FloatArray(BURST_COUNT)        // direction du départ, vers le bas de l'écran
    val speed = FloatArray(BURST_COUNT)        // part de la diagonale de l'écran parcourue
    val delay = FloatArray(BURST_COUNT)        // départ légèrement décalé
    val size = FloatArray(BURST_COUNT)         // taille relative
    val drop = FloatArray(BURST_COUNT)         // lente retombée
    val wobbleAmp = FloatArray(BURST_COUNT)    // amplitude de la flottaison, en dp
    val wobblePhase = FloatArray(BURST_COUNT)  // phase de départ de la flottaison et du scintillement
    val wobbleFreq = FloatArray(BURST_COUNT)   // vitesse de la flottaison, en radians sur toute la vie

    init {
        val random = Random(7)
        val twoPi = (2.0 * PI).toFloat()
        for (i in 0 until BURST_COUNT) {
            // Le clap est en haut de l'écran : tout part vers le bas, réparti régulièrement avec un léger désordre
            val spread = (i * 0.618034f + random.nextFloat() * 0.15f) % 1f
            angle[i] = (0.04f + 0.92f * spread) * PI.toFloat()
            speed[i] = 0.3f + 0.7f * random.nextFloat()
            delay[i] = random.nextFloat() * 0.1f
            size[i] = 0.6f + 0.9f * random.nextFloat()
            drop[i] = 0.4f + random.nextFloat()
            wobbleAmp[i] = 5f + 7f * random.nextFloat()
            wobblePhase[i] = random.nextFloat() * twoPi
            wobbleFreq[i] = twoPi * (1.2f + 1.3f * random.nextFloat())
        }
    }
}

/**
 * Particule lumineuse du clap pré-dessinée : cœur brillant, halo doux et croix de reflets,
 * comme les particules qui entourent le clap. Un seul bitmap, dessiné autant de fois que nécessaire.
 */
private fun buildSprite(): ImageBitmap {
    val side = SPRITE_PX.toFloat()
    val bitmap = ImageBitmap(SPRITE_PX, SPRITE_PX)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(bitmap), Size(side, side)) {
        val c = Offset(side / 2f, side / 2f)
        val r = side / 2f
        // Cœur et halo : les derniers tons gardent la teinte, seul l'alpha tombe à 0 (pas de frange sombre)
        drawCircle(
            brush = Brush.radialGradient(
                0f to SparklePale,
                0.1f to SparklePale.copy(alpha = 0.9f),
                0.3f to SparkleGold.copy(alpha = 0.45f),
                1f to SparkleGold.copy(alpha = 0f),
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
        // Croix de reflets, fines et effilées vers les pointes
        val half = r * 0.96f
        val thick = r * 0.07f
        val fade = SparklePale.copy(alpha = 0f)
        drawPath(
            Path().apply {
                moveTo(c.x - half, c.y)
                lineTo(c.x, c.y - thick)
                lineTo(c.x + half, c.y)
                lineTo(c.x, c.y + thick)
                close()
            },
            brush = Brush.horizontalGradient(listOf(fade, SparklePale, fade), startX = c.x - half, endX = c.x + half),
        )
        drawPath(
            Path().apply {
                moveTo(c.x, c.y - half)
                lineTo(c.x + thick, c.y)
                lineTo(c.x, c.y + half)
                lineTo(c.x - thick, c.y)
                close()
            },
            brush = Brush.verticalGradient(listOf(fade, SparklePale, fade), startY = c.y - half, endY = c.y + half),
        )
    }
    return bitmap
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Explosion de particules lumineuses qui part de [origin] (en coordonnées racine) à chaque nouvelle valeur de
 * [trigger] : une lueur jaillit du clap, puis les particules envahissent l'écran, flottent et s'éteignent.
 * N'intercepte aucun toucher. Rien n'est dessiné quand les animations sont réduites.
 */
@Composable
fun ClapBurstOverlay(trigger: Int, origin: Offset, modifier: Modifier = Modifier) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }   // 1 = au repos, rien n'est dessiné
    val particles = remember { BurstParticles() }
    val sprite = remember { buildSprite() }
    val glowShader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(GLOW_AGSL) else null }
    val glowBrush = remember(glowShader) {
        if (Build.VERSION.SDK_INT >= 33) glowShader?.let { ShaderBrush(it) } else null
    }
    // Le canvas n'occupe pas forcément toute la fenêtre : on convertit l'origine en coordonnées locales
    var layerOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(trigger) {
        if (trigger > 0 && motion) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(CLAP_BURST_MS, easing = LinearEasing))
        }
    }

    Canvas(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { layerOffset = it.positionInRoot() },
    ) {
        // Lu en phase de dessin seulement : l'animation ne recompose rien
        val t = progress.value
        if (t < 1f && origin != Offset.Unspecified) {
            drawClapBurst(particles, sprite, glowShader, glowBrush, t, origin - layerOffset)
        }
    }
}

/** Dessine l'explosion à l'avancement [progress] (0 → 1), centrée sur [origin] en coordonnées locales. */
private fun DrawScope.drawClapBurst(
    particles: BurstParticles,
    sprite: ImageBitmap,
    glowShader: RuntimeShader?,
    glowBrush: ShaderBrush?,
    progress: Float,
    origin: Offset,
) {
    drawClapGlow(glowShader, glowBrush, progress, origin)

    val reach = hypot(size.width, size.height) * 0.9f
    val baseRadius = 14.dp.toPx()   // rayon du sprite entier, halo compris
    val dp = 1.dp.toPx()
    val half = SPRITE_PX / 2f
    for (i in 0 until BURST_COUNT) {
        val delay = particles.delay[i]
        val tt = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
        if (tt <= 0f) continue

        // Part vite, ralentit longuement : le reste de la vie est de la flottaison
        val ease = 1f - (1f - tt).pow(2.2f)
        val distance = reach * particles.speed[i] * ease
        // Flottaison douce autour de la trajectoire, qui s'installe une fois la particule lancée
        val float = smoothstep(0f, 0.4f, tt) * particles.wobbleAmp[i] * dp
        val driftX = sin(particles.wobblePhase[i] + tt * particles.wobbleFreq[i]) * float
        val driftY = cos(particles.wobblePhase[i] * 1.3f + tt * particles.wobbleFreq[i] * 0.8f) * float * 0.8f
        val x = origin.x + cos(particles.angle[i]) * distance + driftX
        val y = origin.y + sin(particles.angle[i]) * distance + size.height * 0.08f * particles.drop[i] * tt * tt + driftY

        // Apparition en gonflant, scintillement, fondu vers la fin
        val radius = baseRadius * particles.size[i] * (1f - 0.3f * tt) * smoothstep(0f, 0.08f, tt)
        val twinkle = 0.8f + 0.2f * sin(particles.wobblePhase[i] + tt * 30f)
        val alpha = min(tt / 0.05f, 1f) * (1f - smoothstep(0.55f, 1f, tt)) * twinkle
        if (alpha <= 0.01f || radius < 0.5f) continue
        // Hors de l'écran : rien à dessiner
        if (x < -radius || x > size.width + radius || y < -radius || y > size.height + radius) continue

        translate(x, y) {
            scale(radius / half, radius / half, pivot = Offset.Zero) {
                drawImage(sprite, topLeft = Offset(-half, -half), alpha = alpha)
            }
        }
    }
}

/**
 * Lueur émise par le clap au moment du claquement : un éclair aveuglant qui monte presque instantanément,
 * s'étend en s'adoucissant et s'éteint. Shader sur API 33+, sinon un dégradé à plusieurs paliers fins.
 */
private fun DrawScope.drawClapGlow(shader: RuntimeShader?, brush: ShaderBrush?, progress: Float, origin: Offset) {
    val glowT = progress / GLOW_SHARE
    if (glowT >= 1f) return
    // Montée éclair vers un pic qui dépasse 1 (blanc saturé), puis longue décroissance
    val intensity = smoothstep(0f, 0.05f, glowT) * (1f - glowT).pow(2.5f) * 1.3f
    val radius = 36.dp.toPx() + 230.dp.toPx() * (1f - (1f - glowT).pow(3))
    if (Build.VERSION.SDK_INT >= 33 && shader != null && brush != null) {
        drawGlowShader(shader, brush, progress, origin, radius, intensity)
    } else {
        drawGlowGradient(origin, radius, intensity)
    }
}

@RequiresApi(33)
private fun DrawScope.drawGlowShader(
    shader: RuntimeShader,
    brush: ShaderBrush,
    progress: Float,
    origin: Offset,
    radius: Float,
    intensity: Float,
) {
    shader.setFloatUniform("origin", origin.x, origin.y)
    shader.setFloatUniform("radius", radius)
    shader.setFloatUniform("intensity", intensity)
    shader.setFloatUniform("spin", progress * 6f)
    // Mélange additif : la lueur éclaire le fond au lieu de le recouvrir
    drawRect(
        brush = brush,
        topLeft = Offset(origin.x - radius, origin.y - radius),
        size = Size(radius * 2f, radius * 2f),
        blendMode = BlendMode.Plus,
    )
}

/** Repli sans shader : dégradé à huit paliers qui suit la même chute douce, en mélange additif. */
private fun DrawScope.drawGlowGradient(origin: Offset, radius: Float, intensity: Float) {
    val stops = Array(8) { i ->
        val x = i / 7f
        val a = intensity / (1f + 14f * x * x) * (1f - smoothstep(0.55f, 1f, x))
        x to lerp(SparklePale, SparkleGold, x).copy(alpha = a.coerceIn(0f, 1f))
    }
    drawCircle(
        brush = Brush.radialGradient(*stops, center = origin, radius = radius),
        radius = radius,
        center = origin,
        blendMode = BlendMode.Plus,
    )
}

@Preview(widthDp = 360, heightDp = 640, name = "ClapBurst, pic de la lueur")
@Composable
private fun ClapBurstPreview() {
    val particles = remember { BurstParticles() }
    val sprite = remember { buildSprite() }
    val glowShader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(GLOW_AGSL) else null }
    val glowBrush = remember(glowShader) {
        if (Build.VERSION.SDK_INT >= 33) glowShader?.let { ShaderBrush(it) } else null
    }
    Canvas(Modifier.size(360.dp, 640.dp).background(Color(0xFF0D0F17))) {
        drawClapBurst(particles, sprite, glowShader, glowBrush, 0.04f, Offset(size.width / 2f, 40.dp.toPx()))
    }
}
