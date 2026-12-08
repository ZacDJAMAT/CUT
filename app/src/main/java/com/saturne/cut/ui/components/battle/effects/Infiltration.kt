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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Infiltration, aux couleurs de « Parasite » (la famille qui s'invite chez les autres) : la carte s'entoure d'un halo vert et envoie une graine dorée vers
 * chaque siège libre du camp adverse. Un projecteur de cérémonie s'allume sur le siège, et le Navet (le logo des Razzie Awards, la framboise des pires films)
 * y tombe d'en haut, se pose avec un petit rebond et une poussière dorée. Le projecteur s'éteint, la carte reste là, flop.
 * Pas de version de repli : sans siège libre, il n'y a aucun Navet et la capacité n'a pas d'animation sur mesure.
 */
const val INFILTRATION_MILLIS = 2100

/** Instant (ms depuis le début de la scène) où le premier Navet touche son siège : le léger choc de l'écran et la vibration partent là. */
const val INFILTRATION_LAND_MS = 970

private const val SRC_RING_LEN_MS = 700f
private const val COMET_AT_MS = 200f
private const val COMET_LEN_MS = 420f
private const val SPOT_AT_MS = 450f
private const val SPOT_IN_MS = 220f
private const val DROP_AT_MS = 640f
private const val DROP_LEN_MS = 330f
private const val BOUNCE_LEN_MS = 260f
private const val SPOT_OUT_AT_MS = 1350f
private const val SPOT_OUT_LEN_MS = 350f
private const val STAGGER_MS = 180f
private const val MOTES = 14

private val ParasiteGreen = Color(0xFF8FBF7A)
private val SpotGold = Color(0xFFFFE9A8)
private val SeedGold = Color(0xFFFFD45C)
private val WarmWhite = Color(0xFFFFF6DC)

/** Nombre de paliers des dégradés doux : assez fins pour qu'aucun palier ne se voie. */
private const val SOFT_STEPS = 12

/** Dégradé radial gaussien de [color] : opaque au centre, nul au bord, en suivant exp(-4x²), sans le segment droit d'un dégradé à deux paliers. */
private fun softStops(color: Color): Array<Pair<Float, Color>> {
    val edge = exp(-4f)
    return Array(SOFT_STEPS) { k ->
        val x = k / (SOFT_STEPS - 1f)
        x to color.copy(alpha = ((exp(-4f * x * x) - edge) / (1f - edge)).coerceIn(0f, 1f))
    }
}

private val GoldSoft = softStops(SpotGold)
private val WarmSoft = softStops(WarmWhite)

/** Vignette : transparente au centre, noire (jusqu'à 55 %) sur les bords, en courbe lisse. */
private val VignetteStops: Array<Pair<Float, Color>> = Array(SOFT_STEPS) { k ->
    val x = k / (SOFT_STEPS - 1f)
    val e = ((x - 0.35f) / 0.65f).coerceIn(0f, 1f)
    x to Color.Black.copy(alpha = 0.55f * e * e * (3f - 2f * e))
}

/** La couche du faisceau se superpose à la scène en lumière additive. */
private val BeamPaint = Paint().apply { blendMode = BlendMode.Plus }

/**
 * Plan d'Infiltration, plein écran, sans toucher. [spawns] : les Navets créés (jamais vide). [originRoom], [originSeat] et [fromTop] : la carte Parasite et sa
 * grille (en haut si elle est adverse) ; les Navets arrivent dans la même salle, dans la grille d'en face ([toTop]). [measures] : grilles 2×2 des salles
 * (voir [TOP_GRID_KEY_BASE]), dans le repère de la fenêtre ; [top] : haut de cet écran dans la fenêtre. Se rejoue à chaque changement de [key] ; ne montre
 * rien en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun InfiltrationOverlay(
    spawns: List<FigurineSpawn>, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), top: Float = 0f, roomCount: Int = 3, originRoom: Int = 0, originSeat: Int = 0, fromTop: Boolean = false,
) {
    val motion = rememberMotionEnabled()
    val total = INFILTRATION_MILLIS.toFloat()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(INFILTRATION_MILLIS, easing = LinearEasing))
        }
    }
    val density = LocalDensity.current
    if (!(motion || frozenProgress != null)) return
    val time: () -> Float = { (frozenProgress ?: progress.value) * total }
    val gapPx = with(density) { ROOM_SLOT_GAP_DP.dp.toPx() }
    val dp1 = with(density) { 1.dp.toPx() }
    val mayGuess = frozenProgress != null || LocalInspectionMode.current
    val toTop = !fromTop
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        fun seatRect(seat: Int, inTop: Boolean): Rect? =
            measures[gridKey(inTop, originRoom)]?.translate(0f, -top)?.let { slotRect(it, seat, inTop, gapPx) }
                ?: if (mayGuess) guessedSeatRect(originRoom, seat, inTop, roomCount, w, h) else null

        val src = seatRect(originSeat, fromTop) ?: return@BoxWithConstraints
        val dests = spawns.map { seatRect(it.seat, toTop) ?: return@BoxWithConstraints }
        Box(
            Modifier.fillMaxSize().drawBehind {
                val t = time()
                if (t < total) drawStage(t, total, src, dests, dp1)
            }.drawWithContent {
                drawContent()
                val t = time()
                if (t <= 0f || t >= total) return@drawWithContent
                for (i in dests.indices) drawArrival(t, i, src, dests[i], dp1)
            },
        ) {
            spawns.forEachIndexed { i, spawn ->
                GhostCard(spawn.face, dests[i], time) { t ->
                    // Le Navet tombe d'en haut en accélérant, un peu penché et trop grand, puis se pose avec un écrasement
                    val d = i * STAGGER_MS
                    val u = trickSeg(t, DROP_AT_MS + d, DROP_LEN_MS)
                    val fall = u * u
                    val bounce = trickSeg(t, DROP_AT_MS + d + DROP_LEN_MS, BOUNCE_LEN_MS)
                    val squash = if (bounce in 0.001f..0.999f) sin(bounce * PI.toFloat()) * (1f - bounce) else 0f
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    alpha = (u * 5f).coerceAtMost(1f)
                    translationY = -(1f - fall) * dests[i].height * 2.2f
                    rotationZ = (if (i % 2 == 0) -9f else 9f) * (1f - fall)
                    val s = 1f + 0.25f * (1f - fall)
                    scaleX = s * (1f + 0.05f * squash)
                    scaleY = s * (1f - 0.08f * squash)
                }
            }
        }
    }
}

/** Derrière les cartes : la vignette, le halo vert de la carte source et le projecteur doré de chaque siège. */
private fun DrawScope.drawStage(t: Float, total: Float, src: Rect, dests: List<Rect>, dp1: Float) {
    val dim = trickSmooth(trickSeg(t, 0f, 220f)) * (1f - trickSmooth(trickSeg(t, total - 300f, 300f)))
    val w = size.width
    val h = size.height
    if (dim > 0f) {
        drawRect(Color.Black.copy(alpha = 0.42f * dim))
        // Vignette : un dégradé aux paliers très fins, sans bord visible
        drawRect(Brush.radialGradient(*VignetteStops, center = Offset(w / 2f, h / 2f), radius = hypot(w, h) * 0.6f), alpha = dim)
    }
    // La carte Parasite : un halo vert qui pulse puis s'éteint
    val ring = trickSmooth(trickSeg(t, 0f, 200f)) * (1f - trickSmooth(trickSeg(t, SRC_RING_LEN_MS - 250f, 250f)))
    if (ring > 0f) {
        val pulse = 0.75f + 0.25f * sin(t * 0.02f)
        drawRoundRect(ParasiteGreen.copy(alpha = 0.9f * ring * pulse), Offset(src.left, src.top), Size(src.width, src.height), CornerRadius(6f * dp1), style = Stroke(3f * dp1))
        val grow = 5f * dp1 * (1f + ring)
        drawRoundRect(
            ParasiteGreen.copy(alpha = 0.3f * ring), Offset(src.left - grow, src.top - grow), Size(src.width + 2f * grow, src.height + 2f * grow),
            CornerRadius(6f * dp1 + grow), style = Stroke(4f * dp1),
        )
    }
    // Un projecteur par siège, comme une vraie lampe de scène (lumière additive : elle éclaire sans voiler)
    for (i in dests.indices) {
        val on = spotLevel(t, i * STAGGER_MS, i)
        if (on > 0f) drawSpotlight(dests[i], on, t, i)
    }
}

/**
 * Intensité (0 à 1) du projecteur du siège [i] : la lampe s'allume en grésillant (quelques sursauts), puis respire à peine, et s'éteint en douceur
 * (l'ampoule met un instant à refroidir).
 */
private fun spotLevel(t: Float, d: Float, i: Int): Float {
    val u = trickSeg(t, SPOT_AT_MS + d, SPOT_IN_MS)
    if (u <= 0f) return 0f
    // Le grésillement est lissé (bruit interpolé entre deux valeurs) pour ne pas faire de saut d'intensité
    val n = t * 0.04f
    val k = n.toInt()
    val f = n - k
    val noise = trickHash(k + i * 31) * (1f - trickSmooth(f)) + trickHash(k + 1 + i * 31) * trickSmooth(f)
    val strike = if (u < 1f) 0.6f + 0.4f * noise else 1f
    val breath = 0.96f + 0.04f * sin(t * 0.011f + i * 2f)
    val out = 1f - trickSmooth(trickSeg(t, SPOT_OUT_AT_MS + d, SPOT_OUT_LEN_MS))
    return trickSmooth(u) * strike * breath * out * out
}

/** Un disque de lumière d'un dégradé [stops], écrasé verticalement (l'ovale de rayons [rx] sur [ry]) autour de [c]. */
private fun DrawScope.softEllipse(stops: Array<Pair<Float, Color>>, c: Offset, rx: Float, ry: Float, alpha: Float) {
    withTransform({ scale(1f, ry / rx, c) }) {
        drawCircle(Brush.radialGradient(*stops, center = c, radius = rx), rx, c, alpha = alpha, blendMode = BlendMode.Plus)
    }
}

/**
 * Un faisceau : un cône de lumière tombant d'une lampe hors de l'écran, au-dessus du siège. Aucun contour : le cône est un ovale très allongé au dégradé
 * gaussien (large et pâle, plus un cœur étroit plus chaud), donc les bords et la pointe se fondent sans palier. Un masque vertical le dissout sous le sol.
 * Au pied, une flaque de lumière écrasée (le sol vu de biais), un halo sur le siège, l'éclat de la lampe et de la poussière qui flotte dans la lumière.
 */
private fun DrawScope.drawSpotlight(r: Rect, a: Float, t: Float, i: Int) {
    val cx = r.center.x
    val lampY = -size.height * 0.04f
    val floorY = r.bottom
    val axis = floorY - lampY
    val floor = Offset(cx, floorY)
    drawIntoCanvas { it.saveLayer(Rect(0f, lampY, size.width, size.height), BeamPaint) }
    softEllipse(GoldSoft, floor, r.width * 1.7f, axis, 0.5f * a)
    softEllipse(WarmSoft, floor, r.width * 0.7f, axis, 0.42f * a)
    // Masque : la lumière s'arrête sous le sol, en douceur
    val end = floorY + r.height * 0.5f
    val p = ((floorY - r.height * 0.1f) - lampY) / (end - lampY)
    drawRect(
        Brush.verticalGradient(
            0f to Color.White, p to Color.White, p + (1f - p) * 0.25f to Color.White.copy(alpha = 0.84f), p + (1f - p) * 0.5f to Color.White.copy(alpha = 0.5f),
            p + (1f - p) * 0.75f to Color.White.copy(alpha = 0.16f), 1f to Color.Transparent, startY = lampY, endY = end,
        ),
        Offset(0f, lampY), Size(size.width, size.height - lampY), blendMode = BlendMode.DstIn,
    )
    drawIntoCanvas { it.restore() }
    // Poussière dans le faisceau : de petits grains qui dérivent doucement et scintillent
    val floorHalf = r.width * 0.55f
    for (m in 0 until MOTES) {
        val h = i * 97 + m * 7
        val y = lampY + axis * ((trickHash(h + 1) + t * 0.00006f * (0.5f + trickHash(h + 2))) % 1f)
        val half = r.width * 0.06f + (floorHalf - r.width * 0.06f) * ((y - lampY) / axis)
        val x = cx + (trickHash(h + 3) * 2f - 1f) * half * 0.85f + sin(t * 0.0013f + m) * r.width * 0.05f
        val tw = sin(t * 0.006f + m * 1.9f)
        drawCircle(Color.White.copy(alpha = 0.7f * a * (0.45f + 0.55f * tw * tw)), (0.6f + 1.4f * trickHash(h + 4)) * density * 0.9f, Offset(x, y))
    }
    // Flaque de lumière au pied : un ovale aplati, cœur blanc chaud qui se fond dans l'or
    val pool = Offset(cx, floorY - r.height * 0.06f)
    softEllipse(GoldSoft, pool, r.width * 1.25f, r.width * 0.5f, 0.55f * a)
    softEllipse(WarmSoft, pool, r.width * 0.8f, r.width * 0.3f, 0.7f * a)
    // Halo sur le siège et éclat de la lampe, tout en haut
    softEllipse(GoldSoft, r.center, r.width * 1.2f, r.width * 1.2f, 0.32f * a)
    softEllipse(WarmSoft, Offset(cx, 0f), size.width * 0.2f, size.width * 0.2f, 0.85f * a)
}

/** Devant les cartes : la graine dorée qui part de la carte source, puis la poussière dorée et l'éclat à l'atterrissage du Navet. */
private fun DrawScope.drawArrival(t: Float, i: Int, src: Rect, dest: Rect, dp1: Float) {
    val d = i * STAGGER_MS
    val u = trickSeg(t, COMET_AT_MS + d, COMET_LEN_MS)
    if (u > 0f && u < 1f) {
        // Arc : la graine monte au-dessus de la droite qui relie la carte au siège
        val p0 = src.center
        val p1 = dest.center
        val c = Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f - src.height * 0.5f)
        val head = trickSmooth(u)
        for (k in 0..6) {
            val uk = (head - k * 0.045f).coerceAtLeast(0f)
            val v = 1f - uk
            val pos = Offset(v * v * p0.x + 2f * v * uk * c.x + uk * uk * p1.x, v * v * p0.y + 2f * v * uk * c.y + uk * uk * p1.y)
            drawCircle(SeedGold.copy(alpha = (1f - k / 7f) * (1f - u * u * u)), (3.4f - 0.4f * k) * dp1, pos)
        }
    }
    val land = DROP_AT_MS + DROP_LEN_MS + d
    // La carte posée est éclairée par le projecteur : un reflet chaud sur le dessus, en lumière additive
    val lit = spotLevel(t, d, i) * trickSmooth(trickSeg(t, land - 40f, 120f))
    if (lit > 0f) {
        drawRoundRect(
            Brush.verticalGradient(
                0f to SpotGold.copy(alpha = 0.34f * lit), 0.3f to SpotGold.copy(alpha = 0.22f * lit), 0.65f to SpotGold.copy(alpha = 0.06f * lit), 1f to Color.Transparent,
                startY = dest.top, endY = dest.bottom,
            ),
            Offset(dest.left, dest.top), Size(dest.width, dest.height), CornerRadius(6f * dp1), blendMode = BlendMode.Plus,
        )
    }
    val l = trickSeg(t, land, 420f)
    if (l > 0f && l < 1f) {
        // Éclat doré, puis anneau de poussière aplati au pied du siège
        val flash = 1f - l
        val r = dest.width * 0.9f
        softEllipse(WarmSoft, dest.center, r, r, 0.75f * flash * flash)
        val e = 1f - (1f - l) * (1f - l)
        val rx = dest.width * (0.45f + 0.55f * e)
        drawOval(SpotGold.copy(alpha = 0.7f * (1f - l)), Offset(dest.center.x - rx, dest.bottom - rx * 0.16f), Size(2f * rx, rx * 0.32f), style = Stroke(2.2f * dp1 * (1f - l)))
        drawSparks(Offset(dest.center.x, dest.bottom - dest.height * 0.1f), dest.height * 0.42f, l, seed = 5 + i * 19, color = SpotGold, n = 8, widthPx = 2f * dp1)
    }
}
