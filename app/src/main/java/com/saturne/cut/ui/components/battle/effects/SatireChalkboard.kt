package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/*
 * Satire (Les Simpson) : le ciel bleu et les nuages du générique balaient l'écran, un tableau noir descend au centre et une craie y écrit, ligne après
 * ligne, la punition. Le tableau remonte, le ciel se déchire d'un coup et s'écarte, puis un donut géant tombe côté gauche, rebondit et roule sur les
 * cartes adverses de toutes les salles : chacune perd son ATK à l'instant où il passe dessus ([donutArrivalMillis]).
 * Chronologie (ms) : ciel et nuages 0 à 900, tableau qui descend 700 à 1100, craie 1150 à 2550, tableau qui remonte 2650 à 3050, déchirure du ciel
 * 3050 à 3600, donut qui tombe 3500 à [SATIRE_LAND_MS], rebonds jusqu'à 4300, il roule de 4300 à 6200, fin à [SATIRE_MILLIS].
 */

/** Durée de toute la scène : le temps que le donut sorte de l'écran et de voir le résultat. */
const val SATIRE_MILLIS = 6600

/** Instant où le donut touche le plateau : la secousse de l'écran et la vibration partent à ce moment. */
const val SATIRE_LAND_MS = 3950

private const val BOARD_IN_START_MS = 700f
private const val BOARD_IN_MS = 400f
private const val CHALK_START_MS = 1150f
private const val CHALK_LINE_MS = 430f
private const val CHALK_LINE_GAP_MS = 20f
private const val BOARD_OUT_START_MS = 2650f
private const val BOARD_OUT_MS = 400f
private const val CRACK_START_MS = 3050f
private const val SPLIT_START_MS = 3250f
private const val SPLIT_MS = 350f
private const val DONUT_FALL_START_MS = 3500f
private const val DONUT_BOUNCE_END_MS = 4300f
private const val DONUT_ROLL_START_MS = 4300f
private const val DONUT_ROLL_MS = 1900f
private const val DONUT_X_LAND = 0.04f
private const val DONUT_X_END = 1.3f
private const val DONUT_ROLL_EXPONENT = 1.3f
private val LINE_COUNT = 3

private val SkyTop = Color(0xFF2F8FE0)
private val SkyBottom = Color(0xFFBFE6FB)
private val CloudWhite = Color(0xFFFFFFFF)
private val CloudShade = Color(0xFFD6E8F8)
private val SlateTop = Color(0xFF26352E)
private val SlateBottom = Color(0xFF17211C)
private val WoodLight = Color(0xFF8A5A33)
private val WoodDark = Color(0xFF4B2E19)
private val ChalkColor = Color(0xFFF4F2E8)
private val DoughLight = Color(0xFFF2BC72)
private val DoughMid = Color(0xFFD9923F)
private val DoughDark = Color(0xFF9A5A20)
private val IcingLight = Color(0xFFFF9BCB)
private val IcingDark = Color(0xFFF0559F)
private val Outline = Color(0xFF5A2E14)
private val Sprinkles = listOf(Color(0xFFFFFFFF), Color(0xFFFFE347), Color(0xFF5ED1FF), Color(0xFF8DF05A), Color(0xFFB66DFF))

private const val PUNISHMENT = "Je ne serai plus la carte la plus forte"

/**
 * Clés des mesures de [LocalStelaReport] pour les grilles 2×2 d'une salle : en haut (cartes adverses) [TOP_GRID_KEY_BASE] moins l'index de
 * salle, en bas (nos cartes) [BOTTOM_GRID_KEY_BASE] moins l'index de salle.
 */
internal const val TOP_GRID_KEY_BASE = -10
internal const val BOTTOM_GRID_KEY_BASE = -20

/**
 * Instant (ms depuis le début de la scène) où le donut, qui roule de gauche à droite, atteint l'abscisse [x] (fraction de la largeur de l'écran).
 * Sert à caler la baisse d'ATK de chaque carte sur son passage.
 */
fun donutArrivalMillis(x: Float): Int {
    val p = ((x - DONUT_X_LAND) / (DONUT_X_END - DONUT_X_LAND)).coerceIn(0f, 1f)
    return (DONUT_ROLL_START_MS + DONUT_ROLL_MS * p.pow(1f / DONUT_ROLL_EXPONENT)).toInt()
}

private fun easeOutBack(x: Float): Float {
    val t = x.coerceIn(0f, 1f) - 1f
    val c = 1.45f
    return 1f + (c + 1f) * t * t * t + c * t * t
}

private fun easeIn(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * t
}

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Ciel du générique, tableau noir et donut géant de Satire, plein écran, sans toucher. [hitTop] : les cartes touchées sont celles du haut (la
 * capacité est de votre camp). [measures] : grilles 2×2 des salles (voir [TOP_GRID_KEY_BASE]), dans le repère de la fenêtre ; [top] : haut de cet
 * écran dans la fenêtre. Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites. [frozenProgress] fige l'effet à un
 * instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun SatireOverlay(
    key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    hitTop: Boolean = true, measures: Map<Int, Rect> = emptyMap(), top: Float = 0f,
) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SATIRE_MILLIS, easing = LinearEasing))
        }
    }
    val active = motion || frozenProgress != null
    val time: () -> Float = { (frozenProgress ?: progress.value) * SATIRE_MILLIS }
    Box(
        modifier.drawBehind {
            val t = time()
            if (!active || t <= 0f || t >= SATIRE_MILLIS) return@drawBehind
            drawSky(t)
            drawDonutRun(t, hitTop, measures, top)
        },
    ) {
        if (active) {
            Chalkboard(time, Modifier.align(Alignment.Center))
        }
    }
}

// --- Ciel ----------------------------------------------------------------------------------------

/** Ciel du générique : il s'installe vite, s'éclaircit derrière le tableau, puis se déchire en deux et s'écarte pour laisser place au donut. */
private fun DrawScope.drawSky(t: Float) {
    val ramp = smooth(t / 450f)
    // Derrière le tableau le ciel s'atténue, pour que la craie reste lisible
    val level = (0.92f - 0.38f * smooth((t - 900f) / 400f)) * ramp
    val split = easeIn((t - SPLIT_START_MS) / SPLIT_MS)
    if (split >= 1f) return
    if (t < CRACK_START_MS) {
        drawSkyLayer(t, level)
        return
    }
    val w = size.width
    val h = size.height
    val gap = split * (w / 2f + 40.dp.toPx())
    // Les deux moitiés, séparées par une déchirure en dents de scie qui s'ouvre du haut vers le bas
    val left = Path().apply {
        moveTo(0f, 0f)
        lineTo(w / 2f + tear(0f), 0f)
        var y = 0f
        while (y < h) { y += 6.dp.toPx(); lineTo(w / 2f + tear(y), y.coerceAtMost(h)) }
        lineTo(0f, h)
        close()
    }
    val right = Path().apply {
        moveTo(w, 0f)
        lineTo(w / 2f + tear(0f), 0f)
        var y = 0f
        while (y < h) { y += 6.dp.toPx(); lineTo(w / 2f + tear(y), y.coerceAtMost(h)) }
        lineTo(w, h)
        close()
    }
    translate(-gap, 0f) { clipPath(left) { drawSkyLayer(t, level) } }
    translate(gap, 0f) { clipPath(right) { drawSkyLayer(t, level) } }
    // Éclair de lumière dans la déchirure, qui descend d'un coup
    val crack = smooth((t - CRACK_START_MS) / (SPLIT_START_MS - CRACK_START_MS))
    val glow = 1f - split
    var prev = Offset(w / 2f + tear(0f), 0f)
    var y = 0f
    val reach = h * crack
    while (y < reach) {
        y = (y + 6.dp.toPx()).coerceAtMost(reach)
        val next = Offset(w / 2f + tear(y), y)
        drawLine(Color.White.copy(alpha = 0.35f * glow), prev - Offset(gap, 0f), next - Offset(gap, 0f), 12.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.95f * glow), prev - Offset(gap, 0f), next - Offset(gap, 0f), 3.dp.toPx(), StrokeCap.Round)
        prev = next
    }
}

private fun DrawScope.tear(y: Float): Float = sin(y / 17.dp.toPx()) * 9.dp.toPx() + sin(y / 6.dp.toPx() + 1f) * 4.dp.toPx()

private fun DrawScope.drawSkyLayer(t: Float, level: Float) {
    drawRect(Brush.verticalGradient(listOf(SkyTop.copy(alpha = level), SkyBottom.copy(alpha = level)), 0f, size.height))
    val w = size.width
    val h = size.height
    val seconds = t / 1000f
    // Deux plans de nuages : les gros, lents, devant ; les petits, rapides, derrière
    for (i in 0 until 9) {
        val front = i % 2 == 0
        val speed = if (front) 0.07f else 0.12f
        val x0 = (i * 0.173f) % 1f
        val span = 1.5f
        val x = (((x0 + speed * seconds) % span) + span) % span - 0.25f
        val y = 0.08f + ((i * 0.37f) % 0.84f)
        val scale = (if (front) 70f else 44f).dp.toPx() * (0.8f + (i % 3) * 0.2f)
        drawCloud(Offset(x * w, y * h), scale, level * (if (front) 1f else 0.75f))
    }
}

/** Un nuage du générique : une grappe de bulles blanches, ombrée de bleu pâle dessous. */
private fun DrawScope.drawCloud(c: Offset, s: Float, alpha: Float) {
    if (alpha <= 0f) return
    val bubbles = listOf(
        Triple(-0.95f, 0.12f, 0.55f), Triple(-0.45f, -0.18f, 0.72f), Triple(0.15f, -0.28f, 0.8f), Triple(0.75f, -0.08f, 0.66f),
        Triple(1.2f, 0.14f, 0.5f), Triple(0.1f, 0.14f, 0.7f),
    )
    for ((dx, dy, r) in bubbles) drawCircle(CloudShade.copy(alpha = alpha), r * s, Offset(c.x + dx * s, c.y + (dy + 0.1f) * s))
    for ((dx, dy, r) in bubbles) drawCircle(CloudWhite.copy(alpha = alpha), r * s * 0.94f, Offset(c.x + dx * s, c.y + dy * s))
}

// --- Donut ---------------------------------------------------------------------------------------

/**
 * Le donut géant : il tombe du haut à gauche, rebondit deux fois en s'écrasant, puis roule d'un bord à l'autre de l'écran, le long de la rangée
 * des cartes touchées (grilles mesurées, [hitTop] : celles du haut), en tournant sur lui-même.
 */
private fun DrawScope.drawDonutRun(t: Float, hitTop: Boolean, measures: Map<Int, Rect>, top: Float) {
    if (t < DONUT_FALL_START_MS) return
    val base = if (hitTop) TOP_GRID_KEY_BASE else BOTTOM_GRID_KEY_BASE
    val grids = measures.filter { it.key <= base && it.key > base - 10 }.values.map { it.translate(0f, -top) }
    val groundY = if (grids.isEmpty()) size.height * 0.3f else grids.map { it.center.y }.average().toFloat()
    val radius = (if (grids.isEmpty()) size.height * 0.22f else grids.maxOf { it.height } * 1.0f) / 2f
    val w = size.width
    val rollU = ((t - DONUT_ROLL_START_MS) / DONUT_ROLL_MS).coerceIn(0f, 1f)
    // Position : chute verticale à gauche, rebonds, puis roulage vers la droite
    val x: Float
    val y: Float
    var squash = 0f
    when {
        t < SATIRE_LAND_MS -> {
            val u = (t - DONUT_FALL_START_MS) / (SATIRE_LAND_MS - DONUT_FALL_START_MS)
            x = w * DONUT_X_LAND
            y = -radius + (groundY + radius) * (u * u)
        }
        t < DONUT_BOUNCE_END_MS -> {
            val u = (t - SATIRE_LAND_MS) / (DONUT_BOUNCE_END_MS - SATIRE_LAND_MS)
            // Deux rebonds de plus en plus bas
            val hop = abs(sin(u * 2f * PI.toFloat())) * (1f - u) * radius * 0.7f
            x = w * (DONUT_X_LAND + 0.03f * u)
            y = groundY - hop
            squash = if (u < 0.12f) (1f - u / 0.12f) * 0.18f else 0f
        }
        else -> {
            x = w * (DONUT_X_LAND + 0.03f + (DONUT_X_END - DONUT_X_LAND - 0.03f) * rollU.pow(DONUT_ROLL_EXPONENT))
            y = groundY
        }
    }
    val travelled = if (t < DONUT_ROLL_START_MS) 0f else (x - w * (DONUT_X_LAND + 0.03f))
    val angle = Math.toDegrees((travelled / radius).toDouble()).toFloat() + if (t < SATIRE_LAND_MS) (t - DONUT_FALL_START_MS) * 0.35f else 40f
    // Ombre au sol, plus petite quand le donut est en l'air
    val air = ((groundY - y) / radius).coerceIn(0f, 1.5f)
    drawOval(
        Color.Black.copy(alpha = 0.3f * (1f - air * 0.5f)), Offset(x - radius * 0.85f, groundY + radius * 0.82f),
        Size(radius * 1.7f * (1f - air * 0.2f), radius * 0.28f),
    )
    scale(1f + squash, 1f - squash, Offset(x, y + radius)) { drawDonut(Offset(x, y), radius, angle) }
}

/** Un donut glacé de Springfield : pâte dorée, glaçage rose irrégulier, vermicelles multicolores, contour sombre de dessin animé et reflet. */
private fun DrawScope.drawDonut(c: Offset, r: Float, angle: Float) {
    val hole = r * 0.3f
    val outline = 3.dp.toPx()
    // Pâte
    val dough = Path().apply {
        fillType = PathFillType.EvenOdd
        addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r))
        addOval(Rect(c.x - hole, c.y - hole, c.x + hole, c.y + hole))
    }
    drawPath(dough, Brush.radialGradient(listOf(DoughLight, DoughMid, DoughDark), c, r))
    drawPath(dough, Outline, style = Stroke(outline))
    rotate(angle, c) {
        // Glaçage : un contour qui ondule, avec des gouttes
        val icing = Path().apply {
            fillType = PathFillType.EvenOdd
            val steps = 72
            for (i in 0..steps) {
                val a = i * 2f * PI.toFloat() / steps
                val rr = r * (0.88f + 0.06f * sin(5f * a + 0.8f) + 0.035f * sin(9f * a + 2f))
                val p = Offset(c.x + cos(a) * rr, c.y + sin(a) * rr)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
            for (i in 0..steps) {
                val a = i * 2f * PI.toFloat() / steps
                val rr = hole * (1.28f + 0.07f * sin(7f * a))
                val p = Offset(c.x + cos(a) * rr, c.y + sin(a) * rr)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(icing, Brush.radialGradient(listOf(IcingLight, IcingDark), c, r * 0.9f))
        drawPath(icing, Outline.copy(alpha = 0.85f), style = Stroke(outline * 0.8f))
        // Vermicelles : de petits bâtonnets de toutes les couleurs, posés au hasard sur le glaçage
        for (k in 0 until 34) {
            val a = (k * 2.399963f)
            val rho = r * (0.5f + 0.33f * (((k * 37) % 17) / 17f))
            val p = Offset(c.x + cos(a) * rho, c.y + sin(a) * rho)
            val dir = a * 3f + k
            val half = r * 0.055f
            drawLine(
                Sprinkles[k % Sprinkles.size], p - Offset(cos(dir) * half, sin(dir) * half), p + Offset(cos(dir) * half, sin(dir) * half),
                r * 0.04f, StrokeCap.Round,
            )
        }
    }
    // Reflet fixe en haut à gauche (la lumière ne tourne pas avec le donut)
    drawArc(
        Color.White.copy(alpha = 0.45f), 205f, 55f, false, Offset(c.x - r * 0.72f, c.y - r * 0.72f), Size(r * 1.44f, r * 1.44f),
        style = Stroke(r * 0.06f, cap = StrokeCap.Round),
    )
}

// --- Tableau noir --------------------------------------------------------------------------------

/**
 * Le tableau noir : cadre en bois, ardoise, effaçures de craie, trois lignes écrites une à une par une craie qui avance, rebord avec craie et
 * brosse. Il descend du haut de l'écran avec un rebond, reste le temps d'écrire, puis remonte ([time] : ms depuis le début de la scène).
 */
@Composable
private fun Chalkboard(time: () -> Float, modifier: Modifier = Modifier) {
    Column(
        modifier
            .graphicsLayer {
                val t = time()
                val inU = easeOutBack((t - BOARD_IN_START_MS) / BOARD_IN_MS)
                val outU = easeIn((t - BOARD_OUT_START_MS) / BOARD_OUT_MS)
                val hidden = t < BOARD_IN_START_MS || t > BOARD_OUT_START_MS + BOARD_OUT_MS
                alpha = if (hidden) 0f else 1f
                translationY = -(1f - inU) * 520.dp.toPx() - outU * 560.dp.toPx()
                // Un petit balancement à l'arrivée et au départ, comme un tableau suspendu
                rotationZ = (1f - ((t - BOARD_IN_START_MS) / 600f).coerceIn(0f, 1f)) * 2.5f * sin((t - BOARD_IN_START_MS) / 90f) + outU * -3f
            }
            .size(316.dp, 196.dp)
            .drawBehind { drawBoard() },
        horizontalAlignment = Alignment.Start,
    ) {
        Spacer(Modifier.height(24.dp))
        for (i in 0 until LINE_COUNT) {
            ChalkLine(i, time, Modifier.padding(start = 22.dp))
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** Une ligne de craie : le texte se révèle de gauche à droite derrière la craie, qui laisse de la poussière. */
@Composable
private fun ChalkLine(index: Int, time: () -> Float, modifier: Modifier = Modifier) {
    Text(
        PUNISHMENT, color = ChalkColor.copy(alpha = 0.94f), fontFamily = FontFamily.Cursive, fontWeight = FontWeight.Bold,
        fontSize = 17.sp, maxLines = 1, softWrap = false,
        modifier = modifier.drawWithContent {
            val start = CHALK_START_MS + index * (CHALK_LINE_MS + CHALK_LINE_GAP_MS)
            val u = ((time() - start) / CHALK_LINE_MS).coerceIn(0f, 1f)
            if (u <= 0f) return@drawWithContent
            val front = size.width * u
            clipRect(right = front) { this@drawWithContent.drawContent() }
            if (u < 1f) drawChalkStick(Offset(front, size.height * 0.62f), time())
        },
    )
}

private fun DrawScope.drawChalkStick(tip: Offset, t: Float) {
    // La craie penche et tressaute un peu en écrivant ; un peu de poussière tombe derrière
    val jitter = sin(t / 28f) * 1.2.dp.toPx()
    val at = Offset(tip.x, tip.y + jitter)
    rotate(-32f, at) {
        drawRoundRect(ChalkColor, Offset(at.x, at.y - 2.dp.toPx()), Size(18.dp.toPx(), 4.dp.toPx()), CornerRadius(1.5.dp.toPx()))
    }
    for (k in 0 until 4) {
        val age = ((t / 380f) + k * 0.25f) % 1f
        drawCircle(
            ChalkColor.copy(alpha = 0.55f * (1f - age)), (1.4f - age).coerceAtLeast(0.4f).dp.toPx(),
            Offset(tip.x - k * 3.dp.toPx(), tip.y + 3.dp.toPx() + age * 16.dp.toPx()),
        )
    }
}

/** Cadre en bois, ardoise sombre avec effaçures, et rebord avec une craie et une brosse. */
private fun DrawScope.drawBoard() {
    val w = size.width
    val h = size.height
    val frame = 9.dp.toPx()
    val tray = 12.dp.toPx()
    val corner = CornerRadius(5.dp.toPx())
    // Ombre portée
    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(5.dp.toPx(), 9.dp.toPx()), Size(w, h), corner)
    // Cadre en bois, avec un reflet en haut à gauche
    drawRoundRect(Brush.verticalGradient(listOf(WoodLight, WoodDark), 0f, h), Offset.Zero, Size(w, h - tray + 3.dp.toPx()), corner)
    drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(1.dp.toPx(), 1.dp.toPx()), Size(w - 2.dp.toPx(), 1.5.dp.toPx()), CornerRadius(1.dp.toPx()))
    // Ardoise
    val slate = Offset(frame, frame)
    val slateSize = Size(w - 2 * frame, h - tray - 2 * frame + 3.dp.toPx())
    drawRoundRect(Brush.verticalGradient(listOf(SlateTop, SlateBottom), slate.y, slate.y + slateSize.height), slate, slateSize, CornerRadius(2.dp.toPx()))
    // Effaçures : de vieux traits de brosse qui laissent des voiles blancs
    for (k in 0 until 5) {
        val y = slate.y + slateSize.height * (0.12f + k * 0.19f)
        drawLine(
            Color.White.copy(alpha = 0.045f), Offset(slate.x + 10.dp.toPx(), y), Offset(slate.x + slateSize.width - 14.dp.toPx() - k * 9.dp.toPx(), y + 12.dp.toPx()),
            14.dp.toPx(), StrokeCap.Round,
        )
    }
    // Ombre intérieure du cadre
    drawRoundRect(Color.Black.copy(alpha = 0.45f), slate, slateSize, CornerRadius(2.dp.toPx()), style = Stroke(2.dp.toPx()))
    // Rebord : planche, craie et brosse
    val trayTop = h - tray
    drawRoundRect(Brush.verticalGradient(listOf(WoodLight, WoodDark), trayTop, h), Offset(-4.dp.toPx(), trayTop), Size(w + 8.dp.toPx(), tray), CornerRadius(2.dp.toPx()))
    drawRoundRect(ChalkColor, Offset(w * 0.18f, trayTop - 3.dp.toPx()), Size(20.dp.toPx(), 5.dp.toPx()), CornerRadius(2.dp.toPx()))
    drawRoundRect(Color(0xFF6F5B3E), Offset(w * 0.62f, trayTop - 7.dp.toPx()), Size(34.dp.toPx(), 9.dp.toPx()), CornerRadius(2.dp.toPx()))
    drawRoundRect(Color(0xFF2B2B2B), Offset(w * 0.62f, trayTop - 3.dp.toPx()), Size(34.dp.toPx(), 5.dp.toPx()), CornerRadius(2.dp.toPx()))
}
