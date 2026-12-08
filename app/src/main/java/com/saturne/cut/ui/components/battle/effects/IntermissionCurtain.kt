package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.CardFaceUi

/**
 * Entracte : sièges d'avant le retrait des flops, affichés jusqu'à ce que le rideau soit fermé.
 * [frozenAtMs] : instant figé de l'animation, pour les aperçus ; null en partie.
 */
@Immutable
data class IntermissionUi(
    val theirSlotsBefore: List<CardFaceUi?>,
    val mySlotsBefore: List<CardFaceUi?>,
    val frozenAtMs: Int? = null,
)

/* Partition de l'animation, en ms : le rideau se ferme, le panneau s'allume, il se rouvre, puis les cartes se resserrent. */
internal const val INTERMISSION_MILLIS = 2400L
/** Rideau entièrement fermé : c'est là que les flops disparaissent, à l'abri des regards. */
internal const val INTERMISSION_SWAP_MILLIS = 700
private const val CLOSE_START = 80
private const val CLOSE_END = 620
private const val SIGN_IN_END = 880
private const val SIGN_OUT_START = 1250
private const val OPEN_START = 1400
private const val OPEN_END = 2000
private const val BULB_MILLIS = 160

/** Part écoulée (0 à 1) de la fenêtre [start]..[end] à l'instant [ms], adoucie. */
private fun phase(ms: Float, start: Int, end: Int): Float =
    FastOutSlowInEasing.transform(((ms - start) / (end - start)).coerceIn(0f, 1f))

/** Avancement du glissement des cartes restantes vers les sièges libérés, une fois le rideau ouvert. */
internal fun intermissionSlide(ms: Float): Float = phase(ms, OPEN_END, INTERMISSION_MILLIS.toInt())

/** Horloge de l'animation (ms) : repart de zéro à chaque nouvel entracte ; à la fin sans entracte ou sans animations. */
@Composable
internal fun rememberIntermissionClock(ui: IntermissionUi?, motion: Boolean): State<Float> {
    val end = INTERMISSION_MILLIS.toFloat()
    val clock = remember(ui) { Animatable(ui?.frozenAtMs?.toFloat() ?: if (ui == null || !motion) end else 0f) }
    LaunchedEffect(clock) {
        if (ui != null && ui.frozenAtMs == null && motion) clock.animateTo(end, tween(INTERMISSION_MILLIS.toInt(), easing = LinearEasing))
    }
    return clock.asState()
}

/* Velours et dorure du tapis rouge des salles. */
private val VelvetShadow = Color(0xFF2A0409)
private val VelvetDeep = Color(0xFF560A14)
private val VelvetDark = Color(0xFF7A1424)
private val VelvetMid = Color(0xFFB01C2E)
private val VelvetRed = Color(0xFFB8283A)
private val VelvetShine = Color(0xFFE5495C)
private val GiltLight = Color(0xFFF3DB94)
private val GiltDark = Color(0xFF5E4214)
private val BulbLit = Color(0xFFFFF3CC)

private const val FOLDS = 3
private const val SWAGS = 3

/**
 * Rideau d'entracte d'une salle : deux pans de velours à plis, lambrequin festonné sur sa tringle dorée et enseigne à
 * ampoules. Tout est préparé une fois par taille ; seule la phase de dessin lit l'horloge [ms].
 */
@Composable
internal fun IntermissionCurtain(ms: () -> Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    Spacer(
        modifier.drawWithCache {
            val bleed = 3.dp.toPx()
            val left = -bleed
            val top = -6.dp.toPx()
            val width = size.width + 2 * bleed
            val panelW = width / 2f + 1.5.dp.toPx()
            val sag = 11.dp.toPx()
            val hemY = size.height - 6.dp.toPx()

            // Pan gauche à sa largeur fermée ; le pan droit est son miroir
            val foldW = panelW / FOLDS
            val panel = Path().apply {
                moveTo(0f, top)
                lineTo(panelW, top)
                lineTo(panelW, hemY)
                for (i in FOLDS - 1 downTo 0) quadraticTo((i + 0.5f) * foldW, hemY + sag, i * foldW, hemY)
                close()
            }
            val hem = scallop(panelW, FOLDS, hemY - 4.dp.toPx(), sag)
            val hemFringe = fringe(panelW, FOLDS, hemY, sag, 2.4.dp.toPx(), 6.dp.toPx())
            val velvet = Brush.horizontalGradient(
                0f to VelvetShadow, 0.16f to VelvetDark, 0.36f to VelvetRed, 0.45f to VelvetShine,
                0.56f to VelvetMid, 0.8f to VelvetDark, 1f to VelvetShadow,
                startX = 0f, endX = foldW, tileMode = TileMode.Repeated,
            )
            val depth = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.6f), 0.18f to Color.Transparent, 0.46f to Color.White.copy(alpha = 0.05f),
                0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f),
                startY = top, endY = hemY + sag,
            )
            val edgeShadowW = 10.dp.toPx()
            val edgeShadow = Brush.horizontalGradient(
                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), startX = panelW, endX = panelW + edgeShadowW,
            )
            val spotlight = Brush.radialGradient(
                listOf(Color(0xFFFFD9A0).copy(alpha = 0.3f), Color.Transparent),
                center = Offset(size.width / 2f, size.height / 2f), radius = size.width * 1.1f,
            )

            // Lambrequin : bandeau plat puis trois festons
            val bandY = top + 15.dp.toPx()
            val swagW = width / SWAGS
            val swagSag = 22.dp.toPx()
            val valance = Path().apply {
                moveTo(0f, top)
                lineTo(width, top)
                lineTo(width, bandY)
                for (i in SWAGS - 1 downTo 0) quadraticTo((i + 0.5f) * swagW, bandY + swagSag, i * swagW, bandY)
                close()
            }
            val valanceBrush = Brush.verticalGradient(
                0f to VelvetShadow, 0.35f to VelvetRed, 0.55f to VelvetMid, 1f to VelvetDeep,
                startY = top, endY = bandY + swagSag / 2f,
            )
            // Drapés : des courbes concentriques sombres, chacune doublée d'un reflet
            val drapeShade = Path()
            val drapeShine = Path()
            for (i in 0 until SWAGS) for (k in 1..2) {
                val x = i * swagW
                val y = bandY - k * 5.dp.toPx()
                val dip = swagSag * (1f - 0.2f * k)
                drapeShade.moveTo(x, y)
                drapeShade.quadraticTo(x + swagW / 2f, y + dip, x + swagW, y)
                drapeShine.moveTo(x, y + 1.6.dp.toPx())
                drapeShine.quadraticTo(x + swagW / 2f, y + dip + 1.6.dp.toPx(), x + swagW, y + 1.6.dp.toPx())
            }
            val valanceTrim = scallop(width, SWAGS, bandY - 1.dp.toPx(), swagSag)
            val valanceFringe = fringe(width, SWAGS, bandY, swagSag, 2.4.dp.toPx(), 4.5.dp.toPx())
            val rodH = 5.dp.toPx()
            val rod = Brush.verticalGradient(
                0f to GiltDark, 0.3f to GiltLight, 0.6f to BattleColors.Gold, 1f to GiltDark,
                startY = top - rodH / 2f, endY = top + rodH / 2f,
            )
            val valanceDrop = bandY + swagSag - top + 14.dp.toPx()

            // Enseigne : plaque aux coins coupés, double filet doré, ampoules sur le pourtour
            val signW = size.width - 4.dp.toPx()
            val signH = 48.dp.toPx()
            val signLeft = (size.width - signW) / 2f
            val signTop = (size.height - signH) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val plaque = cutRect(signLeft, signTop, signW, signH, 9.dp.toPx())
            val filetInset = 8.5.dp.toPx()
            val filet = cutRect(signLeft + filetInset, signTop + filetInset, signW - 2 * filetInset, signH - 2 * filetInset, 4.dp.toPx())
            val plaqueFill = Brush.verticalGradient(
                listOf(Color(0xFF7A1D2A), Color(0xFF300A11), Color(0xFF150407)), startY = signTop, endY = signTop + signH,
            )
            val gilt = Brush.verticalGradient(
                listOf(GiltLight, BattleColors.Gold, GiltDark, BattleColors.Gold, GiltLight), startY = signTop, endY = signTop + signH,
            )
            val bulbs = bulbsAround(signLeft, signTop, signW, signH, 4.5.dp.toPx(), 10.dp.toPx())
            val title = measurer.measure(
                "ENTRACTE",
                TextStyle(
                    brush = Brush.verticalGradient(listOf(Color.White, GiltLight, BattleColors.Gold)),
                    fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp,
                ),
                softWrap = false, maxLines = 1,
            )
            val titleRoom = signW - 2 * filetInset - 6.dp.toPx()
            val titleScale = minOf(1f, titleRoom / title.size.width)

            val hemStroke = Stroke(2.dp.toPx())
            val thinStroke = Stroke(0.7.dp.toPx())
            val trimStroke = Stroke(2.5.dp.toPx())
            val shadeStroke = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
            val plaqueStroke = Stroke(2.dp.toPx())

            fun DrawScope.drawPanel(closed: Float, alpha: Float) {
                // Le pan se resserre vers son bord : les plis se tassent comme un vrai rideau
                translate(left, 0f) {
                    scale(scaleX = closed, scaleY = 1f, pivot = Offset.Zero) {
                        drawRect(edgeShadow, Offset(panelW, top), Size(edgeShadowW, hemY - top), alpha = alpha)
                        drawPath(hemFringe, BattleColors.Gold, alpha = alpha, style = thinStroke)
                        drawPath(panel, velvet, alpha = alpha)
                        drawPath(panel, depth, alpha = alpha)
                        drawPath(hem, GiltDark, alpha = alpha, style = trimStroke)
                        drawPath(hem, GiltLight, alpha = alpha, style = thinStroke)
                        // Mêmes filets que le tapis rouge, sur le bord qui rejoint l'autre pan
                        drawLine(BattleColors.Gold, Offset(panelW - 0.8.dp.toPx(), top), Offset(panelW - 0.8.dp.toPx(), hemY), 1.5.dp.toPx(), alpha = alpha)
                        drawLine(BattleColors.Gold, Offset(panelW - 4.dp.toPx(), top), Offset(panelW - 4.dp.toPx(), hemY), 0.6.dp.toPx(), alpha = 0.6f * alpha)
                    }
                }
            }

            fun DrawScope.drawValance(shown: Float) {
                translate(left, -(1f - shown) * valanceDrop) {
                    drawPath(valanceFringe, BattleColors.Gold, alpha = shown, style = thinStroke)
                    drawPath(valance, valanceBrush, alpha = shown)
                    drawPath(drapeShade, VelvetShadow, alpha = 0.7f * shown, style = shadeStroke)
                    drawPath(drapeShine, VelvetShine, alpha = 0.5f * shown, style = thinStroke)
                    drawPath(valanceTrim, GiltDark, alpha = shown, style = trimStroke)
                    drawPath(valanceTrim, GiltLight, alpha = shown, style = hemStroke)
                    // Glands aux raccords des festons
                    for (i in 1 until SWAGS) {
                        val x = i * swagW
                        drawCircle(GiltLight, 3.dp.toPx(), Offset(x, bandY), alpha = shown)
                        drawLine(BattleColors.Gold, Offset(x, bandY), Offset(x, bandY + 11.dp.toPx()), 3.5.dp.toPx(), StrokeCap.Round, alpha = shown)
                        drawLine(GiltDark, Offset(x, bandY + 5.dp.toPx()), Offset(x, bandY + 6.dp.toPx()), 4.dp.toPx(), alpha = shown)
                    }
                    drawRoundRect(rod, Offset(0f, top - rodH / 2f), Size(width, rodH), CornerRadius(rodH / 2f), alpha = shown)
                    for (x in floatArrayOf(0f, width)) drawCircle(GiltLight, 4.dp.toPx(), Offset(x, top), alpha = shown)
                }
            }

            fun DrawScope.drawSign(now: Float) {
                val enter = ((now - CLOSE_END) / (SIGN_IN_END - CLOSE_END)).coerceIn(0f, 1f)
                val alpha = (enter * 2.5f).coerceAtMost(1f) * (1f - phase(now, SIGN_OUT_START, OPEN_START))
                if (alpha <= 0f) return
                // Arrivée avec un léger dépassement, comme une enseigne qui tombe en place
                val back = enter - 1f
                val pop = 0.55f + 0.45f * (1f + 2.7f * back * back * back + 1.7f * back * back)
                scale(pop, pivot = center) {
                    translate(0f, 3.dp.toPx()) { drawPath(plaque, Color.Black, alpha = 0.45f * alpha) }
                    drawPath(plaque, plaqueFill, alpha = alpha)
                    drawPath(plaque, gilt, alpha = alpha, style = plaqueStroke)
                    drawPath(filet, gilt, alpha = alpha, style = thinStroke)
                    val step = (now / BULB_MILLIS).toInt()
                    bulbs.forEachIndexed { i, bulb ->
                        val lit = (i + step) % 2 == 0
                        if (lit) drawCircle(BulbLit, 3.4.dp.toPx(), bulb, alpha = 0.28f * alpha)
                        drawCircle(if (lit) BulbLit else GiltDark, 1.5.dp.toPx(), bulb, alpha = alpha)
                    }
                    scale(titleScale, pivot = center) {
                        drawText(title, topLeft = Offset(center.x - title.size.width / 2f, center.y - title.size.height / 2f), alpha = alpha)
                    }
                }
            }

            onDrawBehind {
                val now = ms()
                val closed = phase(now, CLOSE_START, CLOSE_END) * (1f - phase(now, OPEN_START, OPEN_END))
                if (closed > 0f) {
                    val alpha = (closed * 4f).coerceAtMost(1f)
                    drawPanel(closed, alpha)
                    scale(scaleX = -1f, scaleY = 1f, pivot = Offset(size.width / 2f, 0f)) { drawPanel(closed, alpha) }
                    drawRect(spotlight, alpha = closed * closed)
                }
                val shown = phase(now, 0, 350) * (1f - phase(now, 1750, 2050))
                if (shown > 0f) drawValance(shown)
                drawSign(now)
            }
        },
    )
}

/** Bord festonné seul, de gauche à droite : [count] courbes de profondeur [sag] sur [width]. */
private fun scallop(width: Float, count: Int, y: Float, sag: Float) = Path().apply {
    val step = width / count
    moveTo(0f, y)
    for (i in 0 until count) quadraticTo((i + 0.5f) * step, y + sag, (i + 1) * step, y)
}

/** Franges verticales qui suivent le bord festonné, un brin tous les [spacing]. */
private fun fringe(width: Float, count: Int, y: Float, sag: Float, spacing: Float, length: Float) = Path().apply {
    val step = width / count
    var x = spacing / 2f
    while (x < width) {
        val t = (x % step) / step
        val edge = y + 2f * t * (1f - t) * sag - 1f
        moveTo(x, edge)
        lineTo(x, edge + length)
        x += spacing
    }
}

private fun cutRect(left: Float, top: Float, width: Float, height: Float, cut: Float) = Path().apply {
    moveTo(left + cut, top)
    lineTo(left + width - cut, top)
    lineTo(left + width, top + cut)
    lineTo(left + width, top + height - cut)
    lineTo(left + width - cut, top + height)
    lineTo(left + cut, top + height)
    lineTo(left, top + height - cut)
    lineTo(left, top + cut)
    close()
}

/** Ampoules régulièrement espacées sur le pourtour de l'enseigne, dans le sens des aiguilles d'une montre. */
private fun bulbsAround(left: Float, top: Float, width: Float, height: Float, inset: Float, spacing: Float): List<Offset> {
    val x0 = left + inset + spacing / 3f
    val x1 = left + width - inset - spacing / 3f
    val y0 = top + inset
    val y1 = top + height - inset
    val across = ((x1 - x0) / spacing).toInt().coerceAtLeast(1)
    val down = ((y1 - y0) / spacing).toInt().coerceAtLeast(1)
    return buildList {
        for (i in 0..across) add(Offset(x0 + (x1 - x0) * i / across, y0))
        for (i in 1 until down) add(Offset(left + width - inset, y0 + (y1 - y0) * i / down))
        for (i in across downTo 0) add(Offset(x0 + (x1 - x0) * i / across, y1))
        for (i in down - 1 downTo 1) add(Offset(left + inset, y0 + (y1 - y0) * i / down))
    }
}
