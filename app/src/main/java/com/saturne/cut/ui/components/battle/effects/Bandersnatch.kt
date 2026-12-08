package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Choisis ton histoire, aux couleurs de « Black Mirror: Bandersnatch » : la carte glitche, deux chemins en sortent, l'un est gardé, l'autre se brise.
 * Une scène unique de [BANDERSNATCH_MILLIS], jouée à la révélation de la carte, avec le choix déjà fait ([choice]).
 *
 * Quand le choix est le nôtre, le panneau noir remonte du bas, avec le bouton choisi rempli en blanc (comme à l'écran de choix), et redescend à la fin. Pendant ce temps, la carte
 * glitche (tranches décalées en rouge et cyan, lignes de balayage) devant la spirale du film. Deux chemins sortent d'elle : les PV (vert, à gauche) et l'ATK
 * (orange, à droite). Le chemin choisi s'éclaire, l'autre se brise en pixels qui tombent. Une lueur revient dans la carte par le chemin gardé : à
 * [BANDERSNATCH_LAND_MS] la carte reçoit son bonus (flash, anneau, étincelles, choc d'écran) et le bonus s'affiche sur la carte (l'écran de combat le retarde
 * jusqu'à cet instant).
 */
const val BANDERSNATCH_MILLIS = 2200

/** Instant (ms depuis le début de la scène) où le chemin gardé touche la carte : le bonus apparaît et l'écran tremble. */
const val BANDERSNATCH_LAND_MS = 1300

private const val GLITCH_END_MS = 450f
private const val GROW_AT_MS = 450f
private const val GROW_LEN_MS = 350f
private const val PICK_AT_MS = 900f
private const val SHATTER_AT_MS = 1000f
private const val SHATTER_LEN_MS = 350f
private const val FLOW_AT_MS = 1000f
private const val PANEL_IN_MS = 300f
private const val PANEL_OUT_AT_MS = 1800f
private const val PANEL_OUT_LEN_MS = 300f
private const val PATH_STEPS = 20
private const val SPIRAL_STEPS = 56
private const val SHARDS = 14

private val PathPv = BattleColors.Pv
private val PathAtk = BattleColors.Atk
private val GlitchRed = Color(0xFFFF2D4A)
private val GlitchCyan = Color(0xFF28E6FF)

/**
 * Plan de Choisis ton histoire, plein écran, sans toucher. [room], [seat] et [inTop] : la carte (siège dans sa salle, grille du haut si elle est adverse).
 * [choice] : le bonus gardé. [showPanel] : montre le panneau du choix (faux quand c'est l'adversaire qui a choisi : seule la carte s'anime). [measures] : stèles des salles et grilles 2×2 (voir [TOP_GRID_KEY_BASE]), dans le repère de la fenêtre ; [top] : haut de cet écran
 * dans la fenêtre. Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1).
 */
@Composable
internal fun BandersnatchOverlay(
    choice: StatChoice, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), top: Float = 0f, roomCount: Int = 3, room: Int = 0, seat: Int = 0, inTop: Boolean = false,
    showPanel: Boolean = true,
) {
    val motion = rememberMotionEnabled()
    val total = BANDERSNATCH_MILLIS.toFloat()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(BANDERSNATCH_MILLIS, easing = LinearEasing))
        }
    }
    val density = LocalDensity.current
    if (!(motion || frozenProgress != null)) return
    val time: () -> Float = { (frozenProgress ?: progress.value) * total }
    val gapPx = with(density) { ROOM_SLOT_GAP_DP.dp.toPx() }
    val dp1 = with(density) { 1.dp.toPx() }
    val mayGuess = frozenProgress != null || LocalInspectionMode.current
    val keepAtk = choice == StatChoice.ATK
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // Le panneau du choix : les deux boutons, celui qui est gardé rempli, comme à l'écran de choix (seulement pour notre choix : l'adversaire n'en a pas)
        if (showPanel) Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { translationY = panelOffset(time(), size.height) }
                .background(Color.Black)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StoryChoiceButtonFace(StatKind.PV, chosen = !keepAtk, dimmed = keepAtk, modifier = Modifier.weight(1f))
            StoryChoiceButtonFace(StatKind.ATK, chosen = keepAtk, dimmed = !keepAtk, modifier = Modifier.weight(1f))
        }
        val card = measures[gridKey(inTop, room)]?.translate(0f, -top)?.let { slotRect(it, seat, inTop, gapPx) }
            ?: if (mayGuess) guessedSeatRect(room, seat, inTop, roomCount, w, h) else null
        if (card == null) return@BoxWithConstraints
        // Les chemins s'écartent de part et d'autre de la carte, sans sortir de l'écran
        val reach = minOf(card.width * 1.5f, (minOf(card.center.x, w - card.center.x) - card.width * 0.5f - 6f * dp1).coerceAtLeast(card.width * 0.6f))
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawSpiral(time(), card, dp1)
            }.drawWithContent {
                drawContent()
                val t = time()
                if (t <= 0f || t >= total) return@drawWithContent
                drawGlitch(t, card, dp1)
                drawPaths(t, card, reach, keepAtk, dp1)
                drawLanding(t, card, if (keepAtk) PathAtk else PathPv, dp1)
            },
        )
    }
}

/** Décalage vertical du panneau (en pixels, [height] = sa hauteur) : il monte au début, reste, puis redescend. */
private fun panelOffset(t: Float, height: Float): Float {
    val up = 1f - trickSmooth(trickSeg(t, 0f, PANEL_IN_MS))
    val down = trickSmooth(trickSeg(t, PANEL_OUT_AT_MS, PANEL_OUT_LEN_MS))
    return height * maxOf(up, down)
}

/** La spirale du film, derrière la carte : elle tourne lentement, apparaît d'entrée et s'éteint quand le bonus arrive. */
private fun DrawScope.drawSpiral(t: Float, card: Rect, dp1: Float) {
    val alpha = trickSmooth(trickSeg(t, 0f, 300f)) * (1f - trickSmooth(trickSeg(t, BANDERSNATCH_LAND_MS - 250f, 400f))) * 0.5f
    if (alpha <= 0.01f) return
    val c = card.center
    val maxR = card.height * 0.85f
    val turns = 2.2f * 2f * PI.toFloat()
    val spin = t * 0.0035f
    var prev = c
    for (i in 1..SPIRAL_STEPS) {
        val u = i / SPIRAL_STEPS.toFloat()
        val a = u * turns + spin
        val r = maxR * u
        val p = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
        drawLine(Color.White.copy(alpha = alpha * (0.35f + 0.65f * (1f - u))), prev, p, 2f * dp1, StrokeCap.Round)
        prev = p
    }
}

/** Le glitch de la carte : tranches décalées en rouge et en cyan, lignes de balayage ; fort à l'arrivée, un dernier sursaut quand le bonus touche. */
private fun DrawScope.drawGlitch(t: Float, card: Rect, dp1: Float) {
    val open = 1f - trickSmooth(trickSeg(t, GLITCH_END_MS - 150f, 200f))
    val land = BANDERSNATCH_LAND_MS.toFloat()
    val burst = 1f - trickSeg(t, land, 220f)
    val power = maxOf(if (t < GLITCH_END_MS) open else 0f, if (t >= land) burst * 0.8f else 0f)
    if (power <= 0.01f) return
    val step = (t / 55f).toInt()
    clipRect(card.left, card.top, card.right, card.bottom) {
        for (i in 0 until 7) {
            val y = card.top + trickHash(step * 31 + i) * card.height
            val sliceH = (5f + 12f * trickHash(step * 17 + i + 90)) * dp1
            val dx = (3f + 9f * trickHash(step * 13 + i + 200)) * dp1 * power
            val sign = if (trickHash(step * 7 + i + 400) > 0.5f) 1f else -1f
            drawRect(GlitchRed.copy(alpha = 0.38f * power), Offset(card.left + dx * sign, y), Size(card.width, sliceH), blendMode = BlendMode.Plus)
            drawRect(GlitchCyan.copy(alpha = 0.38f * power), Offset(card.left - dx * sign, y), Size(card.width, sliceH), blendMode = BlendMode.Plus)
        }
        var y = card.top
        while (y < card.bottom) {
            drawRect(Color.Black.copy(alpha = 0.16f * power), Offset(card.left, y), Size(card.width, dp1))
            y += 3f * dp1
        }
    }
}

/** Point du chemin [side] (−1 : à gauche, +1 : à droite) à la fraction [u] de sa longueur : il quitte le bord de la carte, s'élève puis retombe en S. */
private fun pathPoint(card: Rect, side: Int, u: Float, reach: Float): Offset {
    val x = card.center.x + side * (card.width * 0.45f + u * reach)
    val y = card.center.y - sin(u * PI.toFloat() * 1.5f) * card.height * 0.2f + u * u * card.height * 0.1f
    return Offset(x, y)
}

/** Trace le chemin [side] de la fraction [from] à [to], d'une couleur, en deux traits (halo additif et cœur). */
private fun DrawScope.drawPathLine(card: Rect, side: Int, from: Float, to: Float, reach: Float, color: Color, alpha: Float, dp1: Float) {
    if (to <= from || alpha <= 0.01f) return
    var prev = pathPoint(card, side, from, reach)
    val steps = ((to - from) * PATH_STEPS).toInt().coerceAtLeast(1)
    for (i in 1..steps) {
        val p = pathPoint(card, side, from + (to - from) * i / steps, reach)
        drawLine(color.copy(alpha = 0.35f * alpha), prev, p, 7f * dp1, StrokeCap.Round, blendMode = BlendMode.Plus)
        drawLine(color.copy(alpha = alpha), prev, p, 3f * dp1, StrokeCap.Round)
        prev = p
    }
}

/**
 * Les deux chemins : ils poussent de la carte (PV à gauche, ATK à droite), celui qui est gardé s'éclaire pendant que l'autre grise puis se brise en pixels,
 * et une lueur blanche revient dans la carte par le chemin gardé.
 */
private fun DrawScope.drawPaths(t: Float, card: Rect, reach: Float, keepAtk: Boolean, dp1: Float) {
    val grow = trickSmooth(trickSeg(t, GROW_AT_MS, GROW_LEN_MS))
    if (grow <= 0f) return
    val land = BANDERSNATCH_LAND_MS.toFloat()
    val picked = trickSmooth(trickSeg(t, PICK_AT_MS, 120f))
    val fade = 1f - trickSmooth(trickSeg(t, land, 220f))
    val shatter = trickSeg(t, SHATTER_AT_MS, SHATTER_LEN_MS)
    for (side in intArrayOf(-1, 1)) {
        val kept = (side == 1) == keepAtk
        val base = if (side == 1) PathAtk else PathPv
        if (kept) {
            drawPathLine(card, side, 0f, grow, reach, lerpColor(base, Color.White, picked * 0.6f), fade, dp1)
            // La lueur qui revient vers la carte
            val flow = trickSeg(t, FLOW_AT_MS, land - FLOW_AT_MS)
            if (flow > 0f && fade > 0f) {
                val head = 1f - flow
                drawPathLine(card, side, head, (head + 0.28f).coerceAtMost(1f), reach, Color.White, fade, dp1)
            }
        } else {
            if (shatter <= 0f) drawPathLine(card, side, 0f, grow, reach, lerpColor(base, Color(0xFF8A8F99), picked), 1f, dp1)
            if (shatter > 0f) drawShards(card, side, shatter, reach, lerpColor(base, Color(0xFF8A8F99), 0.7f), dp1)
        }
    }
}

/** Le chemin abandonné éclate : des carrés de pixels, répartis sur sa longueur, tombent en s'éteignant. */
private fun DrawScope.drawShards(card: Rect, side: Int, u: Float, reach: Float, color: Color, dp1: Float) {
    if (u >= 1f) return
    val fall = u * u
    for (i in 0 until SHARDS) {
        val p = pathPoint(card, side, i / (SHARDS - 1f), reach)
        val dx = (trickHash(i * 5 + side * 77) - 0.5f) * 16f * dp1 * u
        val dy = fall * (34f + 30f * trickHash(i * 11 + 3)) * dp1
        val s = (2.5f + 2f * trickHash(i * 3 + 9)) * dp1
        drawRect(color.copy(alpha = 1f - u), Offset(p.x + dx - s / 2f, p.y + dy - s / 2f), Size(s, s))
    }
}

/** L'arrivée du bonus sur la carte : flash blanc, anneau de la couleur du bonus et étincelles. */
private fun DrawScope.drawLanding(t: Float, card: Rect, color: Color, dp1: Float) {
    val land = BANDERSNATCH_LAND_MS.toFloat()
    val flash = trickSeg(t, land, 260f)
    if (flash > 0f && flash < 1f) {
        drawRoundRect(Color.White.copy(alpha = 0.55f * (1f - flash)), card.topLeft, card.size, CornerRadius(6f * dp1))
    }
    val ring = trickSeg(t, land, 520f)
    if (ring > 0f && ring < 1f) {
        val grow = (4f + 26f * (1f - (1f - ring) * (1f - ring))) * dp1
        drawRoundRect(
            color.copy(alpha = 0.8f * (1f - ring)), Offset(card.left - grow, card.top - grow), Size(card.width + 2f * grow, card.height + 2f * grow),
            CornerRadius(6f * dp1 + grow), style = Stroke(3f * dp1 * (1f - ring) + dp1),
        )
    }
    drawSparks(card.center, card.height * 0.7f, trickSeg(t, land, 480f), seed = 29, color = color, n = 12, widthPx = 2f * dp1)
}

private fun lerpColor(a: Color, b: Color, f: Float): Color = androidx.compose.ui.graphics.lerp(a, b, f.coerceIn(0f, 1f))
