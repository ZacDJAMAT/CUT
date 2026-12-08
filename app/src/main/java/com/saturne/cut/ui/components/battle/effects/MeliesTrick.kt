package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.LOBBY_CARD_SCALE
import com.saturne.cut.ui.components.battle.LOBBY_SEAT_BASE
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.lobbyOffset
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Trucage, aux couleurs du « Voyage dans la Lune » (Méliès, 1902). Tout le plan est joué comme une vieille bobine : image sépia, grain, rayures et
 * scintillement, un iris qui s'ouvre sur la carte visée, puis le trucage à l'arrêt de caméra de Méliès : la carte disparaît dans un nuage de fumée,
 * une fusée en forme d'obus passe devant la Lune et la dépose dans un siège libre d'une autre salle, où elle reparaît sous un coloriage fait à la main.
 * Sans siège libre, la fumée se dissipe et la carte est toujours là (repli : [TRUCAGE_FIZZLE_MILLIS]).
 */
const val TRUCAGE_MILLIS = 2400

/** Durée de la version sans transfert : la carte disparaît dans la fumée puis revient à sa place. */
const val TRUCAGE_FIZZLE_MILLIS = 1900

/** Instant (ms depuis le début de la scène) où la fusée touche la salle d'arrivée : le choc de l'écran et la vibration partent là. */
const val TRUCAGE_LAND_MS = 1750

private const val IRIS_MS = 380f
private const val POOF_MS = 650f
private const val POOF_LEN_MS = 750f
private const val LAUNCH_MS = 900f
private const val LAND_MS = TRUCAGE_LAND_MS.toFloat()
private const val APPEAR_MS = 1780f
private const val APPEAR_LEN_MS = 420f
private const val SEPIA_OUT_MS = 1850f
private const val SEPIA_OUT_LEN_MS = 450f
private const val TINT_IN_MS = 1780f
private const val TINT_OUT_MS = 2150f
private const val RETURN_MS = 1150f
private const val RETURN_LEN_MS = 320f
private const val FIZZLE_SEPIA_OUT_MS = 1400f
private const val FIZZLE_SEPIA_OUT_LEN_MS = 400f
private const val CAPTION = "Trucage"

private val TrickSepia = Color(0xFFB08D57)
private val TrickShadow = Color(0xFF3B2A14)
private val TrickInk = Color(0xFF2B2118)
private val TrickCream = Color(0xFFF3EBD6)
private val TrickSmoke = Color(0xFFEFE8D8)
private val TrickSmokeShade = Color(0xFFA8A090)
private val TrickMoonLight = Color(0xFFF0E6C6)
private val TrickMoonShade = Color(0xFFBFB085)

/** Les trois encres du coloriage à la main : rose, bleu ciel, jaune, posées un peu à côté du trait. */
private val TrickTints = listOf(Color(0xFFFF4D8D), Color(0xFF3FD2FF), Color(0xFFFFD84A))

/** Cratères de la Lune : abscisse, ordonnée et rayon, en fraction du rayon de la Lune. */
private val MoonCraters = listOf(
    Triple(-0.55f, 0.45f, 0.16f), Triple(0.5f, 0.55f, 0.12f), Triple(0.08f, -0.62f, 0.1f), Triple(0.62f, -0.2f, 0.08f), Triple(-0.7f, -0.2f, 0.09f),
)

/**
 * La carte que Trucage ou Raccord invisible déplace, vue par l'écran : [fromRoom] et [fromSeat] (siège de départ), [toRoom] et [toSeat] (siège d'arrivée, [toRoom] null
 * si aucun siège n'est libre : la carte reste en place), [inTopGrid] : la carte est dans la grille du haut (camp adverse), [face] : son visage.
 */
@Immutable
data class TrickMove(val fromRoom: Int, val fromSeat: Int, val toRoom: Int?, val toSeat: Int, val inTopGrid: Boolean, val face: CardFaceUi)

internal fun gridKey(top: Boolean, room: Int) = (if (top) TOP_GRID_KEY_BASE else BOTTOM_GRID_KEY_BASE) - room

/**
 * Emplacement du siège [seat] dans la grille 2×2 [grid] (rectangle mesuré, dans le repère de l'écran). Largeur et hauteur de la grille donnent
 * à la fois la taille d'un siège et l'écart, même si la salle est agrandie : l = 2s + g et h = 2sr + g, où r est le rapport d'une carte.
 */
internal fun slotRect(grid: Rect, seat: Int, top: Boolean, gapFallbackPx: Float): Rect {
    val ratio = CardSize.BOARD.heightDp / CardSize.BOARD.widthDp
    var slotW = (grid.height - grid.width) / (2f * (ratio - 1f))
    var gap = grid.width - 2f * slotW
    if (slotW <= 0f || gap < 0f) {
        gap = gapFallbackPx
        slotW = (grid.width - gap) / 2f
    }
    val slotH = slotW * ratio
    if (seat >= LOBBY_SEAT_BASE) {
        val (x, y) = lobbyOffset(seat - LOBBY_SEAT_BASE, slotW, slotH, gap, top)
        return Rect(grid.left + x, grid.top + y, grid.left + x + slotW * LOBBY_CARD_SCALE, grid.top + y + slotH * LOBBY_CARD_SCALE)
    }
    // La grille du haut est retournée : sa rangée près de la stèle (sièges 0 et 1) est en bas
    val row = if (top) 1 - seat / 2 else seat / 2
    val left = grid.left + (seat % 2) * (slotW + gap)
    val topY = grid.top + row * (slotH + gap)
    return Rect(left, topY, left + slotW, topY + slotH)
}

internal fun trickSmooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun trickEaseOutBack(x: Float): Float {
    val t = x.coerceIn(0f, 1f) - 1f
    val c = 1.6f
    return 1f + (c + 1f) * t * t * t + c * t * t
}

/** Avancement (0 à 1) de la plage qui commence à [start] et dure [len] ms. */
internal fun trickSeg(t: Float, start: Float, len: Float) = ((t - start) / len).coerceIn(0f, 1f)

/** Bruit déterministe sans allocation : un nombre entre 0 et 1 pour chaque entier. */
internal fun trickHash(n: Int): Float {
    var x = n * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFFFF) / 16777215f
}

/**
 * Plan de Trucage, plein écran, sans toucher. [trick] : la carte déplacée. [measures] : grilles 2×2 des salles (voir [TOP_GRID_KEY_BASE]), dans le
 * repère de la fenêtre ; [top] : haut de cet écran dans la fenêtre. Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites.
 * [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun TrucageOverlay(
    trick: TrickMove?, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), top: Float = 0f, roomCount: Int = 3,
) {
    val motion = rememberMotionEnabled()
    val transfers = trick?.toRoom != null
    val total = if (transfers) TRUCAGE_MILLIS else TRUCAGE_FIZZLE_MILLIS
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(total, easing = LinearEasing))
        }
    }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val caption = remember(textMeasurer) {
        textMeasurer.measure(CAPTION, TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 13.sp))
    }
    if (trick == null || !(motion || frozenProgress != null)) return
    val time: () -> Float = { (frozenProgress ?: progress.value) * total }
    val gapPx = with(density) { ROOM_SLOT_GAP_DP.dp.toPx() }
    // Les salles annoncent leurs grilles dès la première image de la scène ; les aperçus figés, rendus en une seule image, se contentent d'une estimation
    val mayGuess = frozenProgress != null || LocalInspectionMode.current
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        fun seatRect(room: Int): Rect? {
            val seat = if (room == trick.fromRoom) trick.fromSeat else trick.toSeat
            return measures[gridKey(trick.inTopGrid, room)]?.translate(0f, -top)?.let { slotRect(it, seat, trick.inTopGrid, gapPx) }
                ?: if (mayGuess) guessedSeatRect(room, seat, trick.inTopGrid, roomCount, w, h) else null
        }
        val from = seatRect(trick.fromRoom) ?: return@BoxWithConstraints
        val to = trick.toRoom?.let { seatRect(it) ?: return@BoxWithConstraints }
        Box(
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                val t = time()
                if (t > 0f && t < total) drawTrick(t, from, to, caption)
            },
        ) {
            // La carte visée, posée dans son siège de départ : elle tremble à l'arrêt de caméra, puis disparaît dans la fumée
            GhostCard(trick.face, from, time) { t ->
                val gone = t >= POOF_MS + 40f
                val back = if (transfers) 0f else trickSeg(t, RETURN_MS, RETURN_LEN_MS)
                alpha = if (!gone) 1f else if (transfers) 0f else trickSmooth(back * 2f)
                val shake = trickSmooth(trickSeg(t, 380f, 120f)) * (1f - trickSeg(t, 560f, 90f))
                translationX = sin(t * 0.09f) * 1.5.dp.toPx() * shake
                // Sans siège libre, elle revient en secouant la tête
                if (back > 0f) {
                    rotationZ = sin(back * 18f) * 5f * (1f - back)
                    scaleX = 0.9f + 0.1f * back
                    scaleY = scaleX
                }
            }
            // La même carte, déposée par la fusée dans le siège d'arrivée
            if (to != null) {
                GhostCard(trick.face, to, time) { t ->
                    val a = trickSeg(t, APPEAR_MS, APPEAR_LEN_MS)
                    alpha = (a * 3f).coerceIn(0f, 1f)
                    scaleX = 0.55f + 0.45f * trickEaseOutBack(a)
                    scaleY = scaleX
                    rotationZ = (1f - a) * -6f
                }
            }
        }
    }
}

/** Estimation du siège quand la salle n'a pas encore mesuré sa grille : colonnes des salles réparties sur la largeur, rangées des deux grilles au tiers et à la moitié de la hauteur. */
internal fun guessedSeatRect(room: Int, seat: Int, top: Boolean, roomCount: Int, w: Float, h: Float): Rect {
    val slotW = w * 0.142f
    val slotH = slotW * (CardSize.BOARD.heightDp / CardSize.BOARD.widthDp)
    // Aperçus seulement : une place de Loge est estimée comme le siège de même rang
    @Suppress("NAME_SHADOWING") val seat = if (seat >= LOBBY_SEAT_BASE) (seat - LOBBY_SEAT_BASE) % 4 else seat
    val cx = (room + 0.5f) / roomCount * w + (if (seat % 2 == 0) -0.082f else 0.082f) * w
    val cy = h * (if (top) 0.28f - 0.09f * (seat / 2) else 0.575f + 0.09f * (seat / 2))
    return Rect(cx - slotW / 2f, cy - slotH / 2f, cx + slotW / 2f, cy + slotH / 2f)
}

/** Une vraie carte posée sur [rect], dont [look] règle l'apparence à chaque image ([time] : instant de la scène, en ms). */
@Composable
internal fun GhostCard(face: CardFaceUi, rect: Rect, time: () -> Float, look: GraphicsLayerScope.(Float) -> Unit) {
    val density = LocalDensity.current
    BattleCard(
        card = face, size = CardSize.BOARD, width = with(density) { rect.width.toDp() },
        modifier = Modifier
            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
            .graphicsLayer { look(time()) },
    )
}

/** Trajet de la fusée : un arc qui passe par le centre de la Lune, au-dessus des deux salles. */
private class Flight(val p0: Offset, val c: Offset, val p1: Offset, val moon: Offset) {
    fun at(u: Float): Offset {
        val v = 1f - u
        return Offset(v * v * p0.x + 2f * v * u * c.x + u * u * p1.x, v * v * p0.y + 2f * v * u * c.y + u * u * p1.y)
    }

    fun angle(u: Float): Float {
        val v = 1f - u
        val dx = 2f * v * (c.x - p0.x) + 2f * u * (p1.x - c.x)
        val dy = 2f * v * (c.y - p0.y) + 2f * u * (p1.y - c.y)
        return Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
    }
}

private fun DrawScope.drawTrick(t: Float, from: Rect, to: Rect?, caption: TextLayoutResult) {
    val transfers = to != null
    val w = size.width
    val h = size.height
    val sepiaOut = if (transfers) trickSeg(t, SEPIA_OUT_MS, SEPIA_OUT_LEN_MS) else trickSeg(t, FIZZLE_SEPIA_OUT_MS, FIZZLE_SEPIA_OUT_LEN_MS)
    val film = trickSmooth(trickSeg(t, 0f, 300f)) * (1f - trickSmooth(sepiaOut))

    // Fumée de l'arrêt de caméra : la carte s'efface
    drawPuff(from.center, from.height * 0.85f, trickSeg(t, POOF_MS, POOF_LEN_MS), seed = 11)
    if (to != null) {
        // La Lune, la fusée qui la traverse et sa traînée de fumée
        val moonR = w * 0.12f
        val mid = (from.center + to.center) / 2f
        val apexY = (min(from.center.y, to.center.y) - h * 0.22f).coerceAtLeast(moonR * 1.3f)
        val flight = Flight(from.center, Offset(mid.x, 2f * apexY - mid.y), to.center, Offset(mid.x, apexY))
        val moonAlpha = trickSmooth(trickSeg(t, 700f, 250f)) * (1f - trickSmooth(trickSeg(t, 1650f, 250f)))
        val pass = (t - (LAUNCH_MS + LAND_MS) / 2f) / 160f
        drawMoon(flight.moon, moonR, moonAlpha, squint = exp(-pass * pass))
        drawPuff(from.center, from.height * 0.5f, trickSeg(t, LAUNCH_MS - 50f, 450f), seed = 47)
        if (t in LAUNCH_MS..LAND_MS) {
            val u = trickSmooth(trickSeg(t, LAUNCH_MS, LAND_MS - LAUNCH_MS))
            val r = from.height * 0.27f
            for (k in 10 downTo 1) {
                val uk = u - k * 0.035f
                if (uk <= 0f) continue
                val fade = 1f - k / 11f
                val p = flight.at(uk)
                val rr = r * (0.35f + 0.07f * k)
                drawCircle(TrickSmokeShade.copy(alpha = 0.6f * fade), rr, p + Offset(rr * 0.12f, rr * 0.16f))
                drawCircle(TrickSmoke.copy(alpha = 0.75f * fade), rr * 0.92f, p)
            }
            drawRocket(flight.at(u), flight.angle(u), r, 1f - trickSmooth(trickSeg(t, LAND_MS - 80f, 80f)))
        }
        // Arrivée : un second nuage, plus petit, sur le siège d'arrivée
        drawPuff(to.center, to.height * 0.75f, trickSeg(t, LAND_MS - 60f, 600f), seed = 29)
    } else {
        // Sans siège libre : un dernier nuage au retour de la carte
        drawPuff(from.center, from.height * 0.6f, trickSeg(t, RETURN_MS - 80f, 520f), seed = 29)
    }

    drawFilm(t, film)
    // Le coloriage à la main, posé sur la carte d'arrivée pendant que le sépia s'efface
    if (to != null) {
        val tint = trickSmooth(trickSeg(t, TINT_IN_MS, 200f)) * (1f - trickSmooth(trickSeg(t, TINT_OUT_MS, TRUCAGE_MILLIS - TINT_OUT_MS)))
        drawTints(to, tint, (t / 110f).toInt())
    }
    drawIris(from, trickSmooth(trickSeg(t, 0f, IRIS_MS)))

    // Carton du film, comme un intertitre de 1902
    val out = if (transfers) 1750f else 1300f
    val captionAlpha = trickSmooth(trickSeg(t, IRIS_MS, 260f)) * (1f - trickSmooth(trickSeg(t, out, 300f)))
    if (captionAlpha > 0f) {
        val pos = Offset((w - caption.size.width) / 2f, h * 0.9f)
        drawText(caption, color = TrickInk, topLeft = pos + Offset(1.dp.toPx(), 1.dp.toPx()), alpha = captionAlpha)
        drawText(caption, color = TrickCream, topLeft = pos, alpha = captionAlpha)
    }
}

/** Grain de la pellicule : teinte sépia, vignettage, scintillement, rayures verticales et poussières, qui changent toutes les 70 ms. */
private fun DrawScope.drawFilm(t: Float, amount: Float) {
    if (amount <= 0f) return
    val w = size.width
    val h = size.height
    drawRect(TrickSepia, alpha = 0.94f * amount, blendMode = BlendMode.Color)
    drawRect(TrickShadow, alpha = 0.16f * amount, blendMode = BlendMode.Multiply)
    drawRect(
        Brush.radialGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f * amount)),
            center = Offset(w / 2f, h / 2f), radius = hypot(w, h) * 0.6f,
        ),
    )
    val frame = (t / 70f).toInt()
    drawRect(Color.Black.copy(alpha = (0.05f + 0.09f * trickHash(frame * 7 + 1)) * amount))
    for (i in 0 until 4) {
        val s = frame * 13 + i * 101
        if (trickHash(s) > 0.7f) continue
        val x = trickHash(s + 5) * w
        val y = trickHash(s + 9) * h * 0.6f
        drawLine(
            TrickCream.copy(alpha = 0.3f * amount), Offset(x, y), Offset(x + (trickHash(s + 3) - 0.5f) * 6.dp.toPx(), y + (0.2f + trickHash(s + 2) * 0.5f) * h),
            strokeWidth = 1.dp.toPx(),
        )
    }
    for (i in 0 until 26) {
        val s = frame * 31 + i * 17
        val bright = i % 3 == 0
        drawCircle(
            (if (bright) TrickCream else Color.Black).copy(alpha = (if (bright) 0.35f else 0.45f) * amount),
            (0.6f + trickHash(s + 2) * 1.4f).dp.toPx(), Offset(trickHash(s) * w, trickHash(s + 1) * h),
        )
    }
}

/** L'iris : tout est noir sauf un disque autour de [from], qui s'agrandit jusqu'à découvrir l'écran. */
private fun DrawScope.drawIris(from: Rect, u: Float) {
    if (u >= 1f) return
    val reach = hypot(size.width, size.height)
    val start = from.height * 0.75f
    val r = start + (reach - start) * u
    val hole = Path().apply { addOval(Rect(from.center, r)) }
    clipPath(hole, clipOp = ClipOp.Difference) { drawRect(Color.Black) }
    drawCircle(TrickCream.copy(alpha = 0.55f * (1f - u)), r, from.center, style = Stroke(2.dp.toPx()))
}

/** Un nuage de fumée qui gonfle puis se dissipe : [u] de 0 à 1. */
private fun DrawScope.drawPuff(center: Offset, radius: Float, u: Float, seed: Int) {
    if (u <= 0f || u >= 1f) return
    val grow = 1f - (1f - u) * (1f - u)
    val alpha = ((1f - u) * 1.6f).coerceAtMost(1f)
    for (i in 0 until 9) {
        val a = trickHash(seed + i) * 2f * PI.toFloat()
        val d = (0.25f + trickHash(seed + i + 40) * 0.75f) * radius * grow
        val r = radius * (0.38f + trickHash(seed + i + 80) * 0.3f) * (0.5f + 0.7f * grow)
        val c = center + Offset(cos(a) * d, sin(a) * d * 0.8f - radius * 0.25f * grow)
        drawCircle(TrickSmokeShade.copy(alpha = alpha * 0.9f), r, c + Offset(r * 0.12f, r * 0.16f))
        drawCircle(TrickSmoke.copy(alpha = alpha), r * 0.94f, c)
    }
}

/** La Lune de Méliès : un visage rond aux cratères, qui plisse l'œil quand la fusée passe devant ([squint] de 0 à 1). */
private fun DrawScope.drawMoon(c: Offset, r: Float, alpha: Float, squint: Float) {
    if (alpha <= 0f) return
    drawCircle(Brush.radialGradient(listOf(TrickMoonLight.copy(alpha = 0.35f * alpha), Color.Transparent), c, r * 1.7f), r * 1.7f, c)
    drawCircle(
        Brush.radialGradient(
            listOf(TrickMoonLight.copy(alpha = alpha), TrickMoonShade.copy(alpha = alpha)), Offset(c.x - r * 0.25f, c.y - r * 0.25f), r * 1.35f,
        ),
        r, c,
    )
    for ((dx, dy, rr) in MoonCraters) {
        val p = c + Offset(dx * r, dy * r)
        drawCircle(TrickMoonShade.copy(alpha = 0.55f * alpha), rr * r, p)
        drawCircle(TrickMoonLight.copy(alpha = 0.5f * alpha), rr * r * 0.7f, p - Offset(rr * r * 0.15f, rr * r * 0.15f))
    }
    val ink = TrickInk.copy(alpha = alpha)
    val stroke = r * 0.07f
    for (side in listOf(-1f, 1f)) {
        val ex = c.x + side * r * 0.34f
        val ey = c.y - r * 0.12f
        val ry = r * 0.17f * (1f - squint * 0.85f)
        drawOval(ink, Offset(ex - r * 0.11f, ey - ry), Size(r * 0.22f, ry * 2f))
        drawLine(ink, Offset(c.x + side * r * 0.55f, c.y - r * 0.38f), Offset(c.x + side * r * 0.2f, c.y - r * 0.3f), stroke, StrokeCap.Round)
    }
    drawLine(ink, Offset(c.x, c.y - r * 0.05f), Offset(c.x - r * 0.06f, c.y + r * 0.12f), stroke * 0.8f, StrokeCap.Round)
    drawLine(ink, Offset(c.x - r * 0.06f, c.y + r * 0.12f), Offset(c.x + r * 0.05f, c.y + r * 0.14f), stroke * 0.8f, StrokeCap.Round)
    drawArc(
        ink, startAngle = 15f, sweepAngle = 150f, useCenter = false, topLeft = Offset(c.x - r * 0.36f, c.y + r * 0.12f),
        size = Size(r * 0.72f, r * 0.4f), style = Stroke(stroke, cap = StrokeCap.Round),
    )
}

/** L'obus de Méliès, nez vers [angle] degrés : coque ronde à bandes, hublot et deux ailerons. [r] : demi-hauteur de référence. */
private fun DrawScope.drawRocket(c: Offset, angle: Float, r: Float, alpha: Float) {
    if (alpha <= 0f) return
    val l = r * 2.4f
    val hr = r * 0.62f
    val hull = Path().apply {
        moveTo(-l * 0.5f, -hr)
        lineTo(l * 0.12f, -hr)
        cubicTo(l * 0.38f, -hr, l * 0.52f, -hr * 0.45f, l * 0.55f, 0f)
        cubicTo(l * 0.52f, hr * 0.45f, l * 0.38f, hr, l * 0.12f, hr)
        lineTo(-l * 0.5f, hr)
        close()
    }
    val fin = Path().apply {
        moveTo(-l * 0.5f, -hr)
        lineTo(-l * 0.7f, -hr * 1.65f)
        lineTo(-l * 0.22f, -hr)
        close()
    }
    val stroke = r * 0.07f
    withTransform({ translate(c.x, c.y); rotate(angle, Offset.Zero) }) {
        drawPath(fin, TrickInk.copy(alpha = alpha))
        withTransform({ scale(1f, -1f, Offset.Zero) }) { drawPath(fin, TrickInk.copy(alpha = alpha)) }
        drawPath(
            hull,
            Brush.verticalGradient(listOf(TrickCream.copy(alpha = alpha), Color(0xFFC9BFA3).copy(alpha = alpha), Color(0xFF8E8468).copy(alpha = alpha)), -hr, hr),
        )
        drawPath(hull, TrickInk.copy(alpha = alpha), style = Stroke(stroke))
        for (x in listOf(-l * 0.18f, l * 0.02f)) drawLine(TrickInk.copy(alpha = alpha), Offset(x, -hr), Offset(x, hr), stroke * 0.9f)
        drawCircle(TrickInk.copy(alpha = alpha), hr * 0.42f, Offset(l * 0.28f, 0f))
        drawCircle(TrickCream.copy(alpha = alpha * 0.85f), hr * 0.27f, Offset(l * 0.28f, 0f))
    }
}

/** Le coloriage à la main : trois aplats rose, bleu et jaune sur la carte, chacun un peu décalé du trait et qui tremble d'une image à l'autre. */
private fun DrawScope.drawTints(card: Rect, amount: Float, frame: Int) {
    if (amount <= 0f) return
    val parts = listOf(
        Rect(card.left, card.top, card.right, card.top + card.height * 0.45f),
        Rect(card.left, card.top + card.height * 0.3f, card.right, card.bottom),
        Rect(card.left + card.width * 0.15f, card.top, card.right - card.width * 0.15f, card.bottom),
    )
    TrickTints.forEachIndexed { i, tint ->
        val dx = (trickHash(frame * 5 + i) - 0.5f) * 3.dp.toPx() + (i - 1) * 2.5.dp.toPx()
        val dy = (trickHash(frame * 5 + i + 9) - 0.5f) * 3.dp.toPx() + (1 - i) * 2.dp.toPx()
        drawRoundRect(tint.copy(alpha = 0.42f * amount), parts[i].topLeft + Offset(dx, dy), parts[i].size, CornerRadius(4.dp.toPx()), blendMode = BlendMode.Screen)
    }
}
