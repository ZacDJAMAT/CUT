package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Porte fermée (Psychose) : deux chaînes d'acier se croisent sur la salle, un peu lâches (elles s'affaissent sous leur poids), et un cadenas
 * a son anse passée dans les deux maillons du croisement. Les cartes restent visibles à travers. La même image sert d'état permanent tant que
 * la salle est fermée (chaînes et cadenas en place, sans animation).
 * Chronologie de la fermeture (ms) : les chaînes glissent depuis les coins (0 à 700), le cadenas descend dans les maillons (600 à 950), il
 * claque (950) avec un éclair et des étincelles, les chaînes se tendent d'un coup, puis tout se pose.
 */

/** Instant du claquement du cadenas : la secousse de l'écran, la vibration et l'éclair partent à ce moment. */
const val CHAIN_SLAM_MILLIS = 950L
private const val CHAIN_SPREAD_MS = 700f
private const val LOCK_DROP_START_MS = 600f
private const val LOCK_DROP_MS = 350f
private const val SLAM_FLASH_MS = 350f
private const val TENSION_MS = 380f
internal const val CHAIN_TOTAL_MS = 1500f

private val SteelDeep = Color(0xFF0B0D10)
private val SteelDark = Color(0xFF2A2F37)
private val SteelMid = Color(0xFF7B8491)
private val SteelLight = Color(0xFFD7DCE4)
private val SteelGlint = Color(0xFFFFFFFF)

/**
 * Chaînes croisées et cadenas, sur toute la salle, sans toucher. [closing] : joue la fermeture à l'apparition ; sinon l'état fermé
 * s'affiche tout de suite (et avec les animations réduites). [elapsedMs] remplace le temps écoulé, pour les aperçus.
 */
@Composable
internal fun RoomChains(closing: Boolean, modifier: Modifier = Modifier, elapsedMs: (() -> Float)? = null) {
    val motion = rememberMotionEnabled()
    val animate = closing && motion && elapsedMs == null
    val elapsed = remember { Animatable(if (animate) 0f else CHAIN_TOTAL_MS) }
    LaunchedEffect(Unit) {
        if (animate) elapsed.animateTo(CHAIN_TOTAL_MS, tween(CHAIN_TOTAL_MS.toInt(), easing = LinearEasing))
    }
    Box(
        modifier.drawBehind {
            val t = elapsedMs?.invoke() ?: elapsed.value
            if (t <= 0f) return@drawBehind
            val spread = easeOutCubic(t / CHAIN_SPREAD_MS)
            // Affaissement : lâche pendant la pose, la chaîne se tend d'un coup au claquement puis garde un léger mou
            val tension = easeOutCubic((t - CHAIN_SLAM_MILLIS) / TENSION_MS)
            val sag = (14f - 9f * tension).dp.toPx() * (0.6f + 0.4f * spread)
            val center = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(0f, 0f)
            val bottomRight = Offset(size.width, size.height)
            val topRight = Offset(size.width, 0f)
            val bottomLeft = Offset(0f, size.height)
            drawChain(topLeft, bottomRight, spread, sag, seed = 3)
            drawChain(topRight, bottomLeft, spread, sag, seed = 7)
            val drop = ((t - LOCK_DROP_START_MS) / LOCK_DROP_MS).coerceIn(0f, 1f)
            if (drop > 0f) {
                val dir1 = chainDirection(topLeft, bottomRight, sag)
                val dir2 = chainDirection(topRight, bottomLeft, sag)
                drawPadlock(center, drop, t - CHAIN_SLAM_MILLIS, dir1, dir2)
            }
        },
    )
}

private fun easeOutCubic(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return 1f - (1f - t) * (1f - t) * (1f - t)
}

/** Position sur la chaîne de [from] à [to] à l'abscisse [s] (0 à 1), avec son affaissement parabolique [sag] vers le bas. */
private fun chainPoint(from: Offset, to: Offset, s: Float, sag: Float): Offset {
    val bulge = sag * 4f * s * (1f - s)
    return Offset(from.x + (to.x - from.x) * s, from.y + (to.y - from.y) * s + bulge)
}

/** Angle (degrés) de la chaîne à l'abscisse [s]. */
private fun chainAngle(from: Offset, to: Offset, s: Float, sag: Float): Float {
    val dx = to.x - from.x
    val dy = to.y - from.y + sag * 4f * (1f - 2f * s)
    return Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
}

/** Angle de la chaîne en son milieu : l'orientation des maillons où passe l'anse du cadenas. */
private fun chainDirection(from: Offset, to: Offset, sag: Float): Float = chainAngle(from, to, 0.5f, sag)

/**
 * Chaîne d'acier de [from] à [to] : des maillons qui s'emboîtent (de face, puis de chant), qui poussent depuis les deux coins vers le
 * centre ; [progress] = 1 : chaîne complète. Chaque maillon est légèrement tordu au hasard, avec ombre portée et reflets fixes (la lumière
 * vient d'en haut à gauche).
 */
private fun DrawScope.drawChain(from: Offset, to: Offset, progress: Float, sag: Float, seed: Int) {
    val total = hypot(to.x - from.x, to.y - from.y)
    val linkLength = 17.dp.toPx()
    val pitch = linkLength * 0.64f
    val count = (total / pitch).toInt()
    val reach = progress * total / 2f
    val clear = 26.dp.toPx() // zone du cadenas : les deux gros maillons du croisement la remplacent
    val middle = Offset((from.x + to.x) / 2f, (from.y + to.y) / 2f + sag)
    for (i in 0..count) {
        val along = i * pitch
        if (minOf(along, total - along) > reach) continue
        val s = along / total
        val p = chainPoint(from, to, s, sag)
        if (hypot(p.x - middle.x, p.y - middle.y) < clear) continue
        val twist = (((i * 37 + seed * 11) % 13) - 6) * 1.3f // -8° à +8°
        val angle = chainAngle(from, to, s, sag) + twist
        drawLink(p, angle, linkLength, flat = i % 2 == 0)
    }
}

/**
 * Un maillon d'acier vu de face (ovale creux) ou de chant (ovale écrasé). Dessin en couches : ombre portée, liseré sombre, corps, reflet fixe
 * en haut à gauche, point de lumière.
 */
private fun DrawScope.drawLink(center: Offset, angle: Float, length: Float, flat: Boolean, thick: Float = 1f) {
    val height = if (flat) length * 0.66f else length * 0.26f
    val w = (if (flat) 3.6f else 3.2f).dp.toPx() * thick
    val width = if (flat) length else length * 0.88f
    val topLeft = Offset(-width / 2f, -height / 2f)
    val size = Size(width, height)
    // Ombre portée (fixe en repère écran : la lumière vient d'en haut à gauche)
    val shadowX = center.x + 2.2.dp.toPx()
    val shadowY = center.y + 3.dp.toPx()
    withTransform({ translate(shadowX, shadowY); rotate(angle, Offset.Zero) }) {
        drawOval(Color.Black.copy(alpha = 0.5f), topLeft, size, style = Stroke(w + 1.2.dp.toPx()))
    }
    withTransform({ translate(center.x, center.y); rotate(angle, Offset.Zero) }) {
        drawOval(SteelDeep, topLeft, size, style = Stroke(w + 1.4.dp.toPx()))
        drawOval(SteelDark, topLeft, size, style = Stroke(w))
        drawOval(SteelMid, topLeft + Offset(0.4.dp.toPx(), 0.4.dp.toPx()), size.shrink(0.8.dp.toPx()), style = Stroke(w * 0.55f))
        // Reflet : une portion d'arc qui reste face à la lumière (haut-gauche) quel que soit l'angle du maillon
        val glintStart = 200f - angle
        drawArc(SteelLight, glintStart, 70f, false, topLeft, size, style = Stroke(w * 0.34f, cap = StrokeCap.Round))
        drawArc(SteelGlint, glintStart + 18f, 22f, false, topLeft, size, style = Stroke(w * 0.2f, cap = StrokeCap.Round))
        // Contre-jour sombre côté opposé : donne du volume
        drawArc(SteelDeep.copy(alpha = 0.7f), glintStart + 180f, 80f, false, topLeft, size, style = Stroke(w * 0.35f, cap = StrokeCap.Round))
    }
}

private fun Size.shrink(by: Float): Size = Size((width - by).coerceAtLeast(1f), (height - by).coerceAtLeast(1f))

/**
 * Cadenas : son anse traverse deux gros maillons (un par chaîne) posés au croisement, puis rentre dans le corps. Il descend (avancement
 * [drop], de 0 à 1) en passant dans les maillons, puis, [sinceSlamMs] après son claquement, lâche un éclair et des étincelles (négatif :
 * pas encore claqué). [angle1] et [angle2] : orientation des deux chaînes au croisement.
 */
private fun DrawScope.drawPadlock(center: Offset, drop: Float, sinceSlamMs: Float, angle1: Float, angle2: Float) {
    val fall = (1f - drop) * (1f - drop)
    val alpha = (drop * 3f).coerceIn(0f, 1f)
    val bodyW = 36.dp.toPx()
    val bodyH = 30.dp.toPx()
    val bodyTop = center.y - 2.dp.toPx() - fall * 90.dp.toPx()
    val bodyLeft = center.x - bodyW / 2f
    val ringCenter = Offset(center.x, bodyTop - 7.dp.toPx() + fall * 90.dp.toPx())
    val ringLength = 26.dp.toPx()

    // Ombre du cadenas sur la salle
    drawOval(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.6f * alpha), Color.Transparent), center + Offset(3.dp.toPx(), 6.dp.toPx()), 32.dp.toPx()),
        center + Offset(-32.dp.toPx() + 3.dp.toPx(), -22.dp.toPx() + 6.dp.toPx()), Size(64.dp.toPx(), 52.dp.toPx()),
    )

    // Les deux gros maillons des chaînes, au croisement (le premier passe sous le second)
    drawLink(ringCenter, angle2, ringLength, flat = true, thick = 1.5f)
    drawLink(ringCenter, angle1, ringLength, flat = true, thick = 1.5f)

    // Anse : un U d'acier épais, dont les deux pieds rentrent dans le corps ; elle passe dans les maillons
    val shackleW = 22.dp.toPx()
    val legX1 = center.x - shackleW / 2f
    val legX2 = center.x + shackleW / 2f
    val shackleTop = bodyTop - 24.dp.toPx()
    val arcHeight = 18.dp.toPx()
    val feetY = bodyTop + 3.dp.toPx()
    drawShackle(legX1, legX2, shackleTop, arcHeight, feetY, alpha)

    // Partie du maillon qui repasse devant l'anse (le bas de l'ovale) : l'anse est ainsi enfilée dedans, ni collée dessus, ni dessous
    for (ringAngle in listOf(angle2, angle1)) {
        withTransform({ translate(ringCenter.x, ringCenter.y); rotate(ringAngle, Offset.Zero) }) {
            val h = ringLength * 0.66f
            val topLeft = Offset(-ringLength / 2f, -h / 2f)
            val w = 3.6.dp.toPx() * 1.5f
            val start = -ringAngle + 18f // moitié basse de l'écran (la même que la lumière pour le reflet)
            drawArc(SteelDeep, start, 144f, false, topLeft, Size(ringLength, h), style = Stroke(w + 1.4.dp.toPx(), cap = StrokeCap.Butt))
            drawArc(SteelDark, start, 144f, false, topLeft, Size(ringLength, h), style = Stroke(w, cap = StrokeCap.Butt))
            drawArc(SteelMid, start + 6f, 132f, false, topLeft + Offset(0.4.dp.toPx(), 0.4.dp.toPx()), Size(ringLength - 0.8.dp.toPx(), h - 0.8.dp.toPx()), style = Stroke(w * 0.55f))
        }
    }

    // Corps : acier brossé, dégradé vertical (haut éclairé) et horizontal (flancs arrondis), cerclé sombre
    val corner = CornerRadius(7.dp.toPx())
    val bodyTopLeft = Offset(bodyLeft, bodyTop)
    val bodySize = Size(bodyW, bodyH)
    drawRoundRect(SteelDeep.copy(alpha = alpha), bodyTopLeft + Offset(-1.8.dp.toPx(), -1.8.dp.toPx()), Size(bodyW + 3.6.dp.toPx(), bodyH + 3.6.dp.toPx()), corner)
    drawRoundRect(
        Brush.verticalGradient(
            listOf(SteelLight.copy(alpha = alpha), SteelMid.copy(alpha = alpha), SteelDark.copy(alpha = alpha), Color(0xFF14171C).copy(alpha = alpha)),
            bodyTop, bodyTop + bodyH,
        ),
        bodyTopLeft, bodySize, corner,
    )
    drawRoundRect(
        Brush.horizontalGradient(
            listOf(Color.Black.copy(alpha = 0.55f * alpha), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.6f * alpha)),
            bodyLeft, bodyLeft + bodyW,
        ),
        bodyTopLeft, bodySize, corner,
    )
    // Liseré clair sur l'arête haute
    drawRoundRect(SteelGlint.copy(alpha = 0.55f * alpha), bodyTopLeft + Offset(2.dp.toPx(), 1.dp.toPx()), Size(bodyW - 4.dp.toPx(), 1.2.dp.toPx()), CornerRadius(1.dp.toPx()))
    // Petits rivets
    for (rx in listOf(bodyLeft + 5.dp.toPx(), bodyLeft + bodyW - 5.dp.toPx())) {
        drawCircle(SteelDeep.copy(alpha = alpha), 1.8.dp.toPx(), Offset(rx, bodyTop + 5.dp.toPx()))
        drawCircle(SteelLight.copy(alpha = 0.7f * alpha), 0.8.dp.toPx(), Offset(rx - 0.4.dp.toPx(), bodyTop + 4.6.dp.toPx()))
    }
    // Serrure : trou de clé creusé, avec un reflet sur la lèvre
    val keyhole = Offset(center.x, bodyTop + bodyH * 0.5f)
    drawCircle(SteelDeep.copy(alpha = alpha), 4.dp.toPx(), keyhole)
    drawLine(SteelDeep.copy(alpha = alpha), keyhole, keyhole + Offset(0f, 8.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
    drawArc(SteelLight.copy(alpha = 0.5f * alpha), 20f, 120f, false, keyhole - Offset(4.dp.toPx(), 4.dp.toPx()), Size(8.dp.toPx(), 8.dp.toPx()), style = Stroke(0.8.dp.toPx()))

    // Éclair blanc et étincelles au claquement
    if (sinceSlamMs in 0f..SLAM_FLASH_MS) {
        val u = sinceSlamMs / SLAM_FLASH_MS
        val fade = 1f - u
        val middle = Offset(center.x, bodyTop + bodyH / 2f)
        drawCircle(Color.White.copy(alpha = 0.55f * fade), 12.dp.toPx() + u * 40.dp.toPx(), middle)
        for (k in 0 until 10) {
            val a = k * (Math.PI.toFloat() / 5f) + 0.3f
            val inner = 18.dp.toPx() + u * 18.dp.toPx()
            val outer = inner + 9.dp.toPx() * fade
            drawLine(
                Color.White.copy(alpha = fade), middle + Offset(cos(a) * inner, sin(a) * inner), middle + Offset(cos(a) * outer, sin(a) * outer),
                1.6.dp.toPx(), StrokeCap.Round,
            )
        }
    }
}

/** Anse du cadenas : U d'acier épais, en trois passes (cerne, corps, reflet) ; les pieds s'arrêtent à [feetY], masqués par le corps. */
private fun DrawScope.drawShackle(legX1: Float, legX2: Float, top: Float, arcHeight: Float, feetY: Float, alpha: Float) {
    val arcSize = Size(legX2 - legX1, arcHeight)
    val arcTopLeft = Offset(legX1, top)
    val legTop = top + arcHeight / 2f
    val passes = listOf(
        Triple(7.2.dp.toPx(), SteelDeep, 0f),
        Triple(5.2.dp.toPx(), SteelDark, 0f),
        Triple(3.4.dp.toPx(), SteelMid, 0f),
        Triple(1.4.dp.toPx(), SteelLight, -1.2.dp.toPx()),
    )
    for ((width, color, shift) in passes) {
        val c = color.copy(alpha = alpha)
        drawArc(c, 180f, 180f, false, arcTopLeft + Offset(shift, 0f), arcSize, style = Stroke(width, cap = StrokeCap.Butt))
        drawLine(c, Offset(legX1 + shift, legTop), Offset(legX1 + shift, feetY), width)
        drawLine(c, Offset(legX2 + shift, legTop), Offset(legX2 + shift, feetY), width)
    }
}
