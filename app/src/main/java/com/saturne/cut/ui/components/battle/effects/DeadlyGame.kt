package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.LOBBY_CARD_SCALE
import com.saturne.cut.ui.components.battle.LOBBY_SEAT_BASE
import com.saturne.cut.ui.components.battle.lobbyOffset
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Jeu mortel (Squid Game) : tout l'écran plonge dans le noir, seule la salle visée reste éclairée, comme sous un projecteur. Les symboles
 * du générique (rond, triangle, carré) tombent au centre de la salle, puis un point laser rouge passe d'une carte adverse à l'autre, au hasard
 * et sans se presser ; il s'arrête en dernier sur la carte à éliminer, tremble, et tire : flash, la carte éclate en pixels.
 * Le point est dessiné par la salle elle-même ([DeadlyLaser]), donc exactement centré sur ses cartes ; le noir vert, les symboles (un par stèle,
 * à la taille de la stèle) et la légende sont plein écran ([DeadlyGameOverlay]). Chronologie (ms) : noir 0 à 400, symboles 300 à 1700, point 1500 à [DeadlyPlan.shootMs],
 * tir à [DeadlyPlan.shootMs], légende juste après.
 */

private const val SYMBOLS_START_MS = 300f
private const val SYMBOLS_FALL_MS = 500f
private const val SYMBOLS_GAP_MS = 220f
private const val LIGHT_BACK_MS = 450f
private const val LASER_START_MS = 1500
private const val STOP_MS = 600
private const val TRAVEL_MS = 240
private const val FINAL_HOLD_MS = 800
private const val SHOT_FLASH_MS = 380f
private const val SHATTER_MS = 750f

/** Durée de l'éclatement : la carte reparaît en flop quand il se termine. */
internal const val SHATTER_DONE_MS = 750
private const val AFTER_SHOT_MS = 2200

private val SquidPink = Color(0xFFED1B76)
private val SquidDeep = Color(0xFF02080A)
/** Vert des survêtements : le noir autour de la salle visée en a la couleur. */
private val SquidGreen = Color(0xFF07382B)
private val SquidGlow = Color(0xFF7FFFD4)
private val LaserRed = Color(0xFFFF1F2F)

/**
 * Quand il est fourni, la scène de Jeu mortel y reçoit les mesures de l'écran (clé, rectangle dans la fenêtre) : la stèle de chaque salle (clé =
 * index de la salle) et la grille 2×2 des cartes visées ([DEADLY_GRID_KEY]). Null le reste du temps : les salles ne mesurent rien.
 */
internal val LocalStelaReport = staticCompositionLocalOf<((Int, Rect) -> Unit)?> { null }

/** Clé de la grille 2×2 des cartes visées dans les mesures de [LocalStelaReport]. */
internal const val DEADLY_GRID_KEY = -1

/**
 * Parcours du point laser dans une salle : [stops] = positions (ordre des sièges adverses) survolées une à une, la carte à éliminer en dernier ;
 * [shootMs] = instant du tir. Dépend du nombre de cartes : plus il y en a, plus le laser hésite longtemps.
 */
@Immutable
class DeadlyPlan(val stops: List<Int>, val shootMs: Int, val mySide: Boolean = false) {
    /** Durée de toute la scène, de l'obscurcissement jusqu'au retour de la lumière. */
    val totalMs: Int get() = shootMs + AFTER_SHOT_MS
}

/** Parcours déterministe : les autres cartes de [candidates] dans un ordre mélangé d'après [seed], puis [target]. Un seul siège : tir direct. */
fun deadlyPlan(candidates: List<Int>, target: Int, seed: Int, mySide: Boolean = false): DeadlyPlan {
    val others = candidates.filter { it != target }.shuffled(Random(seed))
    val stops = others + target
    return DeadlyPlan(stops, shootMsFor(stops.size), mySide)
}

/** Instant du tir pour [stops] cartes : le dernier arrêt arrive, puis le laser reste braqué et tremble [FINAL_HOLD_MS]. */
fun shootMsFor(stops: Int): Int = LASER_START_MS + (stops - 1) * STOP_MS + TRAVEL_MS + FINAL_HOLD_MS

/** Durée de toute la scène pour un tir à [shootMs]. */
fun deadlyTotalMs(shootMs: Int): Int = shootMs + AFTER_SHOT_MS

/**
 * Masque vert, projecteur, symboles et légende de Jeu mortel, plein écran, sans toucher. Tout l'écran est caché sauf la grille des cartes visées
 * (mesure [DEADLY_GRID_KEY] de [measures]) ; à défaut, la colonne de la salle ([centerX] et [halfWidth] : fractions de la largeur). Les symboles :
 * le carré rose entoure la grille visée, le rond et le triangle se posent sur la stèle des deux autres salles (mesures d'index de salle,
 * hors [targetRoom]) ; ils restent jusqu'au retour de la lumière. [mine] : la capacité est de votre camp. [shootMs] : instant du tir (voir [DeadlyPlan]).
 * Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1), pour les
 * aperçus. [top] : haut de cet écran dans la fenêtre (les mesures sont dans le repère de la fenêtre).
 */
@Composable
internal fun DeadlyGameOverlay(
    centerX: Float, halfWidth: Float, mine: Boolean, shootMs: Int, key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), targetRoom: Int = 0, top: Float = 0f,
) {
    val motion = rememberMotionEnabled()
    val total = deadlyTotalMs(shootMs)
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(total, easing = LinearEasing))
        }
    }
    Box(
        modifier.drawBehind {
            val p = frozenProgress ?: progress.value
            if (p <= 0f || p >= 1f || (frozenProgress == null && !motion)) return@drawBehind
            val t = p * total
            val grid = measures[DEADLY_GRID_KEY]?.translate(0f, -top)
            drawDarkness(t, total, centerX, halfWidth, grid)
            // Le carré d'abord (la grille visée), puis le rond et le triangle sur les stèles des autres salles
            if (grid != null) drawGridSquare(t, total, grid)
            measures.keys.filter { it >= 0 && it != targetRoom }.sorted().forEachIndexed { i, room ->
                drawStelaSymbol(t, total, order = i + 1, kind = i % 2, stela = measures.getValue(room).translate(0f, -top))
            }
        },
    ) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 104.dp)
                .graphicsLayer {
                    val t = (frozenProgress ?: progress.value) * total
                    val appear = ((t - shootMs - 500f) / 150f).coerceIn(0f, 1f)
                    alpha = if (motion || frozenProgress != null) appear * (1f - ((t - (total - 500f)) / 300f).coerceIn(0f, 1f)) else 0f
                    val pop = 1f + 0.25f * (1f - ((t - shootMs - 500f) / 250f).coerceIn(0f, 1f))
                    scaleX = pop
                    scaleY = pop
                }
                .background(Color(0xE602080A), RoundedCornerShape(6.dp))
                .border(1.5.dp, SquidPink, RoundedCornerShape(6.dp))
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("ÉLIMINÉ", color = SquidPink, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp, maxLines = 1)
            Text(
                if (mine) "Sa carte la plus fragile est éliminée" else "Votre carte la plus fragile est éliminée",
                color = Color(0xFFCFE8DF), fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1,
            )
        }
    }
}

/** Fondu du masque et des symboles : ils arrivent en 400 ms et repartent avec le retour de la lumière, à la fin de la scène. */
private fun lightRamp(t: Float, total: Int) = (t / 400f).coerceIn(0f, 1f) * (1f - ((t - (total - LIGHT_BACK_MS)) / LIGHT_BACK_MS).coerceIn(0f, 1f))

/**
 * Tout l'écran dans le vert des survêtements sauf la [grid] des cartes visées, éclairée comme sous un projecteur ; sans mesure de la grille,
 * la colonne de la salle reste visible.
 */
private fun DrawScope.drawDarkness(t: Float, total: Int, centerX: Float, halfWidth: Float, grid: Rect?) {
    val w = size.width
    val h = size.height
    val ramp = lightRamp(t, total)
    if (grid != null) {
        val hole = grid.inflate(8.dp.toPx())
        val corner = CornerRadius(12.dp.toPx())
        val mask = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, w, h))
            addRoundRect(RoundRect(hole, corner))
        }
        drawPath(mask, SquidGreen.copy(alpha = 0.97f * ramp))
        drawRoundRect(
            Brush.radialGradient(listOf(SquidGlow.copy(alpha = 0.14f * ramp), Color.Transparent), hole.center, maxOf(hole.width, hole.height) * 0.8f),
            hole.topLeft, hole.size, corner,
        )
        drawRoundRect(SquidGlow.copy(alpha = 0.35f * ramp), hole.topLeft, hole.size, corner, style = Stroke(1.5.dp.toPx()))
        return
    }
    val left = (centerX - halfWidth) * w
    val right = (centerX + halfWidth) * w
    val edge = 0.07f * w // bord adouci du faisceau
    val night = SquidGreen.copy(alpha = 0.95f * ramp)
    // Noir de chaque côté, avec un bord qui s'estompe vers la salle
    drawRect(night, Offset(0f, 0f), Size((left - edge).coerceAtLeast(0f), h))
    drawRect(Brush.horizontalGradient(listOf(night, Color.Transparent), left - edge, left), Offset(left - edge, 0f), Size(edge, h))
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, night), right, right + edge), Offset(right, 0f), Size(edge, h))
    drawRect(night, Offset(right + edge, 0f), Size((w - right - edge).coerceAtLeast(0f), h))
    // Dans la salle : un cône de lumière froide, sans aucune bande sombre
    drawRect(
        Brush.radialGradient(
            listOf(SquidGlow.copy(alpha = 0.16f * ramp), Color.Transparent), Offset((left + right) / 2f, h * 0.4f), (right - left) * 0.9f,
        ),
        Offset(left, 0f), Size(right - left, h),
    )
}

/**
 * Dessiné par la salle (cartes en grille 2×2 de [slotW] sur [slotH] espacées de [gap], la grille adverse en haut et la nôtre en bas) :
 * les symboles du générique tombent au centre, puis le point laser visite les cartes du [plan] et tire sur la dernière. Rien en animations réduites.
 */
@Composable
internal fun DeadlyLaser(plan: DeadlyPlan, slotW: Dp, slotH: Dp, gap: Dp, modifier: Modifier = Modifier) {
    val motion = rememberMotionEnabled()
    if (!motion) return
    val elapsed = remember { Animatable(0f) }
    LaunchedEffect(plan) {
        elapsed.snapTo(0f)
        elapsed.animateTo(plan.totalMs.toFloat(), tween(plan.totalMs, easing = LinearEasing))
    }
    Box(
        modifier.drawBehind {
            val t = elapsed.value
            val sw = slotW.toPx()
            val sh = slotH.toPx()
            val g = gap.toPx()
            // Centre d'un siège : la grille adverse (en haut) est retournée, la rangée près de la stèle se remplit en premier ; la nôtre est en bas
            val centers = plan.stops.map { i ->
                if (i >= LOBBY_SEAT_BASE) {
                    val gridTop = if (plan.mySide) size.height - (2 * sh + g) else 0f
                    val (x, y) = lobbyOffset(i - LOBBY_SEAT_BASE, sw, sh, g, !plan.mySide)
                    return@map Offset(
                        size.width / 2f - (sw + g / 2f) + x + sw * LOBBY_CARD_SCALE / 2f, gridTop + y + sh * LOBBY_CARD_SCALE / 2f,
                    )
                }
                val col = i % 2
                val x = size.width / 2f + (col - 0.5f) * (sw + g)
                if (plan.mySide) {
                    val row = i / 2
                    Offset(x, size.height - (2 * sh + g) + (row + 0.5f) * sh + row * g)
                } else {
                    val row = 1 - i / 2
                    Offset(x, (row + 0.5f) * sh + row * g)
                }
            }
            drawLaser(t, plan, centers, Offset(size.width / 2f, 0f))
        },
    )
}

private fun easeInOut(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Progression de la chute du symbole numéro [order] (0 à 1) et sa hauteur de rebond ; null tant qu'il n'est pas parti. */
private fun DrawScope.fall(t: Float, total: Int, order: Int): Triple<Float, Float, Float>? {
    val start = SYMBOLS_START_MS + order * SYMBOLS_GAP_MS
    val u = ((t - start) / SYMBOLS_FALL_MS).coerceIn(0f, 1f)
    if (u <= 0f) return null
    val since = t - start - SYMBOLS_FALL_MS
    val bounce = if (since > 0f) abs(sin(since / 70f)) * 10.dp.toPx() * (1f - (since / 300f).coerceIn(0f, 1f)) else 0f
    // Les symboles restent jusqu'à la fin : ils pâlissent avec le masque (voir lightRamp)
    val alpha = (u * 4f).coerceIn(0f, 1f) * (1f - ((t - (total - LIGHT_BACK_MS)) / LIGHT_BACK_MS).coerceIn(0f, 1f))
    return Triple(u * u, bounce, alpha)
}

/** Le carré rose : il tombe et s'ajuste autour de la [grid] des cartes visées, premier symbole. */
private fun DrawScope.drawGridSquare(t: Float, total: Int, grid: Rect) {
    val (eased, bounce, alpha) = fall(t, total, order = 0) ?: return
    val frame = grid.inflate(8.dp.toPx())
    val dy = -300.dp.toPx() * (1f - eased) - bounce
    val corner = CornerRadius(12.dp.toPx())
    val topLeft = Offset(frame.left, frame.top + dy)
    drawRoundRect(SquidPink.copy(alpha = 0.3f * alpha), topLeft, frame.size, corner, style = Stroke(12.dp.toPx()))
    drawRoundRect(SquidPink.copy(alpha = alpha), topLeft, frame.size, corner, style = Stroke(4.dp.toPx()))
}

/**
 * Le symbole du générique ([kind] : 0 rond, 1 triangle) tombe sur la [stela] d'une salle non visée, à la taille de la stèle, rebondit et reste
 * jusqu'à la fin. [order] : son rang d'arrivée (le carré, 0, tombe en premier).
 */
private fun DrawScope.drawStelaSymbol(t: Float, total: Int, order: Int, kind: Int, stela: Rect) {
    val (eased, bounce, alpha) = fall(t, total, order) ?: return
    val unit = minOf(stela.width, stela.height)
    val c = Offset(stela.center.x, stela.center.y - 300.dp.toPx() * (1f - eased) - bounce)
    rotate((1f - eased) * (if (order % 2 == 0) 160f else -160f), c) {
        drawSymbol(kind, c, unit, SquidPink.copy(alpha = 0.3f * alpha), unit * 0.14f)
        drawSymbol(kind, c, unit, SquidPink.copy(alpha = alpha), unit * 0.06f)
    }
}

private fun DrawScope.drawSymbol(kind: Int, c: Offset, unit: Float, color: Color, width: Float) {
    val stroke = Stroke(width, join = StrokeJoin.Round)
    when (kind) {
        0 -> drawCircle(color, unit * 0.5f, c, style = stroke)
        1 -> {
            val path = Path().apply {
                moveTo(c.x, c.y - unit * 0.55f)
                lineTo(c.x + unit * 0.55f, c.y + unit * 0.45f)
                lineTo(c.x - unit * 0.55f, c.y + unit * 0.45f)
                close()
            }
            drawPath(path, color, style = stroke)
        }
        else -> drawRect(color, Offset(c.x - unit * 0.45f, c.y - unit * 0.45f), Size(unit * 0.9f, unit * 0.9f), style = stroke)
    }
}

/** Point laser : il glisse de carte en carte avec une petite hésitation, tremble sur la dernière, puis tire (flash et étincelles). */
private fun DrawScope.drawLaser(t: Float, plan: DeadlyPlan, centers: List<Offset>, start: Offset) {
    if (centers.isEmpty() || t < LASER_START_MS) return
    val shoot = plan.shootMs.toFloat()
    val last = centers.last()
    if (t <= shoot) {
        val n = centers.size
        val k = ((t - LASER_START_MS) / STOP_MS).toInt().coerceIn(0, n - 1)
        val from = if (k == 0) start else centers[k - 1]
        val local = t - LASER_START_MS - k * STOP_MS
        val u = easeInOut(local / TRAVEL_MS)
        val side = if (k % 2 == 0) 1f else -1f
        // Trajet légèrement courbe, comme une main qui cherche
        val wobble = sin(u * PI.toFloat()) * 9.dp.toPx() * side
        val base = Offset(from.x + (centers[k].x - from.x) * u + wobble, from.y + (centers[k].y - from.y) * u)
        val dwell = (local - TRAVEL_MS).coerceAtLeast(0f)
        val tremor = if (k == n - 1) 0.8f + dwell / FINAL_HOLD_MS * 1.6f else 0.6f
        val p = base + Offset(sin(t / 21f) * tremor.dp.toPx(), cos(t / 17f) * tremor.dp.toPx())
        drawLaserDot(p, 1f)
    } else {
        val u = ((t - shoot) / SHOT_FLASH_MS).coerceIn(0f, 1f)
        if (u < 1f) {
            val fade = 1f - u
            drawCircle(Color.White.copy(alpha = 0.9f * fade), 8.dp.toPx() + u * 46.dp.toPx(), last, style = Stroke(3.dp.toPx() * fade + 0.5f))
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f * fade), LaserRed.copy(alpha = 0.4f * fade), Color.Transparent), last, 40.dp.toPx()), 40.dp.toPx(), last)
            for (s in 0 until 8) {
                val a = s * (PI.toFloat() / 4f) + 0.4f
                val inner = 10.dp.toPx() + u * 28.dp.toPx()
                val outer = inner + 10.dp.toPx() * fade
                drawLine(Color.White.copy(alpha = fade), last + Offset(cos(a) * inner, sin(a) * inner), last + Offset(cos(a) * outer, sin(a) * outer), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawLaserDot(p: Offset, alpha: Float) {
    drawCircle(Brush.radialGradient(listOf(LaserRed.copy(alpha = 0.55f * alpha), Color.Transparent), p, 18.dp.toPx()), 18.dp.toPx(), p)
    drawCircle(LaserRed.copy(alpha = alpha), 4.5.dp.toPx(), p)
    drawCircle(Color.White.copy(alpha = alpha), 1.8.dp.toPx(), p)
}

private fun noise(i: Int, seed: Int): Float {
    var x = i * 374761393 + seed * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFF) / 65535f
}

/**
 * Éclatement de la carte visée : à [shootMs] (le tir) elle se disloque en pixels qui retombent en tournant. [elapsedMs] part du début de la scène.
 * Avant le tir, rien : seul le point laser, dessiné par la salle, la désigne.
 */
@Composable
internal fun EliminationShatter(elapsedMs: () -> Float, shootMs: Int, seed: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.drawBehind {
            val t = elapsedMs()
            if (t < shootMs) return@drawBehind
            val u = ((t - shootMs) / SHATTER_MS).coerceIn(0f, 1f)
            // L'éclatement fini, la carte reparaît en flop (voir BattleCard) : plus rien à dessiner ici
            if (u >= 1f) return@drawBehind
            val cols = 6
            val rows = 8
            val cw = size.width / cols
            val ch = size.height / rows
            for (r in 0 until rows) for (c in 0 until cols) {
                val i = r * cols + c
                // Chaque pixel part à son heure (plus tôt près du centre) et retombe en tournant
                val delay = 0.35f * (abs(c - (cols - 1) / 2f) / cols + abs(r - (rows - 1) / 2f) / rows) + 0.15f * noise(i, seed)
                val k = ((u - delay) / 0.5f).coerceIn(0f, 1f)
                if (k <= 0f) continue
                val x = c * cw
                val y = r * ch
                // La case d'origine disparaît (fond noir), son éclat part
                drawRect(SquidDeep, Offset(x, y), Size(cw + 0.5f, ch + 0.5f))
                if (k >= 1f) continue
                val drift = Offset((noise(i, seed + 1) - 0.5f) * 40.dp.toPx() * k, 70.dp.toPx() * k * k * (0.5f + noise(i, seed + 2)))
                val shrink = 1f - 0.6f * k
                val color = if (noise(i, seed + 3) > 0.5f) SquidPink else LaserRed
                val cx = x + cw / 2f + drift.x
                val cy = y + ch / 2f + drift.y
                rotate((noise(i, seed + 4) - 0.5f) * 300f * k, Offset(cx, cy)) {
                    drawRect(color.copy(alpha = 1f - k), Offset(cx - cw * shrink / 2f, cy - ch * shrink / 2f), Size(cw * shrink, ch * shrink))
                }
            }
        },
    )
}
