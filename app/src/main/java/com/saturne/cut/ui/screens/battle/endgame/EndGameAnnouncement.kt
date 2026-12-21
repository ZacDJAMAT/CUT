package com.saturne.cut.ui.screens.battle.endgame

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.screens.battle.EndGameUi
import com.saturne.cut.ui.screens.battle.GameResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Durée de l'annonce, en millisecondes : la victoire garde un peu plus longtemps l'écran pour qu'on la savoure. */
private const val VICTORY_MILLIS = 2600
private const val SOBER_MILLIS = 2200
/** Sans animations : l'annonce reste affichée ce temps, dans son état final. */
private const val STATIC_MILLIS = 900L
private const val STATIC_PROGRESS = 0.9f

/** Chronologie (fractions de l'annonce) : le bandeau arrive par la droite en douceur ; en défaite, il se fissure. */
private const val DROP_FROM = 0.08f
private const val DROP_TO = 0.42f
private const val LAND = DROP_TO
private const val CRACK_FROM = 0.40f
private const val CRACK_TO = 0.58f
private const val SUB_FROM = 0.50f
/** Le contenu s'efface sur la fin pour laisser la place au panneau. */
private const val FADE_OUT_FROM = 0.94f

/**
 * Annonce de fin de partie, puis [onDone]. Un toucher la passe. Même mise en scène pour les trois résultats :
 * le bandeau arrive par la droite en douceur au centre d'une fin de bobine (grain, rayures, projecteur qui vacille) et fait vibrer le téléphone.
 * - Victoire : bandeau bleu du jeu cerné d'or.
 * - Défaite : bandeau rouge sombre qui se fissure.
 * - Égalité : bandeau gris.
 * Le fond en shader AGSL demande Android 13 ; avant, un dégradé simple le remplace.
 */
@Composable
internal fun EndGameAnnouncement(end: EndGameUi, motion: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val result = end.result
    val victory = result == GameResult.VICTORY
    val theme = remember(result) { endGameTheme(result) }
    val totalMillis = if (victory) VICTORY_MILLIS else SOBER_MILLIS
    val totalSeconds = totalMillis / 1000f
    val title = when (result) {
        GameResult.VICTORY -> "VICTOIRE !"
        GameResult.DEFEAT -> "DÉFAITE"
        GameResult.DRAW -> "ÉGALITÉ"
    }

    val progress = remember { Animatable(0f) }
    val onDoneNow by rememberUpdatedState(onDone)
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(result, motion) {
        if (motion) {
            // Le choc du bandeau se sent dans la main au moment où il s'immobilise
            launch {
                delay((LAND * totalMillis).toLong())
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            progress.animateTo(1f, tween(totalMillis, easing = LinearEasing))
        } else {
            progress.snapTo(STATIC_PROGRESS)
            delay(STATIC_MILLIS)
        }
        onDoneNow()
    }

    // Couleurs du jeu : ambre du cinéma en victoire, rouge des adversaires en défaite, gris neutre en égalité
    val lamp = when (result) {
        GameResult.VICTORY -> BattleColors.CinemaAmber
        GameResult.DEFEAT -> Color(0xFFC0301F)
        GameResult.DRAW -> Color(0xFF7C849A)
    }
    val plateBase = if (victory) BattleColors.Mine else theme.accent
    val plateTop = lerp(plateBase, Color.Black, 0.45f)
    val plateBottom = lerp(plateBase, Color.Black, 0.82f)
    val plateEdge = if (victory) BattleColors.Gold else theme.outline
    val shader = remember { createEndShader(REEL_BACKDROP_AGSL) }
    val brush = remember(shader) {
        if (Build.VERSION.SDK_INT >= 33 && shader != null) ShaderBrush(shader) else null
    }

    BoxWithConstraints(
        modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .pointerInput(Unit) { detectTapGestures { onDoneNow() } }
            .semantics(mergeDescendants = true) {
                contentDescription = "Résultat : $title" + (end.forfeitText?.let { ", $it" } ?: ", ${end.roomsMine} salles à ${end.roomsTheirs}")
                liveRegion = LiveRegionMode.Assertive
            },
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - endSmooth(FADE_OUT_FROM, 1f, progress.value); compositingStrategy = CompositingStrategy.ModulateAlpha }, contentAlignment = Alignment.Center) {
            // Fond : fin de bobine
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val p = progress.value
                    if (Build.VERSION.SDK_INT >= 33 && shader != null && brush != null) drawReelBackdrop(shader, brush, p, p * totalSeconds, lamp)
                    else drawRect(Brush.radialGradient(listOf(lamp.copy(alpha = 0.5f), Color.Black), Offset(size.width / 2f, size.height * 0.46f), size.height * 0.8f), alpha = endSmooth(0f, 0.1f, p))
                },
            )

            // Bandeau et score : le bandeau arrive par la droite en douceur
            Column(
                Modifier.fillMaxWidth().graphicsLayer {
                    val p = progress.value
                    val u = ((p - DROP_FROM) / (DROP_TO - DROP_FROM)).coerceIn(0f, 1f)
                    translationX = (1f - endEaseOutCubic(u)) * widthPx
                    alpha = endSmooth(DROP_FROM, DROP_FROM + 0.04f, p)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth(0.9f).height(116.dp).drawWithCache {
                        val path = platePath(size, broken = !victory)
                        val crack = if (result == GameResult.DEFEAT) crackPath(size) else null
                        onDrawBehind {
                            drawPlate(path, plateTop, plateBottom, plateEdge, crack, endSmooth(CRACK_FROM, CRACK_TO, progress.value))
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    ChromeText(
                        title, sizeDp = 44f, theme = theme,
                        modifier = Modifier.graphicsLayer { alpha = endSmooth(DROP_FROM + 0.08f, DROP_TO + 0.06f, progress.value) },
                    )
                }
                Column(
                    Modifier.graphicsLayer {
                        val a = endSmooth(SUB_FROM, SUB_FROM + 0.10f, progress.value)
                        alpha = a
                        translationY = (1f - a) * 12f * density
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (end.forfeitText != null) "FORFAIT" else "${end.roomsMine} – ${end.roomsTheirs}", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
                    )
                    Text("SALLES GAGNÉES", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                }
            }
        }
    }
}

/** Plaque rectangulaire ; [broken] : l'angle inférieur droit est arraché (défaite et égalité). */
private fun platePath(size: Size, broken: Boolean): Path = Path().apply {
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    if (broken) {
        lineTo(size.width, size.height * 0.74f)
        lineTo(size.width * 0.93f, size.height)
    } else {
        lineTo(size.width, size.height)
    }
    lineTo(0f, size.height)
    close()
}

private fun crackPath(size: Size): Path = Path().apply {
    moveTo(size.width * 0.60f, 0f)
    lineTo(size.width * 0.55f, size.height * 0.28f)
    lineTo(size.width * 0.62f, size.height * 0.45f)
    lineTo(size.width * 0.50f, size.height * 0.68f)
    lineTo(size.width * 0.55f, size.height * 0.85f)
    lineTo(size.width * 0.47f, size.height)
}

/**
 * Plaque : dégradé sombre, filet clair en haut, contour [edge].
 * [crack] : fissure qui se propage de haut en bas selon [crackProgress] (0 à 1).
 */
private fun DrawScope.drawPlate(path: Path, top: Color, bottom: Color, edge: Color, crack: Path?, crackProgress: Float) {
    drawPath(path, Brush.verticalGradient(listOf(top, bottom)))
    clipPath(path) {
        drawRect(Color.White.copy(alpha = 0.12f), size = Size(size.width, 1.5.dp.toPx()))
        drawRect(Color.Black.copy(alpha = 0.25f), topLeft = Offset(0f, size.height * 0.7f), size = Size(size.width, size.height * 0.3f))
    }
    drawPath(path, edge, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))
    if (crack != null && crackProgress > 0f) {
        val measure = PathMeasure().apply { setPath(crack, false) }
        val segment = Path()
        measure.getSegment(0f, measure.length * crackProgress, segment, true)
        drawPath(segment, edge.copy(alpha = 0.45f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(segment, Color.Black.copy(alpha = 0.9f), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, name = "Annonce victoire")
@Composable
private fun EndGameVictoryAnnouncementPreview() = EndGameAnnouncement(sampleEndGame(), motion = true, onDone = {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, name = "Annonce défaite")
@Composable
private fun EndGameDefeatAnnouncementPreview() = EndGameAnnouncement(sampleEndGame(GameResult.DEFEAT), motion = true, onDone = {})
