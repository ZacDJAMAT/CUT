package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Ticket de tour : papier crème, encre sombre, rouge de tampon. */
private val TicketPaperLight = Color(0xFFF9EDCF)
private val TicketPaperDark = Color(0xFFEAD6A2)
private val TicketInk = Color(0xFF1A1410)
private val TicketRed = Color(0xFF9E1B14)
private val TicketGold = Color(0xFFB5902F)

/**
 * Ticket de cinéma pour un tour sans acte. L'écran s'assombrit, le ticket descend du haut en flottant et s'arrête au centre,
 * le numéro est tamponné, un reflet balaie le papier, puis le ticket se déchire et retombe vers le bas comme soufflé.
 * Il reste immobile assez longtemps entre le tampon et la déchirure pour être lu.
 */
@Composable
internal fun CinemaTicketTurn(turn: Int, maxTurns: Int, durationMillis: Int, initialProgress: Float = 0f) {
    val progress = remember { Animatable(initialProgress) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween((durationMillis * (1f - initialProgress)).toInt(), easing = LinearEasing)) }
    val screenWidthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val glowRadius = size.width * 0.7f
                val glow = Brush.radialGradient(listOf(BattleColors.Gold.copy(alpha = 0.28f), Color.Transparent), center = Offset(size.width / 2f, size.height / 2f), radius = glowRadius)
                onDrawBehind { drawTicketScrim(progress.value, glow, glowRadius) }
            }
            .semantics(mergeDescendants = true) {
                contentDescription = "Tour $turn sur $maxTurns"
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(2.5f)
                .graphicsLayer {
                    val p = progress.value
                    // Descente en feuille : l'amplitude de balancement se résorbe en douceur pendant que le ticket ralentit.
                    // L'inclinaison suit le sens du déplacement (décalée d'un quart de période) et un léger basculement donne de la profondeur.
                    val enterT = (p / TICKET_ENTER_END).coerceIn(0f, 1f)
                    val enterDrop = 0.5f + 0.5f * cos(PI.toFloat() * enterT)
                    val enterAmp = 1f - smootherstep(0f, 1f, enterT)
                    val enterPhase = enterT * 1.75f * 2f * PI.toFloat()
                    // Immobile au centre : juste un léger flottement, qui s'éteint juste avant la déchirure
                    val hover = sin(p * 5f * PI.toFloat()) * smootherstep(TICKET_ENTER_END, TICKET_ENTER_END + 0.08f, p) * (1f - smootherstep(TICKET_TEAR_START - 0.04f, TICKET_TEAR_START, p))
                    // Secousse de la déchirure
                    val tearKick = bell((p - TICKET_TEAR_START) / (TICKET_TEAR_END - TICKET_TEAR_START))
                    val stamp = bell((p - TICKET_STAMP_START) / (TICKET_STAMP_END - TICKET_STAMP_START))
                    // Chute : départ doux, balancement de plus en plus large, comme soufflé vers le bas
                    val fallT = ((p - TICKET_FALL_START) / (1f - TICKET_FALL_START)).coerceIn(0f, 1f)
                    val fallDrop = sinEaseIn(fallT)
                    val fallAmp = smootherstep(0f, 0.35f, fallT)
                    val fallPhase = fallT * 1.5f * 2f * PI.toFloat()
                    cameraDistance = 12f * density
                    translationX = enterAmp * sin(enterPhase) * screenWidthPx * 0.16f + tearKick * 4f * density +
                        fallAmp * sin(fallPhase) * screenWidthPx * 0.2f
                    translationY = -enterDrop * screenHeightPx * 0.6f + hover * 3f * density + fallDrop * screenHeightPx * 0.65f
                    rotationZ = enterAmp * cos(enterPhase) * 14f + hover * 1.2f - tearKick * 3f + fallAmp * cos(fallPhase) * 18f
                    rotationY = enterAmp * sin(enterPhase * 1.3f) * 28f + fallAmp * sin(fallPhase * 1.2f) * 35f
                    val scale = (0.9f + 0.1f * (1f - enterDrop)) * (1f + 0.03f * stamp) * (1f - 0.12f * fallDrop)
                    scaleX = scale
                    scaleY = scale
                    alpha = smootherstep(0f, 0.08f, p) * (1f - smootherstep(0.5f, 1f, fallT))
                },
        ) {
            // Souche : tombe pendant la déchirure
            Box(
                Modifier
                    .fillMaxHeight()
                    .weight(TICKET_STUB_WEIGHT)
                    .graphicsLayer {
                        // Arrachage rapide, puis la souche tombe en tournoyant plus vite que le ticket
                        val rip = smootherstep(0f, 1f, (progress.value - TICKET_TEAR_START) / (TICKET_TEAR_END - TICKET_TEAR_START))
                        val fallT = ((progress.value - TICKET_TEAR_START) / (1f - TICKET_TEAR_START)).coerceIn(0f, 1f)
                        val flutter = sin(fallT * 5f * PI.toFloat()) * fallT
                        translationX = -rip * 8f * density + flutter * 14f * density
                        translationY = sinEaseIn(fallT) * screenHeightPx * 0.5f
                        rotationZ = -22f * rip + flutter * 12f
                        alpha = 1f - smootherstep(0.55f, 1f, fallT)
                    }
                    .drawWithCache {
                        val path = stubTicketPath(size.width, size.height, 10.dp.toPx(), 8.dp.toPx())
                        val paper = Brush.verticalGradient(listOf(TicketPaperLight, TicketPaperDark))
                        onDrawBehind { drawPath(path, paper) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "N° ${turn.toString().padStart(2, '0')}",
                    modifier = Modifier.graphicsLayer { rotationZ = -90f },
                    color = TicketRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                    softWrap = false,
                )
            }
            // Corps du ticket : papier, bordure intérieure, reflet, perforation à gauche
            Box(
                Modifier
                    .fillMaxHeight()
                    .weight(1f - TICKET_STUB_WEIGHT)
                    .drawWithCache {
                        val noch = 8.dp.toPx()
                        val path = bodyTicketPath(size.width, size.height, 10.dp.toPx(), noch)
                        val paper = Brush.verticalGradient(listOf(TicketPaperLight, TicketPaperDark))
                        val bandW = size.width * 0.35f
                        val gloss = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent), startX = 0f, endX = bandW)
                        val border = Stroke(1.5.dp.toPx())
                        val inset = 10.dp.toPx()
                        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
                        onDrawBehind {
                            drawPath(path, paper)
                            clipPath(path) {
                                drawRect(TicketGold.copy(alpha = 0.7f), Offset(inset, inset), Size(size.width - 2f * inset, size.height - 2f * inset), style = border)
                                val sweep = smoothstep(TICKET_GLOSS_START, TICKET_GLOSS_END, progress.value)
                                withTransform({ translate(left = -bandW + sweep * (size.width + bandW)) }) {
                                    drawRect(gloss, size = Size(bandW, size.height))
                                }
                            }
                            drawLine(TicketInk.copy(alpha = 0.55f), Offset(1.dp.toPx(), noch), Offset(1.dp.toPx(), size.height - noch), strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("★  CINÉMA CUT  ★", color = TicketRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, softWrap = false)
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("TOUR", color = TicketInk, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Spacer(Modifier.width(10.dp))
                        // Le numéro est tamponné : il arrive gros et net, puis se cale à sa taille. Le tour courant domine le total.
                        Text(
                            buildAnnotatedString {
                                append(turn.toString())
                                withStyle(SpanStyle(fontSize = 26.sp, color = TicketInk.copy(alpha = 0.6f))) { append("/$maxTurns") }
                            },
                            modifier = Modifier.graphicsLayer {
                                val t = ((progress.value - TICKET_STAMP_START) / (TICKET_STAMP_END - TICKET_STAMP_START)).coerceIn(0f, 1f)
                                val scale = 1.5f - 0.5f * easeOutCubic(t)
                                scaleX = scale
                                scaleY = scale
                                alpha = (t * 3f).coerceIn(0f, 1f)
                            },
                            color = TicketInk,
                            fontSize = 58.sp,
                            fontWeight = FontWeight.Black,
                            style = TextStyle(shadow = Shadow(TicketRed.copy(alpha = 0.28f), Offset(3f, 3f), 0f)),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        Modifier
                            .width(120.dp)
                            .height(1.5.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, TicketRed, Color.Transparent)))
                    )
                }
            }
        }
    }
}

/** Voile sombre qui monte avec l'arrivée du ticket et retombe à sa sortie, avec un halo doré derrière lui. */
private fun DrawScope.drawTicketScrim(p: Float, glowBrush: Brush, glowRadius: Float) {
    val fadeOut = 1f - smootherstep(TICKET_SCRIM_OUT_START, 1f, p)
    drawRect(Color.Black, alpha = 0.62f * smootherstep(0f, TICKET_SCRIM_IN_END, p) * fadeOut)
    val glow = smootherstep(TICKET_ENTER_END - 0.1f, TICKET_STAMP_END, p) * fadeOut
    if (glow > 0f) {
        drawCircle(glowBrush, radius = glowRadius, center = center, alpha = glow)
    }
}

/** Corps du ticket : coins arrondis à droite, encoches de perforation en demi-cercle sur le bord gauche. */
private fun bodyTicketPath(w: Float, h: Float, corner: Float, notch: Float): Path = Path().apply {
    moveTo(notch, 0f)
    lineTo(w - corner, 0f)
    arcTo(Rect(w - 2f * corner, 0f, w, 2f * corner), -90f, 90f, false)
    lineTo(w, h - corner)
    arcTo(Rect(w - 2f * corner, h - 2f * corner, w, h), 0f, 90f, false)
    lineTo(notch, h)
    arcTo(Rect(-notch, h - notch, notch, h + notch), 0f, -90f, false)
    lineTo(0f, notch)
    arcTo(Rect(-notch, -notch, notch, notch), 90f, -90f, false)
    close()
}

/** Souche : coins arrondis à gauche, encoches de perforation sur le bord droit (miroir du corps). */
private fun stubTicketPath(w: Float, h: Float, corner: Float, notch: Float): Path = Path().apply {
    moveTo(corner, 0f)
    lineTo(w - notch, 0f)
    arcTo(Rect(w - notch, -notch, w + notch, notch), 180f, -90f, false)
    lineTo(w, h - notch)
    arcTo(Rect(w - notch, h - notch, w + notch, h + notch), -90f, -90f, false)
    lineTo(corner, h)
    arcTo(Rect(0f, h - 2f * corner, 2f * corner, h), 90f, 90f, false)
    lineTo(0f, corner)
    arcTo(Rect(0f, 0f, 2f * corner, 2f * corner), 180f, 90f, false)
    close()
}

/** Bobine d'acte : le cadre de pellicule projeté prend feu depuis le centre, puis le titre apparaît sur l'écran noir. */
@Composable
internal fun FilmReelAct(numeral: String, subtitle: String, durationMillis: Int) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis, easing = LinearEasing)) }
    val blobs = remember { burnBlobs() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .semantics(mergeDescendants = true) {
                contentDescription = "$numeral, $subtitle"
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        // Couche hors écran : le trou de brûlure y découpe la pellicule jusqu'au noir de la salle
        Box(
            Modifier
                .fillMaxWidth(0.8f)
                .aspectRatio(1.5f)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawBehind { drawFilmBurn(progress.value, blobs) },
        )
        Column(
            Modifier.graphicsLayer {
                val p = progress.value
                val reveal = smoothstep(REEL_TITLE_IN_START, REEL_TITLE_IN_END, p)
                alpha = reveal * (1f - smoothstep(0.9f, 1f, p))
                scaleX = 0.92f + 0.08f * reveal
                scaleY = 0.92f + 0.08f * reveal
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedCinemaText(numeral, BattleColors.Gold, fontSize = 42.sp, letterSpacing = 6.sp)
            Box(
                Modifier
                    .width(220.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                BattleColors.CinemaChrome,
                                BattleColors.Gold,
                                BattleColors.CinemaChrome,
                                Color.Transparent,
                            )
                        )
                    )
            )
            OutlinedCinemaText(subtitle, Color.White, fontSize = 22.sp, letterSpacing = 8.sp)
        }
    }
}

/** Titre façon cinéma : contour noir épais et remplissage coloré. */
@Composable
private fun OutlinedCinemaText(text: String, color: Color, fontSize: TextUnit, letterSpacing: TextUnit) {
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = Color.Black,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = letterSpacing,
            textAlign = TextAlign.Center,
            style = TextStyle(drawStyle = Stroke(width = 8f, join = StrokeJoin.Round)),
        )
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = letterSpacing,
            textAlign = TextAlign.Center,
        )
    }
}

/** Dessine la pellicule et sa brûlure. Lu en phase de rendu seulement : aucune recomposition pendant l'animation. */
private fun DrawScope.drawFilmBurn(p: Float, blobs: List<BurnBlob>) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val reach = hypot(size.width / 2f, size.height / 2f)

    // Pellicule éclairée par le projecteur, avec un éclat blanc à l'allumage
    drawRect(Brush.radialGradient(listOf(Color(0xFFFFFBEF), Color(0xFFE9C47E)), center, reach))
    drawRect(Color.White, alpha = (1f - p / REEL_BURN_START).coerceIn(0f, 1f) * 0.8f)

    // Perforations de la pellicule, découpées dans les bandes haute et basse
    val holeW = size.width / 22f
    val holeH = size.height * 0.09f
    for (i in 0 until 10) {
        val x = size.width * (i + 0.5f) / 10f - holeW / 2f
        drawRoundRect(Color.Black, Offset(x, size.height * 0.07f), Size(holeW, holeH), CornerRadius(holeW * 0.3f), blendMode = BlendMode.Clear)
        drawRoundRect(Color.Black, Offset(x, size.height * 0.84f), Size(holeW, holeH), CornerRadius(holeW * 0.3f), blendMode = BlendMode.Clear)
    }

    val burn = smoothstep(REEL_BURN_START, REEL_BURN_END, p)
    if (burn <= 0f) return
    val radius = burn * reach * 1.2f
    val flicker = 0.85f + 0.15f * sin(p * 60f)

    // Lueur incandescente qui déborde du trou
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFF3B0), 0.55f to Color(0xFFFFA43A), 0.8f to Color(0xFFD9411C), 1f to Color.Transparent,
            center = center,
            radius = radius * 1.3f,
        ),
        radius = radius * 1.3f,
        center = center,
        alpha = flicker,
    )
    // Bord carbonisé : presque noir, irrégulier grâce aux petits cercles
    for (blob in blobs) {
        val r = radius * 1.15f * blob.r
        drawCircle(BurnChar, radius = r, center = center + Offset(blob.dx, blob.dy) * (radius * 1.15f))
    }
    // Trou : la pellicule est consumée jusqu'au noir de la salle
    drawCircle(Color.Black, radius = radius * 0.4f, center = center, blendMode = BlendMode.Clear)
    for (blob in blobs) {
        drawCircle(Color.Black, radius = radius * blob.r, center = center + Offset(blob.dx, blob.dy) * radius, blendMode = BlendMode.Clear)
    }
}

/** Cercles qui forment le contour irrégulier du trou : positions normalisées, extension maximale de 1. */
private class BurnBlob(val dx: Float, val dy: Float, val r: Float)

private val BurnChar = Color(0xFF120905)
private const val BURN_SEED = 7
private const val BURN_BLOB_COUNT = 11

private fun burnBlobs(): List<BurnBlob> {
    val random = Random(BURN_SEED)
    return List(BURN_BLOB_COUNT) { i ->
        val angle = (i + random.nextFloat() * 0.6f) * 2f * PI.toFloat() / BURN_BLOB_COUNT
        val distance = 0.3f + 0.3f * random.nextFloat()
        val radius = 0.3f + 0.1f * random.nextFloat()
        BurnBlob(cos(angle) * distance, sin(angle) * distance, radius)
    }
}

/** Phases du ticket, en fraction de sa durée : voile, entrée, tampon, reflet, déchirure de la souche, sortie. */
private const val TICKET_STUB_WEIGHT = 0.27f
private const val TICKET_SCRIM_IN_END = 0.10f
private const val TICKET_ENTER_END = 0.30f
private const val TICKET_STAMP_START = 0.28f
private const val TICKET_STAMP_END = 0.40f
private const val TICKET_GLOSS_START = 0.40f
private const val TICKET_GLOSS_END = 0.58f
private const val TICKET_TEAR_START = 0.64f
private const val TICKET_TEAR_END = 0.72f
private const val TICKET_FALL_START = 0.70f
private const val TICKET_SCRIM_OUT_START = 0.80f

private const val REEL_BURN_START = 0.12f
private const val REEL_BURN_END = 0.62f
private const val REEL_TITLE_IN_START = 0.6f
private const val REEL_TITLE_IN_END = 0.78f

private fun smoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun easeOutCubic(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

/** Transition lisse : vitesse nulle aux deux bornes, sans à-coup au départ ni à l'arrivée. */
private fun smootherstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * t * (t * (t * 6f - 15f) + 10f)
}

/** Impulsion qui part de zéro et revient à zéro (sin² : pas de saut de vitesse aux bornes). */
private fun bell(x: Float): Float {
    val s = sin(PI.toFloat() * x.coerceIn(0f, 1f))
    return s * s
}

/** Chute qui démarre en douceur (vitesse nulle au départ), puis gagne en régularité. */
private fun sinEaseIn(t: Float): Float = 1f - cos(PI.toFloat() * 0.5f * t.coerceIn(0f, 1f))


/** Affiche l'annonce choisie : bobine pour un acte, ticket pour un tour. */
@Composable
internal fun BattleAnnouncementOverlay(announcement: BattleAnnouncement) {
    when (announcement) {
        is BattleAnnouncement.Act -> FilmReelAct(announcement.numeral, announcement.subtitle, announcement.durationMillis)
        is BattleAnnouncement.Turn -> CinemaTicketTurn(announcement.turn, announcement.maxTurns, announcement.durationMillis)
    }
}

/** Annonce du dernier jour : plein écran, ~700 ms, sans bloquer le jeu (ignorée si animations réduites). */
@Composable
internal fun LastDayBanner() {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).graphicsLayer { alpha = (p.value * 2f).coerceIn(0f, 1f) },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.graphicsLayer { scaleX = 0.7f + 0.3f * p.value; scaleY = 0.7f + 0.3f * p.value }.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("DERNIER JOUR", color = BattleColors.Gold, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, softWrap = false)
            Text("Bonus des personnes renforcés", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}
