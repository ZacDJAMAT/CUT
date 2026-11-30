package com.saturne.cut.ui.components.battle

import com.saturne.cut.domain.battle.model.MythicValues
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Cliffhanger, aux couleurs de « Dallas » (fin de saison, 1980 : « Qui a tiré sur J.R. ? »). Deux scènes, une par tour concerné ; le tour d'après, la carte
 * reprend sa valeur normale sans animation.
 *
 * Tour d'arrivée ([CLIFFHANGER_MILLIS]) : le plateau s'assombrit autour de la carte, qui garde un halo ambré. Un grand panneau noir « À SUIVRE… » claque au centre
 * de l'écran (flash, secousse, scanlines de télé), ses points apparaissent un à un. Quand l'ATK de la carte tombe à 0, le halo s'éteint, la carte se grise et
 * une gerbe d'étincelles ambrées part de son bord. Le panneau s'efface.
 *
 * Tour suivant ([CLIFFHANGER_RESUME_MILLIS]) : le soleil du Texas se lève derrière la carte (rayons dorés en lumière additive). L'ATK est multipliée, une onde dorée
 * et des étincelles partent de la carte et un multiplicateur claque au-dessus d'elle, puis monte en s'effaçant.
 */
const val CLIFFHANGER_MILLIS = 2400
const val CLIFFHANGER_RESUME_MILLIS = 1700

/** Instant (ms depuis le début de la scène) où l'ATK de la carte change : le chiffre de la carte, l'extinction ou l'éclat partent ensemble. */
const val CLIFFHANGER_DROP_MS = 1000
const val CLIFFHANGER_BOOST_MS = 650

/** Instant où le panneau « À SUIVRE… » touche l'écran (la secousse et la vibration partent là). */
const val CLIFFHANGER_SLAM_MS = 530

private const val PANEL_IN_AT_MS = 250f
private const val PANEL_IN_LEN_MS = 280f
private const val PANEL_OUT_LEN_MS = 450f
private const val DIM_IN_MS = 240f
private const val DIM_OUT_MS = 300f
private const val DOTS_AT_MS = 700f
private const val DOT_STEP_MS = 150f
private const val STAMP_LEN_MS = 300f
private const val RAYS = 14

private val Amber = Color(0xFFFFB627)
private val AmberPale = Color(0xFFFFE2A0)
private val Sunset = Color(0xFFFF7A1A)
private val Ash = Color(0xFF8A8478)
private val Gold = Color(0xFFFFD45C)
private val WarmWhite = Color(0xFFFFF6DC)
private val NightBrown = Color(0xFF140A02)

/**
 * Plan de Cliffhanger, plein écran, sans toucher. [resume] : la scène du tour suivant (le multiplicateur), sinon celle de l'arrivée (« À SUIVRE… »).
 * [room], [seat] et [inTop] : la carte (siège dans sa salle, grille du haut si elle est adverse). [measures] : grilles 2×2 des salles (voir [TOP_GRID_KEY_BASE]),
 * dans le repère de la fenêtre ; [top] : haut de cet écran dans la fenêtre. Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites.
 * [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun CliffhangerOverlay(
    resume: Boolean, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), top: Float = 0f, roomCount: Int = 3, room: Int = 0, seat: Int = 0, inTop: Boolean = false,
) {
    val motion = rememberMotionEnabled()
    val totalMs = if (resume) CLIFFHANGER_RESUME_MILLIS else CLIFFHANGER_MILLIS
    val total = totalMs.toFloat()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(totalMs, easing = LinearEasing))
        }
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
        val card = measures[gridKey(inTop, room)]?.translate(0f, -top)?.let { slotRect(it, seat, inTop, gapPx) }
            ?: if (mayGuess) guessedSeatRect(room, seat, inTop, roomCount, w, h) else null
        if (card == null) return@BoxWithConstraints
        Box(
            Modifier.fillMaxSize().drawBehind {
                val t = time()
                if (t < total) if (resume) drawResumeBack(t, total, card, dp1) else drawArrivalBack(t, total, card, dp1)
            }.drawWithContent {
                drawContent()
                val t = time()
                if (t <= 0f || t >= total) return@drawWithContent
                if (resume) drawResumeFront(t, total, card, dp1) else drawArrivalFront(t, total, card, dp1)
            },
        ) {
            if (resume) TimesMultiplier(card, time, total) else ToBeContinuedPanel(time, total)
        }
    }
}

/** Le voile sombre autour de la carte : quatre bandes, pour que la carte reste éclairée. */
private fun DrawScope.dimAround(color: Color, hole: Rect) {
    val w = size.width
    val h = size.height
    drawRect(color, Offset.Zero, Size(w, hole.top.coerceIn(0f, h)))
    drawRect(color, Offset(0f, hole.bottom.coerceIn(0f, h)), Size(w, (h - hole.bottom).coerceIn(0f, h)))
    drawRect(color, Offset(0f, hole.top), Size(hole.left.coerceIn(0f, w), hole.height))
    drawRect(color, Offset(hole.right.coerceIn(0f, w), hole.top), Size((w - hole.right).coerceIn(0f, w), hole.height))
}

private fun DrawScope.haloRing(card: Rect, color: Color, a: Float, pulse: Float, dp1: Float) {
    if (a <= 0f) return
    drawRoundRect(color.copy(alpha = 0.9f * a * pulse), Offset(card.left, card.top), Size(card.width, card.height), CornerRadius(6f * dp1), style = Stroke(3f * dp1))
    val grow = 5f * dp1 * (1f + a)
    drawRoundRect(
        color.copy(alpha = 0.3f * a), Offset(card.left - grow, card.top - grow), Size(card.width + 2f * grow, card.height + 2f * grow),
        CornerRadius(6f * dp1 + grow), style = Stroke(4f * dp1),
    )
}

/** Arrivée, derrière le panneau : le voile brun et le halo ambré de la carte, qui s'éteint (vire à la cendre) quand son ATK tombe. */
private fun DrawScope.drawArrivalBack(t: Float, total: Float, card: Rect, dp1: Float) {
    val dim = trickSmooth(trickSeg(t, 0f, DIM_IN_MS)) * (1f - trickSmooth(trickSeg(t, total - DIM_OUT_MS, DIM_OUT_MS)))
    if (dim > 0f) dimAround(NightBrown.copy(alpha = 0.58f * dim), card)
    val alive = trickSmooth(trickSeg(t, 0f, 220f)) * (1f - trickSmooth(trickSeg(t, total - DIM_OUT_MS, DIM_OUT_MS)))
    val off = trickSmooth(trickSeg(t, CLIFFHANGER_DROP_MS.toFloat(), 380f))
    val color = lerpColor(Amber, Ash, off)
    haloRing(card, color, alive * (1f - 0.55f * off), 0.8f + 0.2f * sin(t * 0.012f) * (1f - off), dp1)
}

/** Arrivée, devant les cartes : le flash du claquement, la carte qui se grise et la gerbe d'étincelles de l'ATK qui tombe. */
private fun DrawScope.drawArrivalFront(t: Float, total: Float, card: Rect, dp1: Float) {
    val slam = trickSeg(t, CLIFFHANGER_SLAM_MS.toFloat(), 130f)
    if (slam > 0f && slam < 1f) drawRect(WarmWhite.copy(alpha = 0.3f * (1f - slam) * (1f - slam)))
    val drop = CLIFFHANGER_DROP_MS.toFloat()
    val gray = trickSmooth(trickSeg(t, drop, 260f)) * (1f - trickSmooth(trickSeg(t, total - DIM_OUT_MS, DIM_OUT_MS)))
    if (gray > 0f) drawRoundRect(Color(0xFF2E2B27).copy(alpha = 0.42f * gray), Offset(card.left, card.top), Size(card.width, card.height), CornerRadius(6f * dp1))
    drawSparks(card.center, card.height * 0.55f, trickSeg(t, drop, 480f), seed = 11, color = Amber, n = 12, widthPx = 2.2f * dp1)
}

/** Le panneau noir « À SUIVRE… » : il claque au centre de l'écran, tremble un instant, respire, puis s'efface en montant. */
@Composable
private fun BoxScope.ToBeContinuedPanel(time: () -> Float, total: Float) {
    val slam = CLIFFHANGER_SLAM_MS.toFloat()
    Column(
        Modifier
            .align(BiasAlignment(0f, -0.14f))
            .fillMaxWidth(0.88f)
            .graphicsLayer {
                val t = time()
                val inU = trickSeg(t, PANEL_IN_AT_MS, PANEL_IN_LEN_MS)
                val fall = inU * inU * inU
                val out = trickSmooth(trickSeg(t, total - PANEL_OUT_LEN_MS - DIM_OUT_MS * 0.3f, PANEL_OUT_LEN_MS))
                val breath = if (inU >= 1f) 1f + 0.012f * sin(t * 0.004f) else 1f
                val s = (1.9f - 0.9f * fall) * breath * (1f + 0.06f * out)
                scaleX = s; scaleY = s
                // Posé de travers, comme un carton de générique : le panneau finit à peine penché
                rotationZ = -1.5f - 3.5f * (1f - fall)
                // Après le choc, le panneau tressaute à l'horizontale puis se pose
                val since = t - slam
                if (since in 0f..450f) translationX = sin(since * 0.09f) * 7.dp.toPx() * exp(-since / 90f)
                translationY = -out * 14.dp.toPx()
                // Une télé qui n'a pas tout à fait fini de chauffer : une très légère vacillation, une fois le panneau posé
                val flicker = if (since > 150f) 0.93f + 0.07f * trickHash((t / 70f).toInt()) else 1f
                alpha = trickSmooth(trickSeg(t, PANEL_IN_AT_MS, 120f)) * (1f - out) * flicker
            }
            .drawBehind { drawPanelFrame() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "À SUIVRE", color = Amber, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 34.sp, letterSpacing = 4.sp,
                maxLines = 1, softWrap = false, style = TextStyle(shadow = Shadow(Sunset.copy(alpha = 0.7f), Offset.Zero, 22f)),
            )
            // Les trois points apparaissent un à un, comme un suspense qui s'étire
            for (k in 0 until 3) {
                Text(
                    ".", color = Amber, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 34.sp, maxLines = 1,
                    modifier = Modifier.graphicsLayer { alpha = trickSeg(time(), DOTS_AT_MS + k * DOT_STEP_MS, 60f) },
                )
            }
        }
        Text(
            "ATK à 0 ce tour-ci", color = AmberPale, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 13.sp, textAlign = TextAlign.Center,
            maxLines = 1, modifier = Modifier.graphicsLayer { alpha = trickSmooth(trickSeg(time(), 850f, 250f)) },
        )
    }
}

/** Le cadre du panneau : fond noir, double filet ambré et fines lignes de balayage d'un téléviseur à tube. */
private fun DrawScope.drawPanelFrame() {
    val dp1 = density
    val r = CornerRadius(6f * dp1)
    drawRoundRect(Color(0xFA060402), cornerRadius = r)
    drawRoundRect(Amber.copy(alpha = 0.95f), Offset(dp1, dp1), Size(size.width - 2f * dp1, size.height - 2f * dp1), r, style = Stroke(2f * dp1))
    drawRoundRect(Amber.copy(alpha = 0.4f), Offset(5f * dp1, 5f * dp1), Size(size.width - 10f * dp1, size.height - 10f * dp1), CornerRadius(3f * dp1), style = Stroke(dp1))
    var y = 6f * dp1
    while (y < size.height - 6f * dp1) {
        drawRect(Color.White.copy(alpha = 0.05f), Offset(6f * dp1, y), Size(size.width - 12f * dp1, dp1))
        y += 3f * dp1
    }
}

/** Résolution : le soleil du Texas se lève derrière la carte, avec une onde dorée à l'instant où l'ATK est multipliée. */
private fun DrawScope.drawResumeBack(t: Float, total: Float, card: Rect, dp1: Float) {
    val out = 1f - trickSmooth(trickSeg(t, total - DIM_OUT_MS, DIM_OUT_MS))
    val dim = trickSmooth(trickSeg(t, 0f, 200f)) * out
    if (dim > 0f) dimAround(NightBrown.copy(alpha = 0.42f * dim), card)
    val c = card.center
    val boost = CLIFFHANGER_BOOST_MS.toFloat()
    // Rayons : ils sortent de la carte pendant la montée, culminent à l'instant de la montée, puis se dissipent
    val grow = trickSmooth(trickSeg(t, 200f, 450f))
    val fade = (1f - trickSmooth(trickSeg(t, boost + 150f, 650f))) * out
    val level = grow * (0.35f + 0.65f * trickSmooth(trickSeg(t, boost - 120f, 160f))) * fade
    if (level > 0f) {
        val reach = size.width * (0.35f + 0.5f * grow)
        val spin = t * 0.0004f
        drawSunRays(c, card.height * 0.45f, reach, spin, level, dp1)
    }
    haloRing(card, lerpColor(Amber, Gold, trickSmooth(trickSeg(t, boost, 200f))), trickSmooth(trickSeg(t, 0f, 220f)) * out, 0.85f + 0.15f * sin(t * 0.014f), dp1)
}

/** Des rayons effilés, en lumière additive : chaque rayon s'estompe en s'éloignant du centre (quatre tronçons plus pâles). */
private fun DrawScope.drawSunRays(center: Offset, inner: Float, reach: Float, spin: Float, level: Float, dp1: Float) {
    for (k in 0 until RAYS) {
        val a = spin + k * 2f * PI.toFloat() / RAYS
        val long = if (k % 2 == 0) 1f else 0.72f
        val cosA = cos(a)
        val sinA = sin(a)
        for (s in 0 until 4) {
            val r0 = inner + (reach * long - inner) * s / 4f
            val r1 = inner + (reach * long - inner) * (s + 1) / 4f
            val alpha = level * 0.3f * (1f - s / 4f)
            drawLine(
                Gold.copy(alpha = alpha), Offset(center.x + cosA * r0, center.y + sinA * r0), Offset(center.x + cosA * r1, center.y + sinA * r1),
                strokeWidth = (7f - 1.2f * s) * dp1, cap = StrokeCap.Butt, blendMode = BlendMode.Plus,
            )
        }
    }
}

/** Résolution, devant les cartes : le flash, l'onde dorée, les étincelles et la lueur de la carte au moment de la montée. */
private fun DrawScope.drawResumeFront(t: Float, total: Float, card: Rect, dp1: Float) {
    val boost = CLIFFHANGER_BOOST_MS.toFloat()
    val c = card.center
    val flash = trickSeg(t, boost, 170f)
    if (flash > 0f && flash < 1f) drawRect(WarmWhite.copy(alpha = 0.34f * (1f - flash) * (1f - flash)))
    val wave = trickSeg(t, boost, 520f)
    if (wave > 0f && wave < 1f) {
        val e = 1f - (1f - wave) * (1f - wave)
        drawCircle(Gold.copy(alpha = 0.8f * (1f - wave)), size.width * 0.55f * e, c, style = Stroke((6f * (1f - wave) + 1f) * dp1))
        drawCircle(Sunset.copy(alpha = 0.4f * (1f - wave)), size.width * 0.4f * e, c, style = Stroke(3f * dp1 * (1f - wave)))
    }
    val glow = trickSmooth(trickSeg(t, boost, 120f)) * (1f - trickSmooth(trickSeg(t, boost + 120f, 520f)))
    if (glow > 0f) drawRoundRect(Gold.copy(alpha = 0.3f * glow), Offset(card.left, card.top), Size(card.width, card.height), CornerRadius(6f * dp1), blendMode = BlendMode.Plus)
    drawSparks(c, card.height * 0.6f, trickSeg(t, boost, 520f), seed = 29, color = Gold, n = 16, widthPx = 2.4f * dp1)
}

/** Le multiplicateur : il claque au-dessus de la carte quand l'ATK est multipliée, monte lentement et s'efface. */
@Composable
private fun TimesMultiplier(card: Rect, time: () -> Float, total: Float) {
    val density = LocalDensity.current
    val boxW = card.width * 2.4f
    val y = (card.top - with(density) { 26.dp.toPx() }).coerceAtLeast(with(density) { 24.dp.toPx() })
    Box(
        Modifier
            .offset { IntOffset((card.center.x - boxW / 2f).roundToInt(), y.roundToInt()) }
            .width(with(density) { boxW.toDp() })
            .graphicsLayer {
                val t = time()
                val u = trickSeg(t, CLIFFHANGER_BOOST_MS.toFloat(), STAMP_LEN_MS)
                val s = 0.35f + 0.65f * trickEaseOutBack(u)
                scaleX = s; scaleY = s
                translationY = -trickSmooth(trickSeg(t, CLIFFHANGER_BOOST_MS + 250f, 700f)) * 22.dp.toPx()
                alpha = trickSmooth(trickSeg(t, CLIFFHANGER_BOOST_MS.toFloat(), 80f)) * (1f - trickSmooth(trickSeg(t, total - 380f, 300f)))
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "×${MythicValues.CLIFFHANGER_MULTIPLIER}", color = Gold, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Black, fontSize = 46.sp,
            maxLines = 1, softWrap = false,
            style = TextStyle(shadow = Shadow(Sunset.copy(alpha = 0.85f), Offset.Zero, 26f)),
        )
    }
}

private fun lerpColor(a: Color, b: Color, f: Float): Color = Color(
    a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha + (b.alpha - a.alpha) * f,
)
