package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.card.ART_RATIO
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Produits dérivés, aux couleurs de « La Guerre des étoiles » : le merchandising de la saga. La carte s'illumine et le plateau plonge dans un saut en
 * hyperespace (un tunnel d'étoiles qui accélèrent depuis elle) qui se termine par un flash blanc. Deux figurines sous blister, des cartons noirs au logo
 * jaune avec une bulle de plastique vide, en sortent et sont lancées vers les sièges libres. Chacune se pose avec un petit rebond ; la bulle se fissure, le
 * carton se déchire en deux et, dans un flash, la carte Figurine (le stormtrooper) surgit.
 * Sans siège libre (repli : [PRODUITS_FIZZLE_MILLIS]), un seul blister sort de la carte, tremble en rougissant et se dissout.
 */
const val PRODUITS_MILLIS = 3200

/** Durée de la version sans siège libre. */
const val PRODUITS_FIZZLE_MILLIS = 2400

/** Instant (ms depuis le début de la scène) où le premier blister touche son siège : le léger choc de l'écran et la vibration partent là. */
const val PRODUITS_LAND_MS = 1770

/** Instant du flash blanc de l'hyperespace ([drawHyperspace]) : le saut, après lequel la scène (blisters, bouclier) commence. */
internal const val HYPERSPACE_JUMP_MS = 1090

/** Une Figurine créée : son [seat] (siège dans la salle de la carte) et son visage, une fois posée. */
@Immutable
data class FigurineSpawn(val seat: Int, val face: CardFaceUi)

/** Hyperespace : les étoiles s'étirent et accélèrent ([HYPER_LEN_MS]), puis un flash blanc (le saut) autour de [JUMP_MS] fait place aux blisters. */
private const val HYPER_LEN_MS = 1150f
private const val JUMP_MS = HYPERSPACE_JUMP_MS.toFloat()
private const val LAUNCH_AT_MS = 1150f
private const val FLY_LEN_MS = 620f
private const val BOUNCE_LEN_MS = 260f
private const val CRACK_AT_MS = 2220f
private const val CRACK_LEN_MS = 220f
private const val TEAR_AT_MS = 2420f
private const val TEAR_LEN_MS = 450f
private const val REVEAL_AT_MS = 2470f
private const val REVEAL_LEN_MS = 320f
private const val STAGGER_MS = 110f
private const val STREAKS = 90

private const val FIZZLE_POP_AT_MS = 1150f
private const val FIZZLE_POP_LEN_MS = 300f
private const val FIZZLE_SHAKE_AT_MS = 1450f
private const val FIZZLE_RED_AT_MS = 1500f
private const val FIZZLE_MELT_AT_MS = 1900f
private const val FIZZLE_MELT_LEN_MS = 350f

private val StarYellow = Color(0xFFFFE81F)
private val HyperWhite = Color(0xFFEAF6FF)
private val HyperBlue = Color(0xFF8FD3FF)
private val BlisterBlackTop = Color(0xFF0C1840)
private val BlisterBlackBottom = Color(0xFF02040C)
private val FizzleRed = Color(0xFFE5484D)
private val TunnelBlue = Color(0xFF0A1B4D)

/** Le blister est dessiné dans un repère où il mesure 1 de large et [ART_RATIO] de haut, centré sur (0, 0). */
private val HalfH = ART_RATIO / 2f
private val UnitBounds = Rect(-0.8f, -ART_RATIO, 0.8f, ART_RATIO)
private val BubbleTop = -HalfH + 0.2f
private val BubbleRect = Rect(-0.4f, BubbleTop, 0.4f, BubbleTop + 0.8f * ART_RATIO)

private val BackingBrush = Brush.verticalGradient(listOf(BlisterBlackTop, BlisterBlackBottom), -HalfH, HalfH)
private val BubbleBrush = Brush.verticalGradient(listOf(Color(0xFF14245A), Color(0xFF060A1C)), BubbleTop, BubbleTop + 0.8f * ART_RATIO)
private val ImpactBrush = Brush.radialGradient(listOf(Color.White, Color.Transparent), Offset(0.02f, BubbleTop + 0.4f), 0.3f)

/** Étoiles de l'intérieur de la bulle (repère du blister). */
private val BubbleStars: List<Triple<Float, Float, Float>> = List(14) { i ->
    Triple(BubbleRect.left + 0.04f + trickHash(i * 5 + 41) * 0.72f, BubbleRect.top + 0.04f + trickHash(i * 5 + 42) * (0.8f * ART_RATIO - 0.08f), 0.004f + trickHash(i * 5 + 43) * 0.006f)
}

private val CardStars: List<Triple<Float, Float, Float>> = List(12) { i ->
    Triple(trickHash(i * 5 + 11) - 0.5f, trickHash(i * 5 + 12) * ART_RATIO - HalfH, 0.004f + trickHash(i * 5 + 13) * 0.007f)
}

/** Reflet de la bulle : une bande claire en biais. */
private val Gloss: Path = Path().apply {
    moveTo(-0.33f, BubbleTop + 0.04f)
    lineTo(-0.14f, BubbleTop + 0.04f)
    lineTo(-0.36f, BubbleTop + 0.7f)
    lineTo(-0.39f, BubbleTop + 0.7f)
    close()
}

/** Fissures de la bulle, depuis le point d'impact ; chaque ligne est une suite de points. */
private val CrackLines: List<List<Offset>> = run {
    val c = Offset(0.02f, BubbleTop + 0.4f)
    fun line(vararg d: Pair<Float, Float>) = listOf(c) + d.map { Offset(c.x + it.first, c.y + it.second) }
    listOf(
        line(-0.12f to -0.14f, -0.1f to -0.3f, -0.22f to -0.42f, -0.28f to -0.55f),
        line(0.14f to -0.08f, 0.2f to -0.26f, 0.12f to -0.4f, 0.2f to -0.52f),
        line(0f to 0.16f, 0.1f to 0.3f, -0.02f to 0.44f, 0.06f to 0.58f),
        line(-0.16f to 0.1f, -0.26f to 0.2f, -0.3f to 0.38f),
    )
}

/** Découpes du carton déchiré : la moitié haute et la moitié basse, séparées par une ligne en dents de scie. */
private fun tearClip(top: Boolean): Path = Path().apply {
    val edge = if (top) -ART_RATIO else ART_RATIO
    moveTo(-0.6f, edge)
    lineTo(0.6f, edge)
    lineTo(0.6f, 0f)
    for (k in 0..11) lineTo(0.55f - k * 0.1f, if (k % 2 == 0) -0.035f else 0.035f)
    lineTo(-0.6f, 0f)
    close()
}

private val TopHalf = tearClip(top = true)
private val BottomHalf = tearClip(top = false)
private val FadePaint = Paint()

/**
 * Plan de Produits dérivés, plein écran, sans toucher. [spawns] : les Figurines créées (vide : aucun siège libre, repli). [originRoom], [originSeat] et
 * [inTopGrid] : la carte La Guerre des étoiles et sa grille (en haut si elle est adverse) ; les Figurines arrivent dans la même salle et la même grille.
 * [measures] : grilles 2×2 des salles (voir [TOP_GRID_KEY_BASE]), dans le repère de la fenêtre ; [top] : haut de cet écran dans la fenêtre. Se rejoue à chaque
 * changement de [key] ; ne montre rien en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun ProduitsDerivesOverlay(
    spawns: List<FigurineSpawn>, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), top: Float = 0f, roomCount: Int = 3, originRoom: Int = 0, originSeat: Int = 0, inTopGrid: Boolean = false,
) {
    val motion = rememberMotionEnabled()
    val fizzle = spawns.isEmpty()
    val total = (if (fizzle) PRODUITS_FIZZLE_MILLIS else PRODUITS_MILLIS).toFloat()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(total.toInt(), easing = LinearEasing))
        }
    }
    val measurer = rememberTextMeasurer()
    val logo = remember(measurer) {
        measurer.measure("STAR WARS", TextStyle(color = StarYellow, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp))
    }
    val density = LocalDensity.current
    if (!(motion || frozenProgress != null)) return
    val time: () -> Float = { (frozenProgress ?: progress.value) * total }
    val gapPx = with(density) { ROOM_SLOT_GAP_DP.dp.toPx() }
    val dp1 = with(density) { 1.dp.toPx() }
    val mayGuess = frozenProgress != null || LocalInspectionMode.current
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        fun seatRect(seat: Int): Rect? =
            measures[gridKey(inTopGrid, originRoom)]?.translate(0f, -top)?.let { slotRect(it, seat, inTopGrid, gapPx) }
                ?: if (mayGuess) guessedSeatRect(originRoom, seat, inTopGrid, roomCount, w, h) else null

        val src = seatRect(originSeat) ?: return@BoxWithConstraints
        val dests = spawns.map { seatRect(it.seat) ?: return@BoxWithConstraints }
        Box(
            Modifier.fillMaxSize().drawBehind {
                val t = time()
                if (t < total) drawStage(t, total, src, fizzle, dp1)
            }.drawWithContent {
                drawContent()
                val t = time()
                if (t <= 0f || t >= total) return@drawWithContent
                if (fizzle) drawFizzle(t, src, logo, dp1)
                else for (i in dests.indices) drawSpawn(t, i, src, dests[i], logo, dp1)
            },
        ) {
            spawns.forEachIndexed { i, spawn ->
                GhostCard(spawn.face, dests[i], time) { t ->
                    // La Figurine surgit du carton déchiré : elle grossit d'un coup, avec un petit dépassement
                    val u = trickSeg(t, REVEAL_AT_MS + i * STAGGER_MS, REVEAL_LEN_MS)
                    alpha = (u * 4f).coerceAtMost(1f)
                    val s = 0.78f + 0.22f * trickEaseOutBack(u)
                    scaleX = s
                    scaleY = s
                }
            }
        }
    }
}

/**
 * Derrière les cartes : la vignette, la carte [src] qui s'illumine et les étoiles de l'hyperespace qui partent de son contour, puis le flash blanc du saut
 * ([HYPERSPACE_JUMP_MS]). Partagé par Produits dérivés et Sans pellicule ; [total] : durée de la scène, la vignette s'efface à la fin.
 */
internal fun DrawScope.drawHyperspace(t: Float, total: Float, src: Rect, dp1: Float) {
    val dim = trickSmooth(trickSeg(t, 0f, 220f)) * (1f - trickSmooth(trickSeg(t, total - 300f, 300f)))
    val w = size.width
    val h = size.height
    if (dim > 0f) {
        drawRect(Color.Black.copy(alpha = 0.3f * dim))
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f * dim)), Offset(w / 2f, h / 2f), hypot(w, h) * 0.55f))
    }
    val o = src.center
    val diag = hypot(w, h)
    val u = trickSeg(t, 0f, HYPER_LEN_MS)
    if (u > 0f && u < 1f) {
        // La carte source s'illumine : c'est d'elle que part le saut
        val charge = trickSmooth(trickSeg(t, 0f, 250f)) * (1f - trickSmooth(trickSeg(t, JUMP_MS - 100f, 200f)))
        if (charge > 0f) {
            val pulse = 0.75f + 0.25f * sin(t * 0.02f)
            drawRoundRect(HyperBlue.copy(alpha = 0.9f * charge * pulse), Offset(src.left, src.top), Size(src.width, src.height), CornerRadius(6f * dp1), style = Stroke(3f * dp1))
            // Halo rectangulaire : trois contours qui s'élargissent autour de la carte
            for (ring in 1..3) {
                val grow = ring * 5f * dp1 * (1f + charge)
                drawRoundRect(
                    HyperBlue.copy(alpha = 0.28f * charge / ring), Offset(src.left - grow, src.top - grow), Size(src.width + 2f * grow, src.height + 2f * grow),
                    CornerRadius(6f * dp1 + grow), style = Stroke(4f * dp1),
                )
            }
        }
        // Le plateau plonge dans un tunnel bleu nuit
        drawRect(TunnelBlue.copy(alpha = 0.6f * trickSmooth(trickSeg(t, 100f, 500f)) * (1f - trickSmooth(trickSeg(t, JUMP_MS - 60f, 140f)))))
        // Étoiles : elles naissent sur le contour de la carte et filent vers les bords en accélérant. Leur tête dessine un rectangle (de la forme de la
        // carte) qui grandit, et non un cercle ; de plus en plus étirées
        val phase = 1.2f * u + 3f * u * u
        val reach = diag * 0.8f
        val fade = trickSmooth(trickSeg(t, 0f, 150f)) * (1f - trickSmooth(trickSeg(t, JUMP_MS - 80f, 160f)))
        val perimeter = 2f * (src.width + src.height)
        for (k in 0 until STREAKS) {
            // Point de départ sur le contour de la carte, réparti selon la longueur de chaque côté
            val q = trickHash(k * 7 + 1) * perimeter
            val start = when {
                q < src.width -> Offset(src.left + q, src.top)
                q < src.width + src.height -> Offset(src.right, src.top + (q - src.width))
                q < 2f * src.width + src.height -> Offset(src.right - (q - src.width - src.height), src.bottom)
                else -> Offset(src.left, src.bottom - (q - 2f * src.width - src.height))
            }
            val vx = start.x - o.x
            val vy = start.y - o.y
            val base = hypot(vx, vy)
            val f = (trickHash(k * 7 + 2) + phase * (0.7f + trickHash(k * 7 + 4) * 0.6f)) % 1f
            val headK = 1f + f * f * reach / base
            val tailK = (headK - (0.03f + 0.55f * u * u) * diag * f * (0.6f + trickHash(k * 7 + 3)) / base).coerceAtLeast(1f)
            val color = if (trickHash(k * 7 + 5) > 0.5f) HyperWhite else HyperBlue
            drawLine(
                color.copy(alpha = fade * trickSmooth(f * 4f) * (0.45f + 0.55f * trickHash(k * 7 + 6))), Offset(o.x + vx * tailK, o.y + vy * tailK), Offset(o.x + vx * headK, o.y + vy * headK),
                (0.8f + 2.4f * f) * dp1, StrokeCap.Round,
            )
        }
    }
    // Le saut : un flash blanc recouvre l'écran, les blisters en sortent
    val jump = trickSmooth(trickSeg(t, JUMP_MS - 140f, 140f)) * (1f - trickSmooth(trickSeg(t, JUMP_MS, 260f)))
    if (jump > 0f) drawRect(HyperWhite.copy(alpha = 0.92f * jump))
}

/** Derrière les cartes : l'hyperespace et, en repli (salle pleine), le halo rouge de la carte. */
private fun DrawScope.drawStage(t: Float, total: Float, src: Rect, fizzle: Boolean, dp1: Float) {
    drawHyperspace(t, total, src, dp1)
    if (fizzle) {
        // La carte rougit quand le blister se heurte à une salle pleine
        val red = trickSmooth(trickSeg(t, FIZZLE_RED_AT_MS, 150f)) * (1f - trickSmooth(trickSeg(t, FIZZLE_MELT_AT_MS - 100f, 200f)))
        if (red > 0f) {
            drawRoundRect(FizzleRed.copy(alpha = 0.9f * red), Offset(src.left, src.top), Size(src.width, src.height), CornerRadius(6f * dp1), style = Stroke(3f * dp1))
        }
    }
}

/** Un des deux blisters : il part de la carte, se pose, se fissure, se déchire, puis la Figurine apparaît (dessinée par une vraie carte, dessous). */
private fun DrawScope.drawSpawn(t: Float, i: Int, src: Rect, dest: Rect, logo: TextLayoutResult, dp1: Float) {
    val d = i * STAGGER_MS
    val land = LAUNCH_AT_MS + FLY_LEN_MS + d
    val appear = trickSmooth(trickSeg(t, LAUNCH_AT_MS - 120f + d, 120f))
    val fly = trickSmooth(trickSeg(t, LAUNCH_AT_MS + d, FLY_LEN_MS))
    // Arc : le blister monte au-dessus de la droite qui relie la carte à son siège
    val p0 = src.center
    val p1 = dest.center
    val mid = (p0 + p1) / 2f
    val dist = hypot(p1.x - p0.x, p1.y - p0.y)
    val c = Offset(mid.x, mid.y - src.height * 0.35f - dist * 0.3f)
    val v = 1f - fly
    val pos = Offset(v * v * p0.x + 2f * v * fly * c.x + fly * fly * p1.x, v * v * p0.y + 2f * v * fly * c.y + fly * fly * p1.y)
    val side = if (i % 2 == 0) -1f else 1f
    val bounce = trickSeg(t, land, BOUNCE_LEN_MS)
    val squash = if (bounce in 0.001f..0.999f) sin(bounce * PI.toFloat()) * (1f - bounce) else 0f
    val rot = side * 28f * (1f - fly) + side * -5f * squash
    val scale = (0.45f + 0.55f * fly) * (1f - 0.07f * squash)
    val crack = trickSeg(t, CRACK_AT_MS + d, CRACK_LEN_MS)
    val tear = trickSeg(t, TEAR_AT_MS + d, TEAR_LEN_MS)
    drawBlister(pos, dest.width, scale, rot, appear, crack, tear, 0f, logo)
    // Étincelles jaunes à l'atterrissage, éclat bleu quand la Figurine surgit
    drawSparks(dest.center, dest.height * 0.5f, trickSeg(t, land, 380f), seed = 3 + i * 17, color = StarYellow, n = 9, widthPx = 2f * dp1)
    val reveal = trickSeg(t, REVEAL_AT_MS + d, 480f)
    // Flash blanc à l'ouverture : la Figurine en sort
    val flash = trickSmooth(trickSeg(t, REVEAL_AT_MS + d - 60f, 60f)) * (1f - trickSmooth(trickSeg(t, REVEAL_AT_MS + d, 240f)))
    if (flash > 0f) {
        val r = dest.height * 0.8f
        drawCircle(Brush.radialGradient(listOf(HyperWhite.copy(alpha = 0.95f * flash), Color.Transparent), dest.center, r), r, dest.center)
    }
    if (reveal > 0f && reveal < 1f) {
        val r = dest.height * (0.2f + 0.45f * reveal)
        drawCircle(HyperBlue.copy(alpha = 0.8f * (1f - reveal)), r, dest.center, style = Stroke(3f * dp1 * (1f - reveal)))
        drawSparks(dest.center, dest.height * 0.62f, reveal, seed = 91 + i * 13, color = HyperWhite, n = 8, widthPx = 2f * dp1)
    }
}

/** Repli sans siège libre : un seul blister sort de la carte, tremble en rougissant, puis se dissout. */
private fun DrawScope.drawFizzle(t: Float, src: Rect, logo: TextLayoutResult, dp1: Float) {
    val pop = trickSmooth(trickSeg(t, FIZZLE_POP_AT_MS, FIZZLE_POP_LEN_MS))
    val melt = trickSmooth(trickSeg(t, FIZZLE_MELT_AT_MS, FIZZLE_MELT_LEN_MS))
    val shake = trickSeg(t, FIZZLE_SHAKE_AT_MS, 1000f)
    val rot = if (shake > 0f && shake < 1f) sin((t - FIZZLE_SHAKE_AT_MS) * 0.06f) * 6f * (1f - shake) else 0f
    val red = trickSmooth(trickSeg(t, FIZZLE_RED_AT_MS, 150f)) * (1f - trickSmooth(trickSeg(t, FIZZLE_MELT_AT_MS - 100f, 200f)))
    val center = Offset(src.center.x, src.center.y - src.height * 0.55f * pop)
    drawBlister(center, src.width, (0.45f + 0.5f * pop) * (1f - 0.3f * melt), rot, pop * (1f - melt), 0f, 0f, red, logo)
    if (melt > 0f && melt < 1f) drawSparks(center, src.height * 0.5f, melt, seed = 57, color = FizzleRed, n = 8, widthPx = 2f * dp1)
}

/** Petites étincelles qui jaillissent d'un point puis s'éteignent ([u] de 0 à 1). */
internal fun DrawScope.drawSparks(c: Offset, radius: Float, u: Float, seed: Int, color: Color, n: Int, widthPx: Float) {
    if (u <= 0f || u >= 1f) return
    val e = 1f - (1f - u) * (1f - u)
    for (j in 0 until n) {
        val a = (j + trickHash(seed + j) * 0.6f) / n * 2f * PI.toFloat()
        val r0 = radius * 0.6f * e
        val r1 = r0 + radius * 0.28f * (1f - u)
        drawLine(color.copy(alpha = 1f - u), Offset(c.x + cos(a) * r0, c.y + sin(a) * r0), Offset(c.x + cos(a) * r1, c.y + sin(a) * r1), widthPx, StrokeCap.Round)
    }
}

/**
 * Un blister centré en [center], de largeur [baseW] avant [scale]. [tear] (0 à 1) : le carton se déchire en deux moitiés qui s'éloignent et s'estompent ;
 * [crack] : la bulle se fissure ; [red] : le blister rougit (repli). [alpha] : opacité de l'ensemble.
 */
private fun DrawScope.drawBlister(center: Offset, baseW: Float, scale: Float, rot: Float, alpha: Float, crack: Float, tear: Float, red: Float, logo: TextLayoutResult) {
    if (alpha <= 0.01f || tear >= 1f) return
    val s = baseW * scale
    if (tear <= 0f) {
        withTransform({
            translate(center.x, center.y)
            rotate(rot, Offset.Zero)
            scale(s, s, Offset.Zero)
        }) { fadeLayer(alpha) { drawBlisterFace(crack, red, logo) } }
        return
    }
    val e = trickSmooth(tear)
    val fade = alpha * (1f - trickSmooth(trickSeg(tear, 0.35f, 0.65f)))
    for (half in 0..1) {
        val top = half == 0
        val dx = (if (top) -0.35f else 0.3f) * e * s
        val dy = if (top) -1.3f * ART_RATIO * e * s else ART_RATIO * tear * tear * s
        withTransform({
            translate(center.x + dx, center.y + dy)
            rotate(rot + if (top) -22f * e else 15f * e, Offset.Zero)
            scale(s, s, Offset.Zero)
        }) { clipPath(if (top) TopHalf else BottomHalf) { fadeLayer(fade) { drawBlisterFace(crack, red, logo) } } }
    }
}

/** Dessine [block] avec l'opacité [alpha] (une couche isolée si elle est inférieure à 1). */
private inline fun DrawScope.fadeLayer(alpha: Float, block: DrawScope.() -> Unit) {
    if (alpha >= 0.99f) {
        block()
        return
    }
    drawIntoCanvas { it.saveLayer(UnitBounds, FadePaint.also { p -> p.alpha = alpha }) }
    block()
    drawIntoCanvas { it.restore() }
}

/** Le blister de face, dans son repère (largeur 1) : carton noir étoilé au logo jaune, bulle de plastique avec le stormtrooper, fissures. */
private fun DrawScope.drawBlisterFace(crack: Float, red: Float, logo: TextLayoutResult) {
    val corner = CornerRadius(0.06f)
    drawRoundRect(BackingBrush, Offset(-0.5f, -HalfH), Size(1f, ART_RATIO), corner)
    for ((x, y, r) in CardStars) drawCircle(Color.White.copy(alpha = 0.7f), r, Offset(x, y))
    drawRoundRect(StarYellow, Offset(-0.5f, -HalfH), Size(1f, ART_RATIO), corner, style = Stroke(0.02f))
    // Logo jaune en haut du carton
    withTransform({
        translate(-0.38f, -HalfH + 0.045f)
        val k = 0.76f / logo.size.width
        scale(k, k, Offset.Zero)
    }) { drawText(logo) }
    // Bulle de plastique : la figurine à l'intérieur, un voile de verre, un reflet et le contour
    val bubbleCorner = CornerRadius(0.1f)
    // La bulle est vide : un fond d'espace étoilé, le stormtrooper n'arrive qu'à l'ouverture
    drawRoundRect(BubbleBrush, BubbleRect.topLeft, BubbleRect.size, bubbleCorner)
    for ((x, y, r) in BubbleStars) drawCircle(Color.White.copy(alpha = 0.6f), r, Offset(x, y))
    drawRoundRect(Color.White.copy(alpha = 0.08f), BubbleRect.topLeft, BubbleRect.size, bubbleCorner)
    drawPath(Gloss, Color.White.copy(alpha = 0.16f))
    drawRoundRect(Color.White.copy(alpha = 0.55f), BubbleRect.topLeft, BubbleRect.size, bubbleCorner, style = Stroke(0.014f))
    if (crack > 0f) {
        for (line in CrackLines) {
            val upTo = crack * (line.size - 1)
            for (k in 0 until line.size - 1) {
                val f = (upTo - k).coerceIn(0f, 1f)
                if (f <= 0f) break
                drawLine(Color.White.copy(alpha = 0.92f), line[k], lerp(line[k], line[k + 1], f), 0.012f, StrokeCap.Round)
            }
        }
        drawCircle(ImpactBrush, 0.3f, Offset(0.02f, BubbleTop + 0.4f), alpha = (4f * crack * (1f - crack)).coerceIn(0f, 1f))
    }
    if (red > 0f) drawRoundRect(FizzleRed.copy(alpha = 0.4f * red), Offset(-0.5f, -HalfH), Size(1f, ART_RATIO), corner)
}
