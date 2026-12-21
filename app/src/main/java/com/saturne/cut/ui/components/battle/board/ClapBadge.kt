package com.saturne.cut.ui.components.battle.board

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.exp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val CLAP_LABEL = "Clap!"

/** Opacité du clap grisé (Clap! impossible). */
private const val DIMMED_ALPHA = 0.38f

/** Angles du clapet en degrés : ouvert, levé avant le claquement, plaqué, rebond et fermé au repos. */
private const val CLAP_OPEN_DEG = -18f
private const val CLAP_RAISED_DEG = -25f
private const val CLAP_SLAM_DEG = 0f
private const val CLAP_REBOUND_DEG = -6f
private const val CLAP_SHUT_DEG = -2f

/** Durée d'un cycle d'idle : attente, claquement du clapet, éclat de lumière, réouverture. */
private const val IDLE_CYCLE_MS = 3400f

/**
 * Claquement déclenché par un clic : on saute dans le cycle au moment où le clapet commence à se lever,
 * en accéléré, et le clic n'est transmis qu'au choc (instant 2320 ms du cycle).
 */
private const val TAP_START_MS = 2000f
private const val TAP_SPEED = 1.5f
private val TAP_TOTAL_MS = ((IDLE_CYCLE_MS - TAP_START_MS) / TAP_SPEED).toInt()
private val TAP_IMPACT = ((2320f - TAP_START_MS) / TAP_SPEED).toInt().milliseconds

/**
 * Shader AGSL : particules lumineuses dorées, avec un cœur brillant, un halo doux et une croix de reflets.
 * Chacune naît dans l'aura autour du clap, grandit, puis s'éteint en dérivant vers l'extérieur.
 * La moitié passe derrière le clap, l'autre devant (API 33+). [gain] renforce l'éclat (claquement).
 */
private const val SPARKLE_AGSL = """
uniform float time;
uniform float front;
uniform float gain;
uniform float2 center;
uniform float ringRadius;
uniform float spriteRadius;

float hash(float x) {
    return fract(sin(x * 127.1) * 43758.5453);
}

half4 main(float2 fragCoord) {
    float4 acc = float4(0.0);
    for (int i = 0; i < 10; i++) {
        float seed = float(i);
        float rate = 0.35 + 0.25 * hash(seed + 1.0);   // cycles de vie par seconde
        float phase = time * rate + hash(seed);
        float cycle = floor(phase);
        float life = fract(phase);                      // 0 → 1 pendant la vie de la particule

        // Tirage propre à chaque cycle : position dans l'aura, et côté derrière ou devant
        float ang = hash(cycle * 13.7 + seed * 3.1) * 6.2831853;
        float dist = ringRadius * (0.8 + 0.4 * hash(cycle * 7.3 + seed * 5.9)) + ringRadius * 0.1 * life;
        float2 c = center + dist * float2(cos(ang), sin(ang));
        float isFront = step(0.5, hash(cycle * 2.9 + seed * 9.1));
        float depthMatch = isFront * front + (1.0 - isFront) * (1.0 - front);
        float depthGain = mix(0.6, 1.0, isFront);

        // Apparition et disparition en douceur, taille variable
        float fade = sin(life * 3.1415927);
        fade = fade * fade;
        float r = spriteRadius * (0.6 + 0.4 * fade) * (0.7 + 0.3 * hash(seed + 5.0));

        float2 d = fragCoord - c;
        float dd = length(d);
        float core = exp(-dd * dd / (r * r * 0.08));                 // cœur brillant
        float halo = exp(-dd / (r * 1.6)) * 0.55;                    // lueur douce
        float rayX = exp(-abs(d.x) / (r * 1.5)) * exp(-d.y * d.y / (r * r * 0.02));
        float rayY = exp(-abs(d.y) / (r * 1.5)) * exp(-d.x * d.x / (r * r * 0.02));
        float rays = (rayX + rayY) * 0.5 * exp(-dd / (r * 2.5)); // reflets en croix

        float g = min(clamp(core + halo + rays, 0.0, 1.0) * fade * depthGain * depthMatch * gain, 1.0);
        float3 gold = float3(1.0, 0.76, 0.22);
        float3 hot = float3(1.0, 0.97, 0.85);
        float3 col = mix(gold, hot, clamp(core, 0.0, 1.0));
        // Composition « over » en prémultiplié
        acc = float4(col * g, g) + acc * (1.0 - g);
    }
    return half4(half3(acc.rgb), half(acc.a));
}
"""

/** Interpolation d'une valeur sur le segment [from, to] (en ms) avec [easing]. */
private fun segment(ms: Float, from: Float, to: Float, a: Float, b: Float, easing: Easing): Float =
    a + (b - a) * easing.transform(((ms - from) / (to - from)).coerceIn(0f, 1f))

/**
 * Angle du clapet à l'instant [ms] du cycle : il attend ouvert, se lève un peu (anticipation),
 * claque d'un coup, rebondit, se pose, puis se rouvre doucement.
 */
private fun clapArmAngle(ms: Float): Float = when {
    ms < 2000f -> CLAP_OPEN_DEG
    ms < 2220f -> segment(ms, 2000f, 2220f, CLAP_OPEN_DEG, CLAP_RAISED_DEG, FastOutSlowInEasing)
    ms < 2320f -> segment(ms, 2220f, 2320f, CLAP_RAISED_DEG, CLAP_SLAM_DEG, FastOutLinearInEasing)
    ms < 2400f -> segment(ms, 2320f, 2400f, CLAP_SLAM_DEG, CLAP_REBOUND_DEG, FastOutSlowInEasing)
    ms < 2480f -> segment(ms, 2400f, 2480f, CLAP_REBOUND_DEG, CLAP_SHUT_DEG, FastOutSlowInEasing)
    ms < 2700f -> CLAP_SHUT_DEG
    else -> segment(ms, 2700f, IDLE_CYCLE_MS, CLAP_SHUT_DEG, CLAP_OPEN_DEG, FastOutSlowInEasing)
}

/** Force du choc au claquement, de 0 à 1 : monte d'un coup puis retombe vite. */
private fun clapImpact(ms: Float): Float = when {
    ms < 2300f || ms >= 2700f -> 0f
    ms < 2320f -> (ms - 2300f) / 20f
    else -> exp(-(ms - 2320f) / 90f)
}

/** Mot « Clap! » mesuré, avec le décalage qui place l'encre des lettres exactement sur un point cible. */
private class ClapLabel(val layout: TextLayoutResult, val offset: Offset)

/**
 * Mesure le mot pour qu'il occupe 72 % de la largeur du corps du clap. Le décalage centre l'encre réelle :
 * horizontalement sur tout le mot, verticalement sur la hauteur de la capitale « C » (pas sur le « p » qui descend).
 */
private fun measureClapLabel(textMeasurer: TextMeasurer, density: Density, badgeSize: Dp): ClapLabel {
    val baseStyle = TextStyle(
        color = BattleColors.Gold,
        fontSize = 14.sp,
        fontWeight = FontWeight.Black,
        fontFamily = FontFamily.SansSerif,
    )
    val targetWidth = with(density) { badgeSize.toPx() } * 0.88f * 0.72f
    val probe = textMeasurer.measure(CLAP_LABEL, baseStyle)
    val layout = textMeasurer.measure(CLAP_LABEL, baseStyle.copy(fontSize = baseStyle.fontSize * (targetWidth / probe.size.width)))
    val inkWord = layout.multiParagraph.getPathForRange(0, CLAP_LABEL.length).getBounds()
    val inkCap = layout.multiParagraph.getPathForRange(0, 1).getBounds()
    return ClapLabel(layout, Offset(-(inkWord.left + inkWord.right) / 2f, -(inkCap.top + inkCap.bottom) / 2f))
}

/**
 * Clap de cinéma 3D stylisé : équivalent cinéphile du Cube Cosmique de Marvel Snap.
 * Repose sur le centre supérieur de l'arène de combat avec l'inscription « Clap! ».
 */
@Composable
fun ClapBadge(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    onClick: () -> Unit = {},
    /**
     * Vrai : clap grisé (Clap! impossible sur un match misé). Il reste touchable, sans le claquement : [onClick] est
     * appelé tout de suite, pour expliquer pourquoi.
     */
    dimmed: Boolean = false,
    /** Ce que TalkBack lit ; null : le nom du clap. */
    description: String? = null,
) {
    val spoken = description ?: stringResource(R.string.clap_description)
    val motion = rememberMotionEnabled()
    val transition = rememberInfiniteTransition(label = "clap_idle")
    val currentOnClick by rememberUpdatedState(onClick)
    // Position dans le cycle d'idle, en ms : lue uniquement en phase de dessin
    val cycle = remember { Animatable(0f) }
    var tapCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(motion, tapCount) {
        if (!motion) {
            cycle.snapTo(0f)
            return@LaunchedEffect
        }
        if (tapCount > 0) {
            // Clic : le clapet se lève puis claque tout de suite, et le clic n'est transmis qu'au choc
            cycle.snapTo(TAP_START_MS)
            coroutineScope {
                launch {
                    delay(TAP_IMPACT)
                    currentOnClick()
                }
                cycle.animateTo(IDLE_CYCLE_MS, tween(TAP_TOTAL_MS, easing = LinearEasing))
            }
        }
        // Puis l'idle reprend depuis le début du cycle, clapet ouvert
        while (true) {
            cycle.snapTo(0f)
            cycle.animateTo(IDLE_CYCLE_MS, tween(IDLE_CYCLE_MS.toInt(), easing = LinearEasing))
        }
    }
    // Sans animation, le clic est transmis tout de suite
    val onTap: () -> Unit = { if (motion && !dimmed) tapCount++ else currentOnClick() }
    // Temps en secondes pour les particules : 1 unité par seconde, lu uniquement en phase de dessin
    val sparkleTime by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(tween(1_000_000, easing = LinearEasing)),
        label = "sparkle_time",
    )

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val label = remember(size, density, textMeasurer) { measureClapLabel(textMeasurer, density, size) }
    val source = remember { MutableInteractionSource() }
    val sparkleShader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(SPARKLE_AGSL) else null }
    val sparkleBrush = remember(sparkleShader) {
        if (Build.VERSION.SDK_INT >= 33) sparkleShader?.let { ShaderBrush(it) } else null
    }

    Box(
        modifier = modifier
            // requiredSize : la taille est imposée même si la barre du haut laisse moins de place, le clap ne se compresse plus
            .requiredSize(size)
            .semantics { contentDescription = spoken }
            .alpha(if (dimmed) DIMMED_ALPHA else 1f)
            .graphicsLayer {
                rotationX = 8f
                cameraDistance = 12f * this.density
            }
            .clickable(
                interactionSource = source,
                indication = ripple(bounded = false, radius = size / 1.5f),
                role = Role.Button,
                onClick = onTap,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            // Hors mouvement : clapet ouvert, pas de choc ni d'éclat
            val ms = if (motion) cycle.value else 0f
            val time = if (motion) sparkleTime else 0f
            val armAngle = clapArmAngle(ms)
            val impact = clapImpact(ms)
            val sparkleGain = 1f + 1.5f * impact

            // Géométrie du clap
            val bodyTop = h * 0.36f
            val bodyHeight = h * 0.54f
            val bodyBottom = bodyTop + bodyHeight
            val bodyWidth = w * 0.88f
            val bodyLeft = (w - bodyWidth) / 2f
            val bodyRadius = 5.dp.toPx()
            val barHeight = h * 0.12f
            val depth = 3.dp.toPx()

            // 1. Particules qui passent derrière le clap
            drawSparkleLayer(sparkleShader, sparkleBrush, time, front = false, gain = sparkleGain)

            // 2. Ombre au sol, en trois couches pour un bord doux
            for (k in 0 until 3) {
                val grow = k * 2.dp.toPx()
                drawOval(
                    color = Color.Black.copy(alpha = 0.16f),
                    topLeft = Offset(bodyLeft + 6.dp.toPx() - grow, bodyBottom + depth - 3.dp.toPx() - grow / 2f),
                    size = Size(bodyWidth - 12.dp.toPx() + 2f * grow, 6.dp.toPx() + grow),
                )
            }

            // 3. Épaisseur du corps : la tranche sombre visible sous la face avant
            drawRoundRect(
                color = Color(0xFF02070A),
                topLeft = Offset(bodyLeft, bodyTop + depth),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
            )

            // 4. Face avant : dégradé métallique sombre
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        BattleColors.CinemaPetrolLight,
                        BattleColors.CinemaPetrol,
                        Color(0xFF040A0E),
                    ),
                    startY = bodyTop,
                    endY = bodyBottom,
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
            )

            // 5. Ardoise en creux sous le bras fixe, avec un liseré fin
            val inset = 3.5.dp.toPx()
            val panelTop = bodyTop + barHeight
            val panelSize = Size(bodyWidth - 2f * inset, bodyBottom - inset - panelTop)
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.4f),
                topLeft = Offset(bodyLeft + inset, panelTop),
                size = panelSize,
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
            drawRoundRect(
                color = BattleColors.CinemaChrome.copy(alpha = 0.25f),
                topLeft = Offset(bodyLeft + inset, panelTop),
                size = panelSize,
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )

            // 6. Reflet diagonal permanent sur la face avant
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                    start = Offset(bodyLeft, bodyTop),
                    end = Offset(bodyLeft + bodyWidth * 0.7f, bodyTop + bodyHeight * 0.7f),
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
            )

            // 7. Éclat qui balaie la face avant juste après le claquement
            val glint = (ms - 2480f) / 620f
            if (glint in 0f..1f) {
                val band = bodyWidth * 0.45f
                val x0 = bodyLeft - band + (bodyWidth + band) * glint
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.3f), Color.Transparent),
                        start = Offset(x0, bodyTop),
                        end = Offset(x0 + band, bodyTop + band * 0.6f),
                    ),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = CornerRadius(bodyRadius, bodyRadius),
                )
            }

            // 8. Contour chromé biseauté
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

            // 9. Texte « Clap! » centré sur la zone visible de l'ardoise, sous le bras fixe
            drawClapText(label, w / 2f, (panelTop + panelTop + panelSize.height) / 2f)

            // 10. Bras inférieur fixe de la charnière
            drawStripedBar(
                left = bodyLeft,
                top = bodyTop,
                width = bodyWidth,
                height = barHeight,
                stripeCount = 5,
            )

            // 11. Bras supérieur articulé : l'angle suit le cycle d'idle
            rotate(
                degrees = armAngle,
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

            // 12. Vis / Pivot métallique en haut à gauche
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, BattleColors.CinemaSilver, Color.Black),
                    center = Offset(bodyLeft + 5.dp.toPx(), bodyTop + 1.dp.toPx()),
                    radius = 3.5.dp.toPx(),
                ),
                radius = 3.2.dp.toPx(),
                center = Offset(bodyLeft + 5.dp.toPx(), bodyTop + 1.dp.toPx()),
            )

            // 13. Particules qui passent devant le clap
            drawSparkleLayer(sparkleShader, sparkleBrush, time, front = true, gain = sparkleGain)
        }
    }
}

/** Dessine une couche de particules avec le shader AGSL. Sur API 32 et moins, rien n'est dessiné. */
private fun DrawScope.drawSparkleLayer(
    shader: RuntimeShader?,
    brush: ShaderBrush?,
    time: Float,
    front: Boolean,
    gain: Float,
) {
    if (Build.VERSION.SDK_INT >= 33 && shader != null && brush != null) {
        drawSparkleShader(shader, brush, time, front, gain)
    }
}

/** Dessine les particules lumineuses sur tout le canvas : [front] choisit celles de devant ou de derrière. */
@RequiresApi(33)
private fun DrawScope.drawSparkleShader(
    shader: RuntimeShader,
    brush: ShaderBrush,
    time: Float,
    front: Boolean,
    gain: Float,
) {
    val w = size.width
    val h = size.height
    shader.setFloatUniform("time", time)
    shader.setFloatUniform("front", if (front) 1f else 0f)
    shader.setFloatUniform("gain", gain)
    shader.setFloatUniform("center", w / 2f, h / 2f)
    shader.setFloatUniform("ringRadius", w * 0.36f)
    shader.setFloatUniform("spriteRadius", w * 0.05f)
    drawRect(brush)
}

/** Dessine une barre zébrée cinéma en relief : tranche sombre, bandes chromées dégradées et reflet brillant. */
internal fun DrawScope.drawStripedBar(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    stripeCount: Int,
) {
    val radius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
    val depth = 2.5.dp.toPx()

    // Épaisseur de la barre : la tranche sombre sous la face
    drawRoundRect(
        color = Color(0xFF02070A),
        topLeft = Offset(left, top + depth),
        size = Size(width, height),
        cornerRadius = radius,
    )

    // Fond sombre
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol),
            startY = top,
            endY = top + height,
        ),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = radius,
    )

    // Bandes diagonales chromées, plus claires en haut qu'en bas, coupées net aux bords arrondis de la barre
    val stripeBrush = Brush.verticalGradient(
        colors = listOf(BattleColors.CinemaChrome, BattleColors.CinemaSilver, BattleColors.CinemaSilverDark),
        startY = top,
        endY = top + height,
    )
    val barShape = Path().apply {
        addRoundRect(RoundRect(left, top, left + width, top + height, radius))
    }
    val segmentWidth = width / stripeCount
    clipPath(barShape) {
        for (i in 0 until stripeCount step 2) {
            val path = Path().apply {
                val startX = left + i * segmentWidth
                moveTo(startX, top + height)
                lineTo(startX + segmentWidth * 0.55f, top)
                lineTo(startX + segmentWidth * 1.05f, top)
                lineTo(startX + segmentWidth * 0.50f, top + height)
                close()
            }
            drawPath(path, brush = stripeBrush)
        }
    }

    // Reflet brillant sur la moitié haute
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
            startY = top,
            endY = top + height * 0.55f,
        ),
        topLeft = Offset(left, top),
        size = Size(width, height * 0.55f),
        cornerRadius = radius,
    )

    // Contour fin argenté
    drawRoundRect(
        color = BattleColors.CinemaChrome.copy(alpha = 0.8f),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = radius,
        style = Stroke(width = 1.dp.toPx()),
    )
}

/** Dessine le mot « Clap! » doré avec une légère ombre portée, l'encre centrée sur ([centerX], [centerY]). */
private fun DrawScope.drawClapText(label: ClapLabel, centerX: Float, centerY: Float) {
    val topLeft = Offset(centerX + label.offset.x, centerY + label.offset.y)
    // Ombre portée discrète : le mot paraît gravé dans l'ardoise
    drawText(
        textLayoutResult = label.layout,
        topLeft = topLeft + Offset(0f, 1.dp.toPx()),
        color = Color.Black.copy(alpha = 0.55f),
    )
    drawText(
        textLayoutResult = label.layout,
        topLeft = topLeft,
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
