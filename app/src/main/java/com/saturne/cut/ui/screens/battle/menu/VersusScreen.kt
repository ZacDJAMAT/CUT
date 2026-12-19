package com.saturne.cut.ui.screens.battle.menu

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedShape
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.components.battle.board.BattleSmoke
import com.saturne.cut.ui.components.battle.hexagonPath
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private const val ENTER_MS = 650
private const val REVEAL_MS = 700
private const val DOTS_MS = 1500

/** Attente avant l'entrée, puis temps laissé aux deux joueurs à l'écran, puis sortie (adversaire connu d'avance). */
private const val START_DELAY_MS = 200L
private const val HOLD_MS = 1300L
private const val EXIT_MS = 420

/** Partie qui suit une recherche : l'écran de recherche a déjà tout montré, le « Versus » ne fait que conclure. */
private const val SETTLED_HOLD_MS = 500L

/** Fondu entre le menu, cet écran et le plateau. */
internal const val VERSUS_FADE_MS = 450

private val HexSize = 104.dp
private val PlateHeight = 78.dp
private val VsSize = 78.dp

/** Marge entre l'écran et les bandeaux, plus large que celle des hexagones : ceux-ci, plus près du bord, s'alignent dessus. */
private val BannerMargin = 36.dp
private val HexMargin = 14.dp

/** Part du bandeau qui passe sous l'hexagone, et distance entre l'hexagone et le texte. */
private val PlateOverlap = 30.dp
private val TextGap = 22.dp

/** Marge entre le bord de l'écran et le bandeau, côté hexagone : l'hexagone, la part cachée sous lui, puis le bandeau. */
private val PlateHexSide = HexMargin + HexSize - PlateOverlap

/** Place toujours réservée au bouton « Annuler » : la recherche et le « Versus » se superposent sans que rien ne bouge. */
private val CancelHeight = 52.dp

/**
 * L'écran « Versus » de toutes les parties, sur le décor du hub : moi en haut, « VS » au centre, l'adversaire en bas.
 *
 * - Adversaire connu d'avance ([opponentName] donné, avec [onFinished]) : contre l'IA ou un ami, les deux joueurs s'affichent de
 *   suite, restent un instant puis l'écran se retire ([onFinished]) ; un toucher passe. [settled] : l'écran de recherche a déjà
 *   tout montré, les joueurs sont déjà en place et l'écran ne fait que conclure, plus brièvement.
 * - Recherche d'adversaire ([opponentName] null au départ, [onCancel] pour annuler) : l'emplacement de l'adversaire attend ;
 *   quand [opponentName] arrive, il s'éclaire, son pseudo remplace le texte d'attente et « VS » bat une fois. L'écran ne
 *   se retire pas seul : l'appelant enchaîne.
 */
@Composable
fun VersusScreen(
    playerName: String,
    opponentName: String?,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
    onFinished: (() -> Unit)? = null,
    settled: Boolean = false,
) {
    val motion = rememberMotionEnabled()
    val found = opponentName != null
    val enter = remember { Animatable(if (motion && !settled) 0f else 1f) }
    val exit = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    var skipped by remember { mutableStateOf(false) }
    // Un adversaire connu d'avance s'affiche tout de suite (l'état de départ est déjà « trouvé ») ; seule l'arrivée en cours de recherche s'anime
    val reveal by animateFloatAsState(if (found) 1f else 0f, if (motion) tween(REVEAL_MS, easing = FastOutSlowInEasing) else snap(), label = "reveal")
    val pop by animateFloatAsState(
        if (found) 1f else 0f,
        if (motion) spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow) else snap(),
        label = "pop",
    )
    val haptic = LocalHapticFeedback.current
    val startedSearching = remember { opponentName == null }
    LaunchedEffect(found) { if (found && startedSearching && motion) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    // Entrée, attente, sortie ; un toucher passe à la sortie. Sans [onFinished] (recherche), l'écran reste jusqu'à ce que l'appelant l'ôte
    LaunchedEffect(skipped) {
        if (!skipped) {
            if (motion && !settled) {
                delay(START_DELAY_MS.milliseconds)
                enter.animateTo(1f, tween(ENTER_MS, easing = LinearOutSlowInEasing))
            }
            if (finish == null) return@LaunchedEffect
            delay((if (settled) SETTLED_HOLD_MS else HOLD_MS).milliseconds)
        }
        if (finish == null) return@LaunchedEffect
        if (motion) exit.animateTo(1f, tween(EXIT_MS, easing = FastOutSlowInEasing))
        finish?.invoke()
    }
    val description = if (found) stringResource(R.string.matchmaking_found, opponentName.orEmpty()) else stringResource(R.string.matchmaking_searching)
    val skip = if (onFinished != null) {
        Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.versus_skip)) { skipped = true }
    } else Modifier

    Box(modifier.fillMaxSize().background(BattleColors.Ink).then(skip).semantics { contentDescription = description }) {
        BattleBackdrop(Modifier.fillMaxSize())
        BattleSmoke(Modifier.fillMaxSize())
        // Éclair au moment où l'adversaire est trouvé : monte puis retombe pendant le fondu
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = 4f * reveal * (1f - reveal) * 0.55f }
                .background(Brush.radialGradient(listOf(Color.White, Color.Transparent))),
        )
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = 1f - exit.value }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PlayerRow(playerName, enter.value, exit.value)
                    VsMark(found, reveal, enter.value)
                    OpponentRow(opponentName, reveal, pop, enter.value, exit.value)
                }
            }
            Box(Modifier.padding(bottom = 28.dp).height(CancelHeight).width(220.dp)) {
                if (onCancel != null) {
                    SlantedButton(
                        stringResource(R.string.matchmaking_cancel).uppercase(), onCancel, SlantedVariant.DANGER,
                        Modifier.fillMaxWidth().graphicsLayer { alpha = 1f - reveal },
                        enabled = !found,
                    )
                }
            }
        }
    }
}

/** Moi : l'hexagone à gauche, recouvrant le bandeau. */
@Composable
private fun PlayerRow(name: String, enter: Float, exit: Float) {
    Box(
        Modifier.fillMaxWidth().height(HexSize).graphicsLayer {
            translationX = -size.width * 0.5f * (1f - enter + exit)
            alpha = enter
        },
    ) {
        Plate(Modifier.align(Alignment.CenterEnd).padding(start = PlateHexSide, end = BannerMargin).fillMaxWidth(), leaning = true, tint = BattleColors.Mine) {
            Column(Modifier.padding(start = PlateOverlap + TextGap, end = 28.dp)) {
                Tag(stringResource(R.string.matchmaking_you), BattleColors.Mine)
                PlayerName(name, TextAlign.Start)
            }
        }
        Hex(name.firstOrNull()?.uppercase() ?: "?", BattleColors.Mine, Modifier.align(Alignment.CenterStart).padding(start = HexMargin))
    }
}

/** L'adversaire : bandeau à gauche, hexagone à droite (vide tant qu'il n'est pas trouvé). */
@Composable
private fun OpponentRow(name: String?, reveal: Float, pop: Float, enter: Float, exit: Float) {
    Box(
        Modifier.fillMaxWidth().height(HexSize).graphicsLayer {
            translationX = size.width * 0.5f * (1f - enter + exit)
            alpha = enter
        },
    ) {
        Plate(Modifier.align(Alignment.CenterStart).padding(start = BannerMargin, end = PlateHexSide).fillMaxWidth(), leaning = false, tint = if (name != null) BattleColors.Theirs else null) {
            Box(Modifier.padding(start = 28.dp, end = PlateOverlap + TextGap).fillMaxWidth()) {
                // Le texte d'attente s'efface avant que le pseudo n'apparaisse : jamais les deux ensemble
                SearchingText(Modifier.align(Alignment.CenterEnd).graphicsLayer { alpha = (1f - 2f * reveal).coerceAtLeast(0f) })
                if (name != null) {
                    Column(
                        Modifier.align(Alignment.CenterEnd).graphicsLayer {
                            alpha = (2f * reveal - 1f).coerceIn(0f, 1f)
                            translationX = 24.dp.toPx() * (1f - reveal)
                        },
                        horizontalAlignment = Alignment.End,
                    ) {
                        Tag(stringResource(R.string.matchmaking_opponent), BattleColors.Theirs)
                        PlayerName(name, TextAlign.End)
                    }
                }
            }
        }
        // L'hexagone ne change jamais de taille ni de place : il grossit sur place, sans rien décaler
        Hex(
            name?.firstOrNull()?.uppercase() ?: "?", if (name != null) BattleColors.Theirs else Color(0xFF8A8D99),
            Modifier.align(Alignment.CenterEnd).padding(end = HexMargin).graphicsLayer { val s = 0.82f + 0.18f * pop; scaleX = s; scaleY = s },
            mystery = name == null,
        )
    }
}

/** « Recherche d'un adversaire » dont les trois points s'allument l'un après l'autre. */
@Composable
private fun SearchingText(modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "points").animateFloat(
        0f, 4f, infiniteRepeatable(tween(DOTS_MS, easing = LinearEasing), RepeatMode.Restart), label = "phase",
    )
    Text(
        buildAnnotatedString {
            append(stringResource(R.string.matchmaking_searching).uppercase())
            repeat(3) { i -> withStyle(SpanStyle(color = BattleColors.Gold.copy(alpha = if (phase > i + 0.5f) 1f else 0.2f))) { append(".") } }
        },
        modifier, color = BattleColors.OnDark, fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        textAlign = TextAlign.End,
    )
}

/** « VS » dans un cercle, traversé d'une diagonale ; il bat une fois à l'arrivée de l'adversaire. */
@Composable
private fun VsMark(found: Boolean, reveal: Float, enter: Float) {
    Box(Modifier.fillMaxWidth().height(VsSize + 28.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = enter }) {
            val line = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent))
            drawLine(line, Offset(0f, size.height * 0.78f), Offset(size.width, size.height * 0.22f), strokeWidth = 2.dp.toPx())
        }
        Box(
            Modifier.size(VsSize).graphicsLayer {
                val beat = 1f + 0.22f * 4f * reveal * (1f - reveal)
                scaleX = beat; scaleY = beat
                alpha = enter
            }.background(Color(0xFF05060B), CircleShape)
                .border(3.dp, if (found) BattleColors.Gold else Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("VS", style = TextStyle(brush = MythTitleBrush, fontSize = 32.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic))
        }
    }
}

/** Bandeau oblique « verre » : dégradé sombre, liseré clair ; [tint] (adversaire trouvé) y ajoute une lueur de sa couleur. */
@Composable
private fun Plate(modifier: Modifier, leaning: Boolean, tint: Color? = null, content: @Composable () -> Unit) {
    val shape = SlantedShape(slantPx = 46f, leaning = leaning)
    val glow by animateFloatAsState(if (tint != null) 1f else 0f, tween(REVEAL_MS), label = "lueur")
    // La lueur part du côté de l'hexagone : à gauche pour moi, à droite pour l'adversaire
    val glowColors = listOf((tint ?: Color.Transparent).copy(alpha = 0.45f * glow), Color.Transparent)
    Box(
        modifier.height(PlateHeight)
            .background(Brush.horizontalGradient(listOf(Color(0xE61C2030), Color(0xE60B0D16))), shape)
            .background(Brush.horizontalGradient(glowColors.let { if (leaning) it else it.reversed() }), shape)
            .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.12f))), shape),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

@Composable
private fun Tag(text: String, color: Color) =
    Text(text.uppercase(), color = color, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)

@Composable
private fun PlayerName(name: String, align: TextAlign) = Text(
    name.uppercase(), color = BattleColors.OnDark, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black,
    fontStyle = FontStyle.Italic, textAlign = align, maxLines = 1, overflow = TextOverflow.Ellipsis,
)

/** Hexagone à la couleur du camp ; [mystery] : emplacement vide, plus pâle, qui respire. */
@Composable
private fun Hex(letter: String, tint: Color, modifier: Modifier = Modifier, mystery: Boolean = false) {
    val breath by rememberInfiniteTransition(label = "respiration").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "souffle",
    )
    Box(
        modifier.size(HexSize).drawBehind {
            val path = hexagonPath(size.width, size.height)
            drawPath(path, Brush.verticalGradient(listOf(tint.copy(alpha = if (mystery) 0.30f else 0.75f), Color(0xFF0B0D16))))
            drawPath(
                path, Brush.verticalGradient(listOf(Color.White, tint)), style = Stroke(3.dp.toPx(), join = StrokeJoin.Round),
                alpha = if (mystery) 0.55f * breath + 0.2f else 1f,
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter, color = Color.White.copy(alpha = if (mystery) 0.45f * breath + 0.15f else 1f), fontSize = 44.sp,
            fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        )
    }
}

// --- Aperçus ----------------------------------------------------------------------------------

/** Recherche en cours, sans animation. */
@Preview(widthDp = 360, heightDp = 740, name = "Versus : recherche")
@Composable
private fun VersusSearchingPreview() = ProvideMotionEnabled(false) { VersusScreen("LucaLulu09", null, onCancel = {}) }

/** Adversaire connu (contre l'IA ou un ami), image finale. */
@Preview(widthDp = 360, heightDp = 740, name = "Versus : image finale")
@Composable
private fun VersusStillPreview() = ProvideMotionEnabled(false) { VersusScreen("LucaLulu09", "IA niveau 5", onFinished = {}) }

/**
 * La recherche en boucle : arrivée, recherche (2,8 s), adversaire trouvé (3,2 s), puis on recommence. À lancer en mode interactif
 * de l'aperçu (ou « Run Preview » sur un téléphone).
 */
@Preview(widthDp = 360, heightDp = 740, name = "Versus : recherche d'adversaire en boucle")
@Composable
private fun VersusSearchLoopPreview() {
    var cycle by remember { mutableIntStateOf(0) }
    var opponent by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(cycle) {
        opponent = null
        delay(2800)
        opponent = "MaskeDtds"
        delay(3200)
        cycle++
    }
    key(cycle) { VersusScreen("LucaLulu09", opponent, onCancel = { cycle++ }) }
}

/** Le « Versus » d'une partie contre l'IA ou un ami (adversaire connu d'avance), rejoué en boucle avec le fondu du hub. */
@Preview(widthDp = 360, heightDp = 740, name = "Versus : IA ou ami, en boucle")
@Composable
private fun VersusLoopPreview() {
    var run by remember { mutableIntStateOf(0) }
    Crossfade(run, animationSpec = tween(VERSUS_FADE_MS), label = "boucle") { current ->
        VersusScreen("LucaLulu09", "IA niveau 5", onFinished = { if (current == run) run++ })
    }
}
