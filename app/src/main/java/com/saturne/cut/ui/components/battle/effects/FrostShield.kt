package com.saturne.cut.ui.components.battle.effects

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * Bouclier de givre d'une carte figée par Temps figé. Chronologie (ms depuis l'arrivée de l'onde sur la carte) :
 * le verre apparaît en 350 ms, reste intact, puis se brise en éclats quand le temps reprend.
 */
internal const val FROST_APPEAR_MS = 350f
internal const val FROST_SHATTER_AT_MS = 1750f
internal const val FROST_SHATTER_MS = 550f
internal const val FROST_TOTAL_MS = FROST_SHATTER_AT_MS + FROST_SHATTER_MS

/** Éclat de verre : triangle (sommets en fraction de la carte), son centre et sa trajectoire. */
private class Shard(
    val xs: FloatArray, val ys: FloatArray, val centerX: Float, val centerY: Float,
    /** Direction de projection (depuis le centre de la carte), vitesse (hauteurs de carte) et rotation (degrés) de l'éclat. */
    val dirX: Float, val dirY: Float, val speed: Float, val spin: Float,
)

private const val SHARD_COLUMNS = 3
private const val SHARD_ROWS = 5

/** Fissure la carte en triangles irréguliers : une grille 3 × 5 dont les sommets intérieurs sont déplacés, chaque case coupée en deux. */
private fun makeShards(seed: Int): List<Shard> {
    val random = Random(seed)
    val px = Array(SHARD_COLUMNS + 1) { i ->
        FloatArray(SHARD_ROWS + 1) { _ ->
            val base = i / SHARD_COLUMNS.toFloat()
            if (i == 0 || i == SHARD_COLUMNS) base else base + (random.nextFloat() - 0.5f) * 0.5f / SHARD_COLUMNS
        }
    }
    val py = Array(SHARD_COLUMNS + 1) { _ ->
        FloatArray(SHARD_ROWS + 1) { j ->
            val base = j / SHARD_ROWS.toFloat()
            if (j == 0 || j == SHARD_ROWS) base else base + (random.nextFloat() - 0.5f) * 0.5f / SHARD_ROWS
        }
    }
    val shards = ArrayList<Shard>()
    fun triangle(a: Pair<Int, Int>, b: Pair<Int, Int>, c: Pair<Int, Int>) {
        val xs = floatArrayOf(px[a.first][a.second], px[b.first][b.second], px[c.first][c.second])
        val ys = floatArrayOf(py[a.first][a.second], py[b.first][b.second], py[c.first][c.second])
        val cx = xs.average().toFloat()
        val cy = ys.average().toFloat()
        val dx = cx - 0.5f + (random.nextFloat() - 0.5f) * 0.3f
        val dy = cy - 0.5f + (random.nextFloat() - 0.5f) * 0.3f
        val length = sqrt(dx * dx + dy * dy).coerceAtLeast(0.05f)
        val spin = (90f + random.nextFloat() * 210f) * if (random.nextBoolean()) 1f else -1f
        shards += Shard(xs, ys, cx, cy, dx / length, dy / length, 0.25f + random.nextFloat() * 0.5f, spin)
    }
    for (i in 0 until SHARD_COLUMNS) for (j in 0 until SHARD_ROWS) {
        val a = i to j
        val b = (i + 1) to j
        val c = (i + 1) to (j + 1)
        val d = i to (j + 1)
        if (random.nextBoolean()) { triangle(a, b, c); triangle(a, c, d) } else { triangle(a, b, d); triangle(b, c, d) }
    }
    return shards
}

/**
 * Bouclier de givre dessiné sur toute la carte : verre vert avec symbole de pause qui apparaît, puis qui éclate en éclats
 * qui tournent et tombent. [elapsedMs] : temps écoulé depuis l'arrivée de l'onde (lu au dessin, sans recomposition) ;
 * [seed] : fissure propre à chaque carte.
 */
@Composable
internal fun FrostShield(elapsedMs: () -> Float, corner: Dp, seed: Int, modifier: Modifier = Modifier) {
    val shards = remember(seed) { makeShards(seed) }
    val path = remember { Path() }
    Box(
        modifier.fillMaxSize().drawBehind {
            val elapsed = elapsedMs()
            if (elapsed <= 0f) return@drawBehind
            val shatter = ((elapsed - FROST_SHATTER_AT_MS) / FROST_SHATTER_MS).coerceIn(0f, 1f)
            when {
                shatter <= 0f -> drawGlass(corner, (elapsed / FROST_APPEAR_MS).coerceIn(0f, 1f))
                shatter < 1f -> drawShards(shards, path, shatter, corner)
            }
        },
    )
}

/** Verre intact : dégradé vert, cadre clair, reflets et symbole de pause ; [alpha] pour son apparition. */
private fun DrawScope.drawGlass(corner: Dp, alpha: Float) {
    val radius = CornerRadius(corner.toPx())
    drawRoundRect(
        Brush.verticalGradient(
            listOf(MatrixPale.copy(alpha = 0.34f * alpha), MatrixGreen.copy(alpha = 0.14f * alpha), MatrixGreen.copy(alpha = 0.24f * alpha)),
        ),
        cornerRadius = radius,
    )
    drawRoundRect(MatrixPale.copy(alpha = 0.9f * alpha), style = Stroke(2.dp.toPx()), cornerRadius = radius)
    // Reflets du verre
    val glint = Color.White.copy(alpha = 0.35f * alpha)
    drawLine(glint, Offset(size.width * 0.16f, size.height * 0.06f), Offset(size.width * 0.06f, size.height * 0.34f), 1.5.dp.toPx())
    drawLine(glint, Offset(size.width * 0.30f, size.height * 0.06f), Offset(size.width * 0.12f, size.height * 0.5f), 1.dp.toPx())
    // Symbole de pause : le temps est arrêté
    val barWidth = size.width * 0.1f
    val barHeight = size.height * 0.26f
    val gap = size.width * 0.09f
    val top = (size.height - barHeight) / 2f
    val left = (size.width - barWidth * 2f - gap) / 2f
    for (i in 0..1) {
        val x = left + i * (barWidth + gap)
        drawRoundRect(
            Color(0xCC001A05).copy(alpha = 0.8f * alpha), Offset(x - 1.5.dp.toPx(), top - 1.5.dp.toPx()),
            Size(barWidth + 3.dp.toPx(), barHeight + 3.dp.toPx()), CornerRadius(barWidth * 0.4f),
        )
        drawRoundRect(MatrixPale.copy(alpha = alpha), Offset(x, top), Size(barWidth, barHeight), CornerRadius(barWidth * 0.3f))
    }
}

/** Verre qui éclate à l'avancement [u] (0 à 1) : un éclair blanc, puis les éclats sont projetés, tournent, tombent et s'effacent. */
private fun DrawScope.drawShards(shards: List<Shard>, path: Path, u: Float, corner: Dp) {
    val w = size.width
    val h = size.height
    val alpha = (1f - u).coerceIn(0f, 1f)
    for (shard in shards) {
        val dx = shard.dirX * shard.speed * u * h
        val dy = shard.dirY * shard.speed * u * h + 0.9f * h * u * u
        val pivot = Offset(shard.centerX * w, shard.centerY * h)
        withTransform({
            translate(dx, dy)
            rotate(shard.spin * u, pivot)
            scale(1f - 0.25f * u, 1f - 0.25f * u, pivot)
        }) {
            path.reset()
            path.moveTo(shard.xs[0] * w, shard.ys[0] * h)
            path.lineTo(shard.xs[1] * w, shard.ys[1] * h)
            path.lineTo(shard.xs[2] * w, shard.ys[2] * h)
            path.close()
            drawPath(path, MatrixPale.copy(alpha = 0.32f * alpha))
            drawPath(path, MatrixGreen.copy(alpha = 0.2f * alpha))
            drawPath(path, MatrixPale.copy(alpha = 0.9f * alpha), style = Stroke(1.dp.toPx()))
        }
    }
    // Éclair du choc, sur le premier quart de la brisure
    val flash = (1f - u * 4f).coerceIn(0f, 1f)
    if (flash > 0f) drawRoundRect(Color.White.copy(alpha = 0.5f * flash), cornerRadius = CornerRadius(corner.toPx()))
}
