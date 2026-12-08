package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Raccord invisible, aux couleurs de « La Corde » (Hitchcock, 1948). Une corde de chanvre tressée part de La Corde, file vers le film visé et
 * s'enroule trois fois autour de lui avant de se nouer. Elle le tire alors, soulevé et ombré, jusqu'à son nouveau siège (que rien ne désigne), où il se
 * pose dans un petit nuage de poussière pendant que la corde se dénoue. Le plateau s'assombrit en vignette, avec un halo chaud autour du film tiré.
 * Si la salle est pleine (repli : [RACCORD_FIZZLE_MILLIS]), la corde se tend, La Corde rougit un instant, le nœud lâche : les tours se défont et le film
 * revient en secouant la tête.
 */
const val RACCORD_MILLIS = 2000

/** Durée de la version sans siège libre : la corde se tend, le nœud lâche, la carte reste dans sa salle. */
const val RACCORD_FIZZLE_MILLIS = 1500

/** Instant (ms depuis le début de la scène) où la carte touche son siège : le léger choc de l'écran et la vibration partent là. */
const val RACCORD_LAND_MS = 1750

/** Calendrier d'une version de la scène (ms) : la corde file, s'enroule, tire (ou se tend), puis se dénoue. */
private class LassoTiming(
    val throwAt: Float, val throwLen: Float, val wrapAt: Float, val wrapLen: Float,
    val pullAt: Float, val pullLen: Float, val releaseAt: Float, val releaseLen: Float, val total: Float,
)

private val NormalTiming = LassoTiming(150f, 500f, 650f, 450f, 1100f, 650f, RACCORD_LAND_MS.toFloat(), 200f, RACCORD_MILLIS.toFloat())
private val FizzleTiming = LassoTiming(150f, 450f, 600f, 350f, 950f, 250f, 1200f, 130f, RACCORD_FIZZLE_MILLIS.toFloat())

private const val ROPE_SEGMENTS = 36
private const val WRAP_SEGMENTS = 16
private const val LAND_LEN_MS = 260f
private const val DUST_MS = 450f

private val RopeHemp = Color(0xFFC9A468)
private val RopeLight = Color(0xFFEBD3A1)
private val RopeShade = Color(0xFF3F2A10)
private val RopeGlow = Color(0xFFFFD58A)
private val Dust = Color(0xFFEDE3CC)
private val BlockedRed = Color(0xFFE5484D)

/** Un point d'une corde tendue de ([ax], [ay]) à ([ex], [ey]) : [sag] la fait pendre, [amp] et [phase] la font onduler. [s] : fraction de la longueur (0 à 1). */
private fun ropeAt(ax: Float, ay: Float, ex: Float, ey: Float, sag: Float, amp: Float, phase: Float, s: Float): Offset {
    val dx = ex - ax
    val dy = ey - ay
    val len = hypot(dx, dy)
    if (len < 1f) return Offset(ax, ay)
    val ripple = sin(s * PI.toFloat() * 2.5f - phase) * amp * sin(s * PI.toFloat())
    return Offset(ax + dx * s - dy / len * ripple, ay + dy * s + dx / len * ripple + sag * 4f * s * (1f - s))
}

/**
 * Un tour de corde autour de la carte centrée en ([cx], [cy]) de demi-taille ([hw], [hh]), à la fraction [s] (0 à 1). Les trois tours ([row] 0 à 2) vont d'un
 * bord à l'autre, un peu en biais et en dépassant de la carte (la corde passe derrière) ; le premier est du côté de la source ([dirSign] : sens de l'enroulement).
 */
private fun wrapPoint(cx: Float, cy: Float, hw: Float, hh: Float, dirSign: Float, rowSign: Float, row: Int, s: Float): Offset {
    val x = cx + dirSign * (-1.08f + 2.16f * s) * hw
    val y = cy + rowSign * (0.46f - 0.46f * row) * hh + (s - 0.5f) * 0.22f * hh * rowSign + sin(s * PI.toFloat()) * 0.05f * hh
    return Offset(x, y)
}

/** Point où le rayon parti du centre ([cx], [cy]) vers ([dx], [dy]) sort du rectangle de demi-taille ([hw], [hh]). */
private fun rayExit(cx: Float, cy: Float, hw: Float, hh: Float, dx: Float, dy: Float): Offset {
    val l = hypot(dx, dy)
    if (l < 1f) return Offset(cx, cy)
    val ux = dx / l
    val uy = dy / l
    val t = min(if (abs(ux) > 1e-4f) hw / abs(ux) else Float.MAX_VALUE, if (abs(uy) > 1e-4f) hh / abs(uy) else Float.MAX_VALUE)
    return Offset(cx + ux * t * 0.92f, cy + uy * t * 0.92f)
}

/** Décalage de la carte par rapport à son siège de départ : elle suit la corde jusqu'à son siège d'arrivée [to] (ou, sans siège libre, tressaute vers [src]). */
private fun lassoCardShift(t: Float, tm: LassoTiming, from: Rect, to: Rect?, src: Rect): Offset {
    if (to != null) {
        val u = trickSmooth(trickSeg(t, tm.pullAt, tm.pullLen))
        val v = to.center - from.center
        // La carte se soulève un peu pendant le trajet
        return Offset(v.x * u, v.y * u - sin(u * PI.toFloat()) * from.height * 0.12f)
    }
    val strain = trickSmooth(trickSeg(t, tm.pullAt, 120f)) * (1f - trickSmooth(trickSeg(t, tm.releaseAt, tm.releaseLen)))
    val v = src.center - from.center
    val len = hypot(v.x, v.y)
    val k = if (len > 1f) min(len * 0.1f, from.height * 0.4f) / len else 0f
    val jitter = sin(t * 0.09f) * from.width * 0.025f * strain
    return Offset(v.x * k * strain + jitter, v.y * k * strain)
}

/** Hauteur dont la carte est soulevée (0 à 1) : sert à son ombre portée. */
private fun lassoLift(t: Float, tm: LassoTiming, transfers: Boolean): Float =
    if (transfers) sin(trickSmooth(trickSeg(t, tm.pullAt, tm.pullLen)) * PI.toFloat())
    else 0.4f * trickSmooth(trickSeg(t, tm.pullAt, 120f)) * (1f - trickSmooth(trickSeg(t, tm.releaseAt, tm.releaseLen)))

private fun lassoCardScale(t: Float, tm: LassoTiming, transfers: Boolean): Float {
    // La corde se resserre : la carte se tasse un peu, puis se soulève
    val squash = trickSmooth(trickSeg(t, tm.wrapAt + tm.wrapLen * 0.5f, 120f)) * (1f - trickSmooth(trickSeg(t, tm.pullAt, 120f)))
    if (transfers) {
        if (t >= tm.releaseAt) return 0.93f + 0.07f * trickEaseOutBack(trickSeg(t, tm.releaseAt, LAND_LEN_MS))
        return 1f - 0.04f * squash + 0.1f * lassoLift(t, tm, true)
    }
    return 1f - 0.04f * squash * (1f - trickSmooth(trickSeg(t, tm.releaseAt, tm.releaseLen)))
}

/** Inclinaison de la carte : elle penche dans le sens du tirage ; sans siège libre, elle secoue la tête en revenant. */
private fun lassoCardTilt(t: Float, tm: LassoTiming, transfers: Boolean, direction: Float): Float {
    if (transfers) return lassoLift(t, tm, true) * 7f * direction
    val back = trickSeg(t, tm.releaseAt, 300f)
    return if (back > 0f) sin(back * 18f) * 6f * (1f - back) else 0f
}

/**
 * Plan de Raccord invisible, plein écran, sans toucher. [move] : la carte déplacée (sièges de départ et d'arrivée ; [TrickMove.toRoom] null si la
 * salle de La Corde est pleine). [originRoom] et [originSeat] : La Corde, d'où part la corde (même camp que la carte déplacée). [measures] : grilles 2×2 des
 * salles (voir [TOP_GRID_KEY_BASE]), dans le repère de la fenêtre ; [top] : haut de cet écran dans la fenêtre. Se rejoue à chaque changement de [key] ;
 * ne montre rien en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun RaccordInvisibleOverlay(
    move: TrickMove?, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), top: Float = 0f, roomCount: Int = 3, originRoom: Int = 0, originSeat: Int = 0,
) {
    val motion = rememberMotionEnabled()
    val transfers = move?.toRoom != null
    val tm = if (transfers) NormalTiming else FizzleTiming
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(tm.total.toInt(), easing = LinearEasing))
        }
    }
    val density = LocalDensity.current
    if (move == null || !(motion || frozenProgress != null)) return
    val time: () -> Float = { (frozenProgress ?: progress.value) * tm.total }
    val gapPx = with(density) { ROOM_SLOT_GAP_DP.dp.toPx() }
    // Les salles annoncent leurs grilles dès la première image de la scène ; les aperçus figés, rendus en une seule image, se contentent d'une estimation
    val mayGuess = frozenProgress != null || LocalInspectionMode.current
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        fun seatRect(room: Int, seat: Int): Rect? =
            measures[gridKey(move.inTopGrid, room)]?.translate(0f, -top)?.let { slotRect(it, seat, move.inTopGrid, gapPx) }
                ?: if (mayGuess) guessedSeatRect(room, seat, move.inTopGrid, roomCount, w, h) else null

        val src = seatRect(originRoom, originSeat) ?: return@BoxWithConstraints
        val from = seatRect(move.fromRoom, move.fromSeat) ?: return@BoxWithConstraints
        val to = move.toRoom?.let { seatRect(it, move.toSeat) ?: return@BoxWithConstraints }
        val direction = if (to != null && to.center.x < from.center.x) -1f else 1f
        Box(
            Modifier.fillMaxSize().drawBehind {
                val t = time()
                if (t < tm.total) drawStage(t, tm, from, to, src)
            }.drawWithContent {
                drawContent()
                val t = time()
                if (t > 0f && t < tm.total) drawLasso(t, tm, from, to, src)
            },
        ) {
            GhostCard(move.face, from, time) { t ->
                val shift = lassoCardShift(t, tm, from, to, src)
                translationX = shift.x
                translationY = shift.y
                val s = lassoCardScale(t, tm, transfers)
                scaleX = s
                scaleY = s
                rotationZ = lassoCardTilt(t, tm, transfers, direction)
            }
        }
    }
}

/** Derrière la carte : la vignette qui assombrit le plateau, le halo chaud autour du film tiré et son ombre portée. */
private fun DrawScope.drawStage(t: Float, tm: LassoTiming, from: Rect, to: Rect?, src: Rect) {
    val transfers = to != null
    val dim = trickSmooth(trickSeg(t, 0f, 220f)) * (1f - trickSmooth(trickSeg(t, tm.total - 260f, 260f)))
    if (dim <= 0f) return
    val w = size.width
    val h = size.height
    drawRect(Color.Black.copy(alpha = 0.2f * dim))
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f * dim)), Offset(w / 2f, h / 2f), hypot(w, h) * 0.55f))

    val cc = from.center + lassoCardShift(t, tm, from, to, src)
    val scale = lassoCardScale(t, tm, transfers)
    val rel = trickSmooth(trickSeg(t, tm.releaseAt, tm.releaseLen + 150f))
    val glow = trickSmooth(trickSeg(t, tm.wrapAt, tm.wrapLen)) * (1f - rel) * dim
    if (glow > 0f) {
        val r = from.height * 0.95f
        drawCircle(Brush.radialGradient(listOf(RopeGlow.copy(alpha = 0.3f * glow), Color.Transparent), cc, r), r, cc)
    }
    // Ombre portée : plus la carte est soulevée, plus elle s'éloigne et s'étale
    val lift = lassoLift(t, tm, transfers) * dim
    if (lift > 0.02f) {
        val sw = from.width * scale * (1f + 0.08f * lift)
        val sh = from.height * scale * (1f + 0.08f * lift)
        val center = cc + Offset(0f, from.height * 0.14f * lift)
        drawRoundRect(Color.Black.copy(alpha = 0.4f * lift), Offset(center.x - sw / 2f, center.y - sh / 2f), Size(sw, sh), CornerRadius(8.dp.toPx()))
    }
}

/** Une corde tressée : ombre portée, âme sombre, chanvre, reflet et torsade. [point] donne le point à la fraction demandée de la longueur ([upTo] : fraction tracée). */
private inline fun DrawScope.ropeLayers(width: Float, alpha: Float, segments: Int, upTo: Float, point: (Float) -> Offset) {
    if (alpha <= 0f || upTo <= 0f) return
    val shadow = Offset(width * 0.25f, width * 0.5f)
    var prev = point(0f)
    for (i in 1..segments) {
        val p = point(i * upTo / segments)
        drawLine(Color.Black.copy(alpha = 0.3f * alpha), prev + shadow, p + shadow, width + 1.dp.toPx(), StrokeCap.Round)
        prev = p
    }
    prev = point(0f)
    for (i in 1..segments) {
        val p = point(i * upTo / segments)
        drawLine(RopeShade.copy(alpha = alpha), prev, p, width, StrokeCap.Round)
        prev = p
    }
    prev = point(0f)
    for (i in 1..segments) {
        val p = point(i * upTo / segments)
        drawLine(RopeHemp.copy(alpha = alpha), prev, p, width * 0.74f, StrokeCap.Round)
        prev = p
    }
    // Reflet et torsade : un trait clair décalé vers la lumière, et une petite oblique sombre à chaque segment
    val lightOff = Offset(-width * 0.13f, -width * 0.16f)
    val half = width * 0.34f
    prev = point(0f)
    for (i in 1..segments) {
        val p = point(i * upTo / segments)
        drawLine(RopeLight.copy(alpha = 0.75f * alpha), prev + lightOff, p + lightOff, width * 0.2f, StrokeCap.Round)
        val dx = p.x - prev.x
        val dy = p.y - prev.y
        val l = hypot(dx, dy)
        if (l > 0.5f) {
            val ux = dx / l
            val uy = dy / l
            drawLine(
                RopeShade.copy(alpha = 0.55f * alpha), Offset(p.x - uy * half - ux * half, p.y + ux * half - uy * half),
                Offset(p.x + uy * half + ux * half, p.y - ux * half + uy * half), 1.2.dp.toPx(),
            )
        }
        prev = p
    }
}

private fun DrawScope.drawKnotTail(c: Offset, r: Float, alpha: Float, angle: Float) {
    val tip = c + Offset(cos(angle), sin(angle)) * r * 2.3f
    drawLine(RopeShade.copy(alpha = alpha), c, tip, r * 0.7f, StrokeCap.Round)
    drawLine(RopeHemp.copy(alpha = alpha), c, tip, r * 0.42f, StrokeCap.Round)
}

/** Un nœud de chanvre en [c], de rayon [r], avec deux bouts qui dépassent vers [angle] (radians). */
private fun DrawScope.drawKnot(c: Offset, r: Float, alpha: Float, angle: Float) {
    if (alpha <= 0f) return
    drawKnotTail(c, r, alpha, angle - 0.55f)
    drawKnotTail(c, r, alpha, angle + 0.55f)
    drawCircle(Color.Black.copy(alpha = 0.3f * alpha), r * 1.2f, c + Offset(r * 0.2f, r * 0.35f))
    drawCircle(RopeShade.copy(alpha = alpha), r * 1.1f, c)
    drawCircle(RopeHemp.copy(alpha = alpha), r * 0.85f, c)
    drawCircle(RopeLight.copy(alpha = 0.8f * alpha), r * 0.35f, c - Offset(r * 0.25f, r * 0.3f))
}

/** Par-dessus la carte : la corde (de La Corde à la carte), ses trois tours et son nœud, l'alerte de la version sans siège libre et la poussière de l'arrivée. */
private fun DrawScope.drawLasso(t: Float, tm: LassoTiming, from: Rect, to: Rect?, src: Rect) {
    val transfers = to != null
    val cc = from.center + lassoCardShift(t, tm, from, to, src)
    val scale = lassoCardScale(t, tm, transfers)
    val hw = from.width / 2f * scale
    val hh = from.height / 2f * scale

    val ext = trickSmooth(trickSeg(t, tm.throwAt, tm.throwLen))
    val wrap = trickSmooth(trickSeg(t, tm.wrapAt, tm.wrapLen))
    val rel = trickSmooth(trickSeg(t, tm.releaseAt, tm.releaseLen))
    val wrapAmt = wrap * (1f - rel)
    val ropeAlpha = 1f - trickSmooth(trickSeg(t, tm.releaseAt + 60f, tm.total - tm.releaseAt - 60f))

    // L'enroulement commence du côté de La Corde : le premier tour est le plus proche d'elle, la corde le rejoint par le bord de la carte
    val dirSign = if (src.center.x > cc.x) -1f else 1f
    val rowSign = if (src.center.y > cc.y) 1f else -1f
    val first = wrapPoint(cc.x, cc.y, hw, hh, dirSign, rowSign, 0, 0f)
    val start = rayExit(src.center.x, src.center.y, src.width / 2f, src.height / 2f, first.x - src.center.x, first.y - src.center.y)

    // La corde file vers la carte, puis (au dénouement) se rétracte vers La Corde
    val retract = trickSmooth(trickSeg(t, tm.releaseAt + 60f, 260f))
    val reach = Offset(start.x + (first.x - start.x) * ext, start.y + (first.y - start.y) * ext)
    val end = reach + (start - reach) * retract
    val len = hypot(end.x - start.x, end.y - start.y)
    // Tension : elle pend en vol, se tend à l'enroulement et au tirage, retombe quand le nœud lâche
    val taut = wrap * (1f - rel)
    val sag = len * (0.1f - 0.08f * taut + 0.16f * rel)
    val strain = if (transfers) 0f else trickSmooth(trickSeg(t, tm.pullAt, 100f)) * (1f - rel)
    val amp = len * 0.05f * (1f - ext) + 2.5.dp.toPx() * strain * sin(t * 0.06f)
    val phase = t * 0.02f

    if (len > 1f) {
        ropeLayers(6.dp.toPx(), ropeAlpha, ROPE_SEGMENTS, 1f) { s -> ropeAt(start.x, start.y, end.x, end.y, sag, amp, phase, s) }
    }
    // Les trois tours, l'un après l'autre, puis le nœud
    if (wrapAmt > 0f) {
        for (row in 0..2) {
            val p = (wrapAmt * 3f - row).coerceIn(0f, 1f)
            ropeLayers(5.dp.toPx(), 1f, WRAP_SEGMENTS, p) { s -> wrapPoint(cc.x, cc.y, hw, hh, dirSign, rowSign, row, s) }
        }
        val knot = trickSmooth(((wrapAmt - 0.85f) / 0.15f).coerceIn(0f, 1f))
        drawKnot(wrapPoint(cc.x, cc.y, hw, hh, dirSign, rowSign, 2, 1f), 4.5.dp.toPx(), knot, if (dirSign > 0f) 0f else PI.toFloat())
    }
    // Les deux bouts : celui qui sort de La Corde, et celui qui file dans l'air tant que la corde n'a pas atteint la carte
    drawKnot(start, 4.dp.toPx(), ropeAlpha * (ext * 6f).coerceIn(0f, 1f), atan2(first.y - start.y, first.x - start.x) + PI.toFloat())
    if (ext < 1f && ext > 0f) drawKnot(end, 3.5.dp.toPx(), 1f, atan2(end.y - start.y, end.x - start.x))

    if (to != null) {
        drawDust(t, tm, to)
    } else {
        // Salle pleine : La Corde rougit au moment où la corde se tend
        val a = trickSmooth(trickSeg(t, tm.pullAt, 100f)) * (1f - trickSmooth(trickSeg(t, tm.releaseAt + 100f, 260f))) * (0.7f + 0.3f * sin(t * 0.03f))
        if (a > 0f) {
            val pad = 2.dp.toPx()
            val tl = Offset(src.left - pad, src.top - pad)
            val sz = Size(src.width + 2f * pad, src.height + 2f * pad)
            drawRoundRect(BlockedRed.copy(alpha = 0.16f * a), tl, sz, CornerRadius(8.dp.toPx()))
            drawRoundRect(BlockedRed.copy(alpha = 0.9f * a), tl, sz, CornerRadius(8.dp.toPx()), style = Stroke(2.5.dp.toPx()))
        }
    }
}

/** Poussière au pied de la carte quand elle se pose : un anneau plat qui s'étale et une dizaine de grains qui montent et s'éteignent. */
private fun DrawScope.drawDust(t: Float, tm: LassoTiming, seat: Rect) {
    val u = trickSeg(t, tm.releaseAt, DUST_MS)
    if (u <= 0f || u >= 1f) return
    val baseY = seat.bottom - 2.dp.toPx()
    val ring = 1f - (1f - u) * (1f - u)
    val rw = seat.width * (0.5f + 0.7f * ring)
    val rh = seat.width * (0.08f + 0.12f * ring)
    drawOval(Dust.copy(alpha = 0.35f * (1f - u)), Offset(seat.center.x - rw, baseY - rh), Size(rw * 2f, rh * 2f), style = Stroke(1.5.dp.toPx()))
    for (k in 0 until 10) {
        val spread = (trickHash(k * 7 + 3) - 0.5f) * 2f
        val rise = 0.4f + trickHash(k * 7 + 5) * 0.8f
        val p = Offset(seat.center.x + spread * seat.width * (0.45f + 0.35f * ring), baseY - rise * seat.width * 0.35f * ring)
        drawCircle(Dust.copy(alpha = 0.4f * (1f - u)), (1.5f + trickHash(k * 7 + 1) * 2.5f).dp.toPx() * (0.6f + u), p)
    }
}
