package com.saturne.cut.ui.screens.battle.menu

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.board.BattleSmoke
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Attente avant l'entrée : le fondu d'arrivée de l'écran est déjà bien avancé quand les noms bougent. */
private const val START_DELAY_MS = 200L
private const val SIDES_IN_MS = 750
private const val VS_DELAY_MS = 300L
private const val VS_IN_MS = 450
private const val HOLD_MS = 1300L
private const val EXIT_MS = 420

/** Part de la largeur parcourue par un nom à l'entrée et à la sortie. */
private const val SLIDE_SHARE = 0.35f

/** Fondu entre le menu, cet écran et le plateau. */
internal const val VERSUS_FADE_MS = 450

/** Hauteur (fraction de l'écran) de la diagonale au bord gauche et au bord droit. */
private const val CUT_LEFT = 0.57f
private const val CUT_RIGHT = 0.43f

/** Distance entre le centre de l'écran et le centre de chaque nom. */
private val NAME_OFFSET = 100.dp

/** Épaisseur de la bordure noire autour du « VS ». */
private val VS_OUTLINE = 9.dp

private val VsStyle = TextStyle(fontSize = 96.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)

/**
 * Affiche « Versus » avant la partie, sur le décor du hub (lumières et fumée) : le nom de l'adversaire au-dessus d'une diagonale
 * dorée, celui du joueur au-dessous, et « VS » au centre. Aucune carte n'est montrée. Un toucher passe l'écran.
 */
@Composable
fun VersusScreen(
    playerName: String,
    opponentName: String,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberMotionEnabled()
    val finish by rememberUpdatedState(onFinished)
    val sides = remember { Animatable(if (motion) 0f else 1f) }
    val versus = remember { Animatable(if (motion) 0f else 1f) }
    val exit = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    // Entrée puis attente ; un toucher passe directement à la sortie, jouée elle aussi en douceur
    LaunchedEffect(skipped) {
        if (!skipped) {
            if (motion) {
                delay(START_DELAY_MS.milliseconds)
                launch { sides.animateTo(1f, tween(SIDES_IN_MS, easing = LinearOutSlowInEasing)) }
                delay(VS_DELAY_MS.milliseconds)
                versus.animateTo(1f, tween(VS_IN_MS, easing = FastOutSlowInEasing))
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            delay(HOLD_MS.milliseconds)
        }
        if (motion) exit.animateTo(1f, tween(EXIT_MS, easing = FastOutSlowInEasing))
        finish()
    }

    Box(
        modifier
            .fillMaxSize()
            .background(BattleColors.Ink)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Commencer la partie") { skipped = true }
            .semantics { contentDescription = "$playerName contre $opponentName" },
    ) {
        BattleBackdrop(Modifier.fillMaxSize())
        BattleSmoke(Modifier.fillMaxSize())
        // La coupe dorée se trace de gauche à droite
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - exit.value }) {
            val start = Offset(0f, size.height * CUT_LEFT)
            val end = Offset(size.width, size.height * CUT_RIGHT)
            drawLine(BattleColors.Gold, start, lerp(start, end, sides.value), 5.dp.toPx(), alpha = sides.value)
        }
        // L'adversaire glisse depuis la droite, le joueur depuis la gauche ; ils repartent de leur côté
        SideTitle(
            "ADVERSAIRE", opponentName, BattleColors.Theirs, Alignment.End,
            Modifier.align(Alignment.CenterEnd).offset(y = -NAME_OFFSET).graphicsLayer {
                translationX = size.width * SLIDE_SHARE * (1f - sides.value + exit.value)
                alpha = sides.value * (1f - exit.value)
            },
        )
        SideTitle(
            "VOUS", playerName, BattleColors.Mine, Alignment.Start,
            Modifier.align(Alignment.CenterStart).offset(y = NAME_OFFSET).graphicsLayer {
                translationX = -size.width * SLIDE_SHARE * (1f - sides.value + exit.value)
                alpha = sides.value * (1f - exit.value)
            },
        )
        // Le « VS » se pose au centre : la bordure noire d'abord, les lettres d'or par-dessus
        Box(
            Modifier.align(Alignment.Center).graphicsLayer {
                val scale = 1f + 0.6f * (1f - versus.value) + 0.25f * exit.value
                scaleX = scale
                scaleY = scale
                alpha = versus.value * (1f - exit.value)
            },
        ) {
            val outline = with(LocalDensity.current) { VS_OUTLINE.toPx() }
            Text(
                "VS", color = Color.Black, style = VsStyle.copy(drawStyle = Stroke(outline, join = StrokeJoin.Round)),
                modifier = Modifier.padding(horizontal = VS_OUTLINE),
            )
            Text("VS", style = VsStyle.copy(brush = MythTitleBrush), modifier = Modifier.padding(horizontal = VS_OUTLINE))
        }
    }
}

@Composable
private fun SideTitle(camp: String, name: String, tint: Color, side: Alignment.Horizontal, modifier: Modifier = Modifier) {
    val align = if (side == Alignment.End) TextAlign.End else TextAlign.Start
    // L'ombre garde les noms lisibles sur les lumières du décor
    val shadow = TextStyle(shadow = Shadow(Color.Black, Offset(0f, 3f), blurRadius = 12f))
    Column(modifier.fillMaxWidth(0.8f).padding(horizontal = 28.dp), horizontalAlignment = side) {
        Text(camp, color = tint, style = shadow, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
        Text(
            name.uppercase(), color = BattleColors.OnDark, style = shadow, fontSize = 30.sp, lineHeight = 34.sp,
            fontWeight = FontWeight.Black, textAlign = align, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** L'animation rejouée en boucle : lancer le mode interactif de l'aperçu (ou « Run Preview » sur un téléphone). */
@Preview(widthDp = 360, heightDp = 740, name = "Versus : animation en boucle")
@Composable
private fun VersusLoopPreview() {
    var run by remember { mutableIntStateOf(0) }
    // Même fondu que dans le hub entre deux passages
    Crossfade(run, animationSpec = tween(VERSUS_FADE_MS), label = "boucle") { current ->
        VersusSample(onFinished = { if (current == run) run++ })
    }
}

/** L'image finale, visible sans lancer d'animation. */
@Preview(widthDp = 360, heightDp = 740, name = "Versus : image finale")
@Composable
private fun VersusStillPreview() = ProvideMotionEnabled(false) { VersusSample(onFinished = {}) }

@Composable
private fun VersusSample(onFinished: () -> Unit) = VersusScreen(
    playerName = RealDecks.all.first().name,
    opponentName = RealDecks.all.last().name,
    onFinished = onFinished,
)
