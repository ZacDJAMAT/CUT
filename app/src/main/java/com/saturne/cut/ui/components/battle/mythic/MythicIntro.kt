package com.saturne.cut.ui.components.battle.mythic

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.PosterImage
import com.saturne.cut.ui.components.battle.card.tmdbSize
import com.saturne.cut.ui.components.battle.rememberEffectTime
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.CutCardBack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * « La Projection » : présentation d'une carte mythique à sa première apparition sur le plateau. La salle s'éteint, la carte quitte son siège et grandit
 * au centre en tournant sur elle-même, un projecteur s'allume sur elle, puis le titre de son mythe et son effet s'écrivent. L'écran reste jusqu'au toucher
 * (possible après [MYTHIC_INTRO_HOLD_MS] d'affichage complet), puis la carte retourne à son siège, qui s'illumine.
 * Les valeurs animées sont lues en phase de rendu seulement : aucune recomposition par image.
 */

/** Ce que la présentation affiche : la carte (telle qu'elle est sur son siège), le titre de son mythe, son effet et son camp. */
@Immutable
data class MythicIntroUi(val card: CardFaceUi, val mythTitle: String, val effect: String, val mine: Boolean)

/** Durée de l'apparition. */
const val MYTHIC_INTRO_ENTRY_MS = 1200

/** Affichage complet minimal, après l'apparition, avant que le toucher soit accepté. */
const val MYTHIC_INTRO_HOLD_MS = 1000L

/** Durée du retour au siège, éclat compris. */
const val MYTHIC_INTRO_EXIT_MS = 650

// Instants de l'apparition (ms)
private const val DIM_MS = 350f
private const val LIFT_MS = 180f
private const val FLIGHT_START_MS = 130f
private const val FLIGHT_END_MS = 760f
private const val IMPACT_MS = 750f
private const val FLASH_LEN_MS = 280f
private const val BURST_LEN_MS = 450f
private const val SWEEP_START_MS = 790f
private const val SWEEP_LEN_MS = 410f
private const val TITLE_START_MS = 790f
private const val TITLE_LEN_MS = 300f
private const val DIVIDER_START_MS = 860f
private const val DIVIDER_LEN_MS = 260f
private const val EFFECT_START_MS = 930f
private const val EFFECT_LEN_MS = 270f

// Instants du retour (ms)
private const val EXIT_TEXT_MS = 180f
private const val EXIT_FLIGHT_START_MS = 50f
private const val EXIT_FLIGHT_END_MS = 470f
private const val EXIT_GLOW_START_MS = 440f

/** Durée du fondu quand les animations sont réduites. */
private const val REDUCED_FADE_MS = 200
/** Après l'apparition, le reflet repasse sur la carte à ce rythme (secondes). */
private const val SWEEP_PERIOD_S = 3.8f
private const val SWEEP_PASS_S = 1.1f

/** Part maximale de la largeur et de la hauteur d'écran prise par la carte. */
private const val CARD_WIDTH_FRACTION = 0.64f
private const val CARD_HEIGHT_FRACTION = 0.43f
private const val POSTER_RATIO = 1.5f
private val CardCorner = 16.dp

private val Backdrop = Color(0xFF060307)
private val LightWarm = Color(0xFFFFF0D6)
private val GoldPale = Color(0xFFFFF3D0)
private val GoldDeep = Color(0xFFC8892F)
private val AtkText = Color(0xFFFFB45E)
private val PvText = Color(0xFF5DF298)
internal val MythTitleBrush = Brush.verticalGradient(listOf(GoldPale, BattleColors.Gold, GoldDeep))
private val StatPattern = Regex("""([+−-]?\d+\s)?\b(ATK|PV)\b""")

/**
 * Siège de la carte présentée : la carte du plateau marquée [CardFaceUi.onStage] y annonce sa place (repère de la fenêtre), d'où la présentation la
 * fait partir et où elle la ramène. [coordinates] permet de relire la place au retour (la salle a pu changer de taille entre-temps).
 */
internal class StageSeat {
    var cardId: String? = null
        private set
    var coordinates: LayoutCoordinates? = null
        private set
    var bounds by mutableStateOf<Rect?>(null)
        private set

    fun report(id: String, layout: LayoutCoordinates) {
        cardId = id
        coordinates = layout
        bounds = layout.boundsInRoot()
    }

    fun boundsOf(id: String): Rect? = bounds?.takeIf { cardId == id }

    fun refresh(id: String) {
        val layout = coordinates ?: return
        if (cardId == id && layout.isAttached) bounds = layout.boundsInRoot()
    }
}

internal val LocalStageSeat = staticCompositionLocalOf<StageSeat?> { null }

/** Effet d'une capacité, valeurs et noms de stats mis en couleur (le mot reste écrit : la couleur n'est jamais seule). */
internal fun mythicEffectText(effect: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (match in StatPattern.findAll(effect)) {
        append(effect.substring(last, match.range.first))
        withStyle(SpanStyle(color = if (match.groupValues[2] == "ATK") AtkText else PvText, fontWeight = FontWeight.Black)) { append(match.value) }
        last = match.range.last + 1
    }
    append(effect.substring(last))
}

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun easeOut(x: Float): Float = 1f - (1f - x.coerceIn(0f, 1f)).pow(3)

private fun easeInOut(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
}

private fun phase(now: Float, start: Float, length: Float): Float = ((now - start) / length).coerceIn(0f, 1f)

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Les horloges de la présentation : [entry] et [exit] en millisecondes, [time] en secondes (flottement et lumière, figé sans animation).
 * Toutes les grandeurs dérivées sont calculées ici et lues dans les phases de rendu.
 */
internal class IntroClock(val entry: () -> Float, val exit: () -> Float, val time: State<Float>, val motion: Boolean) {
    /** 0 : la carte est sur son siège ; 1 : elle est au centre, en grand. */
    fun flight(): Float = when {
        !motion -> 1f
        exit() > 0f -> 1f - easeInOut(phase(exit(), EXIT_FLIGHT_START_MS, EXIT_FLIGHT_END_MS - EXIT_FLIGHT_START_MS))
        else -> easeInOut(phase(entry(), FLIGHT_START_MS, FLIGHT_END_MS - FLIGHT_START_MS))
    }

    fun dim(): Float = smooth(entry() / DIM_MS) * (1f - smooth(phase(exit(), 120f, 380f)))

    fun textOut(): Float = 1f - smooth(exit() / EXIT_TEXT_MS)

    /** Le projecteur s'allume à l'impact en grésillant, comme une vraie lampe. */
    fun beam(): Float {
        if (!motion) return 1f
        val now = entry()
        if (now < IMPACT_MS - 60f) return 0f
        val ramp = easeOut(phase(now, IMPACT_MS - 60f, 260f))
        val flicker = if (now in 800f..835f || now in 880f..900f) 0.35f else 1f
        val breath = 0.95f + 0.05f * sin(time.value * 2.3f) + 0.025f * sin(time.value * 11f)
        return ramp * flicker * breath * (1f - smooth(exit() / 240f))
    }

    /** Poids du flottement : nul pendant le vol, complet une fois la carte posée. */
    fun idle(): Float = if (!motion) 0f else smooth(phase(entry(), IMPACT_MS, 450f)) * (1f - smooth(exit() / 150f))
}

/**
 * Présentation plein écran de [intro]. [onDone] est appelé une fois la carte revenue sur son siège, après un toucher.
 * [frozenProgress] (aperçus) fige l'apparition à cet instant (0 à 1).
 */
@Composable
internal fun MythicIntroOverlay(
    intro: MythicIntroUi,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    frozenProgress: Float? = null,
    /** Non nul (match en ligne) : la présentation se referme seule après ce délai, l'adversaire n'attend pas un toucher. */
    autoDismissMillis: Long? = null,
) {
    val motion = rememberMotionEnabled() && frozenProgress == null
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val seat = LocalStageSeat.current
    val entry = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    val fade = remember { Animatable(if (frozenProgress != null) 1f else 0f) }
    var ready by remember { mutableStateOf(frozenProgress != null && frozenProgress >= 1f) }
    var leaving by remember { mutableStateOf(false) }
    val restTime = remember { mutableFloatStateOf(2f) }
    val time = if (motion) rememberEffectTime() else restTime
    val clock = remember(motion, frozenProgress, time) {
        val frozen = frozenProgress?.let { it * MYTHIC_INTRO_ENTRY_MS } ?: if (motion) null else MYTHIC_INTRO_ENTRY_MS.toFloat()
        IntroClock(entry = { frozen ?: entry.value }, exit = { exit.value }, time = time, motion = motion || frozenProgress != null)
    }
    val accent = if (intro.mine) BattleColors.Mine else BattleColors.Theirs

    LaunchedEffect(Unit) {
        if (frozenProgress != null) return@LaunchedEffect
        if (motion) {
            launch { fade.snapTo(1f) }
            launch {
                delay(IMPACT_MS.toLong().milliseconds)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            entry.animateTo(MYTHIC_INTRO_ENTRY_MS.toFloat(), tween(MYTHIC_INTRO_ENTRY_MS, easing = LinearEasing))
        } else {
            fade.animateTo(1f, tween(REDUCED_FADE_MS))
        }
        delay(MYTHIC_INTRO_HOLD_MS.milliseconds)
        ready = true
    }

    fun dismiss() {
        if (!ready || leaving) return
        leaving = true
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            if (motion) {
                seat?.refresh(intro.card.id)
                launch {
                    delay(EXIT_GLOW_START_MS.toLong().milliseconds)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                exit.animateTo(MYTHIC_INTRO_EXIT_MS.toFloat(), tween(MYTHIC_INTRO_EXIT_MS, easing = LinearEasing))
            } else {
                fade.animateTo(0f, tween(REDUCED_FADE_MS))
            }
            onDone()
        }
    }

    // Place de la présentation dans la fenêtre, et centre de l'emplacement de la grande carte : lus en phase de rendu
    var origin by remember { mutableStateOf(Offset.Zero) }
    var slot by remember { mutableStateOf(Rect.Zero) }
    val description = remember(intro) {
        "${if (intro.mine) "Votre carte mythique" else "Carte mythique adverse"} : ${intro.card.title}. ${intro.mythTitle}. ${intro.effect}"
    }
    val currentDismiss = rememberUpdatedState(::dismiss)
    if (autoDismissMillis != null && frozenProgress == null) {
        LaunchedEffect(ready) {
            if (!ready) return@LaunchedEffect
            delay(autoDismissMillis.milliseconds)
            currentDismiss.value()
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = fade.value }
            .pointerInput(Unit) { detectTapGestures { currentDismiss.value() } }
            .semantics(mergeDescendants = true) {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
                onClick(label = "Continuer") { currentDismiss.value(); true }
            },
    ) {
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
        val cardWidth = min(maxWidth * CARD_WIDTH_FRACTION, maxHeight * (CARD_HEIGHT_FRACTION / fontScale / POSTER_RATIO))
        val cardHeight = cardWidth * POSTER_RATIO

        ProjectorBackdrop(clock, Modifier.fillMaxSize())
        ProjectorBeam(clock, accent, { slot.translate(-origin.x, -origin.y) }, Modifier.fillMaxSize())

        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.65f))
            Box(
                Modifier.size(cardWidth, cardHeight).zIndex(1f).onGloballyPositioned { slot = Rect(it.positionInRoot(), it.size.toSize()) },
                contentAlignment = Alignment.Center,
            ) {
                // Éclat, onde et étincelles à l'arrivée au centre : derrière la carte
                Box(Modifier.fillMaxSize().drawBehind { drawImpactBurst(clock.entry(), clock.exit(), accent, CardCorner.toPx(), clock.motion) })
                FlyingCard(intro, clock, accent, cardWidth, cardHeight, seatBounds = { seat?.boundsOf(intro.card.id) }, slotBounds = { slot })
            }
            Spacer(Modifier.height(22.dp))
            MythTitle(intro.mythTitle, clock)
            AnimatedMythDivider(clock, accent, Modifier.padding(vertical = 10.dp).size(220.dp, 14.dp))
            val effect = remember(intro.effect) { mythicEffectText(intro.effect) }
            Text(
                effect,
                color = BattleColors.OnDark, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 340.dp).mythTextReveal(clock),
            )
            Spacer(Modifier.weight(1f))
            TapHint("TOUCHEZ POUR CONTINUER", visible = ready && !leaving, clock = clock)
            Spacer(Modifier.height(20.dp))
        }

        // Retour : le siège s'illumine au moment où la carte s'y repose
        Box(
            Modifier.fillMaxSize().drawBehind {
                val t = phase(clock.exit(), EXIT_GLOW_START_MS, MYTHIC_INTRO_EXIT_MS - EXIT_GLOW_START_MS)
                if (t <= 0f) return@drawBehind
                val target = seat?.boundsOf(intro.card.id) ?: return@drawBehind
                drawSeatGlow(target.translate(-origin.x, -origin.y), t, accent)
            },
        )
    }
}

/** La salle s'éteint : voile presque noir, un peu moins dense autour de la carte. */
@Composable
internal fun ProjectorBackdrop(clock: IntroClock, modifier: Modifier = Modifier) {
    Box(
        modifier.graphicsLayer { alpha = clock.dim() }.drawWithCache {
            val vignette = Brush.radialGradient(
                0f to Backdrop.copy(alpha = 0.93f), 0.45f to Backdrop.copy(alpha = 0.97f), 1f to Backdrop.copy(alpha = 0.99f),
                center = Offset(size.width / 2f, size.height * 0.34f), radius = size.height * 0.72f,
            )
            onDrawBehind { drawRect(vignette) }
        },
    )
}

private fun IntSize.toSize(): Size = Size(width.toFloat(), height.toFloat())

/**
 * La carte, de son siège au centre de l'écran. Trois faces se relaient pendant un tour complet : la carte du plateau (au départ), le dos mythique
 * (de dos, ce qui cache le changement de format) puis la grande affiche. Au retour, le même tour en sens inverse.
 */
@Composable
private fun FlyingCard(
    intro: MythicIntroUi,
    clock: IntroClock,
    accent: Color,
    width: Dp,
    height: Dp,
    seatBounds: () -> Rect?,
    slotBounds: () -> Rect,
) {
    /** Place, taille et inclinaison communes aux trois faces ; [baseWidthPx] : largeur à laquelle la face est composée. */
    fun GraphicsLayerScope.place(baseWidthPx: Float, face: Int) {
        val f = clock.flight()
        val angle = 360f * f
        val shown = when {
            angle < 90f -> 0
            angle < 270f -> 1
            else -> 2
        }
        val centre = slotBounds()
        val bigWidth = width.toPx()
        // Sans siège mesuré (aperçu figé, mesure absente) : la carte vient de son camp, en bas pour nous, en haut pour l'adversaire
        val from = seatBounds()
        val fromX = from?.center?.x ?: centre.center.x
        val fromY = from?.center?.y ?: (centre.center.y + (if (intro.mine) 1f else -1f) * height.toPx() * 0.9f)
        val fromWidth = from?.width ?: (bigWidth * 0.26f)
        val now = clock.entry()
        val leavingMs = clock.exit()
        // Soulèvement sur place avant le départ, dépassement à l'arrivée
        val lift = if (leavingMs > 0f) 0f else smooth(now / LIFT_MS) * (1f - f)
        val punch = if (clock.motion && leavingMs == 0f) sin(phase(now, 600f, 330f) * PI.toFloat()) * 0.075f else 0f
        val cardWidth = mix(fromWidth, bigWidth, f) * (1f + 0.22f * lift + punch)
        val arc = sin(f * PI.toFloat())
        val idle = clock.idle()
        val t = clock.time.value
        translationX = (fromX - centre.center.x) * (1f - f) + arc * (if (fromX < centre.center.x) -1f else 1f) * 26.dp.toPx()
        translationY = (fromY - centre.center.y) * (1f - f) - arc * 34.dp.toPx() - lift * 8.dp.toPx() + sin(t * 1.15f) * 3.5.dp.toPx() * idle
        scaleX = cardWidth / baseWidthPx
        scaleY = scaleX
        // Chaque face tourne depuis sa propre orientation : aucune n'apparaît en miroir
        rotationY = when (face) {
            0 -> angle
            1 -> angle - 180f
            else -> angle - 360f
        } + sin(t * 0.85f) * 5.5f * idle
        rotationX = -arc * 12f + cos(t * 0.65f) * 3f * idle
        rotationZ = arc * (if (intro.mine) -7f else 7f)
        cameraDistance = 18f * density
        alpha = if (shown == face) 1f else 0f
    }

    val density = LocalDensity.current
    val widthPx = with(density) { width.toPx() }
    val boardWidthPx = with(density) { CardSize.BOARD.widthDp.dp.toPx() }
    val boardFace = remember(intro.card) {
        intro.card.copy(onStage = false, igniting = false, spotlight = false, powerActive = false, boostAtk = 0, boostPv = 0, hitAmount = 0)
    }
    Box(
        Modifier.requiredSize(CardSize.BOARD.widthDp.dp, CardSize.BOARD.heightDp.dp).graphicsLayer { place(boardWidthPx, 0) },
    ) { BattleCard(boardFace, CardSize.BOARD) }
    Box(Modifier.requiredSize(width, height).graphicsLayer { place(widthPx, 1) }) {
        CutCardBack(CardRarity.MYTHIC, Modifier.fillMaxSize(), sized = false)
    }
    Box(Modifier.requiredSize(width, height).graphicsLayer { place(widthPx, 2) }) { ShowcaseCard(intro, clock, accent, width, height) }
}

/** La grande carte : affiche, monture métal or et rubis, halo à la couleur du camp, reflet holographique et éclair de l'arrivée. */
@Composable
private fun ShowcaseCard(intro: MythicIntroUi, clock: IntroClock, accent: Color, width: Dp, height: Dp) {
    val shape = remember { RoundedCornerShape(CardCorner) }
    Box(
        Modifier.fillMaxSize().drawWithCache {
            // Halo : des contours de plus en plus larges et légers, sans flou coûteux
            val corner = CardCorner.toPx()
            val step = 3.dp.toPx()
            onDrawBehind {
                for (i in 1..7) {
                    val out = step * i
                    drawRoundRect(
                        color = accent, topLeft = Offset(-out + step / 2f, -out + step / 2f),
                        size = Size(size.width + 2f * out - step, size.height + 2f * out - step),
                        cornerRadius = CornerRadius(corner + out), style = Stroke(step), alpha = 0.26f * (1f - i / 8f).pow(2),
                    )
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize().clip(shape).background(BattleColors.CinemaPetrol)) {
            PosterImage(
                posterPath = intro.card.posterPath, title = intro.card.title, rarity = intro.card.rarity, kind = intro.card.kind,
                displayWidth = width, displayHeight = height, tmdbSize = TmdbImageSize.W342, modifier = Modifier.fillMaxSize(),
            )
            // Affiche en haute définition par-dessus celle du plateau, déjà en cache : jamais d'image vide
            val url = remember(intro.card.posterPath) { TmdbNetworkClient.buildPosterUrl(intro.card.posterPath, TmdbImageSize.W780) }
            if (url != null && !LocalInspectionMode.current) {
                val context = LocalContext.current
                val request = remember(url) { ImageRequest.Builder(context).data(url).crossfade(true).build() }
                AsyncImage(
                    model = request, imageLoader = context.imageLoader, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            }
            FoilSweep(clock, Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val t = phase(clock.entry(), IMPACT_MS - 20f, FLASH_LEN_MS)
                    if (clock.motion && t > 0f && t < 1f) drawRect(LightWarm, alpha = (1f - t).pow(2) * 0.85f, blendMode = BlendMode.Plus)
                },
            )
        }
        Box(
            Modifier.fillMaxSize().drawWithCache {
                val outer = 3.5.dp.toPx()
                val corner = CardCorner.toPx()
                val metal = Brush.linearGradient(
                    0f to GoldPale, 0.18f to BattleColors.Gold, 0.38f to BattleColors.MythicDeep, 0.55f to BattleColors.Mythic,
                    0.74f to GoldDeep, 0.9f to GoldPale, 1f to GoldDeep,
                    start = Offset.Zero, end = Offset(size.width, size.height),
                )
                val inner = outer + 3.dp.toPx()
                onDrawBehind {
                    drawRoundRect(
                        metal, topLeft = Offset(outer / 2f, outer / 2f), size = Size(size.width - outer, size.height - outer),
                        cornerRadius = CornerRadius(corner - outer / 2f), style = Stroke(outer),
                    )
                    // Filet sombre puis filet d'or fin : la monture a de l'épaisseur
                    drawRoundRect(
                        Color.Black, topLeft = Offset(outer + 1f, outer + 1f), size = Size(size.width - 2f * (outer + 1f), size.height - 2f * (outer + 1f)),
                        cornerRadius = CornerRadius(corner - outer), style = Stroke(1.5.dp.toPx()), alpha = 0.65f,
                    )
                    drawRoundRect(
                        GoldPale, topLeft = Offset(inner, inner), size = Size(size.width - 2f * inner, size.height - 2f * inner),
                        cornerRadius = CornerRadius(corner - inner), style = Stroke(0.8.dp.toPx()), alpha = 0.55f,
                    )
                }
            },
        )
    }
}

/** Position de la bande de lumière sur la carte, de −0,4 à 1,4 : un passage à l'arrivée, puis un de temps en temps. */
private fun sweepAt(clock: IntroClock, rest: Float): Float {
    val now = clock.entry()
    if (!clock.motion) return -0.4f
    if (now < MYTHIC_INTRO_ENTRY_MS) return -0.4f + 1.8f * easeOut(phase(now, SWEEP_START_MS, SWEEP_LEN_MS))
    val since = (clock.time.value - rest + 1000f) % SWEEP_PERIOD_S
    return -0.4f + 1.8f * smooth((since - (SWEEP_PERIOD_S - SWEEP_PASS_S)) / SWEEP_PASS_S)
}

@Composable
private fun FoilSweep(clock: IntroClock, modifier: Modifier) {
    val shader = remember { createMythicShader(FOIL_SWEEP_AGSL) }
    val brush = remember(shader) { createMythicBrush(shader) }
    val rest = remember { clock.time.value }
    Box(
        modifier.drawWithCache {
            val fallback = Brush.linearGradient(listOf(Color.Transparent, LightWarm.copy(alpha = 0.34f), Color.Transparent), Offset.Zero, Offset(size.width * 0.5f, size.height * 0.28f))
            onDrawBehind {
                val sweep = sweepAt(clock, rest)
                if (Build.VERSION.SDK_INT >= 33 && shader != null && brush != null) {
                    shader.setFloatUniform("size", size.width, size.height)
                    shader.setFloatUniform("sweep", sweep)
                    shader.setFloatUniform("tilt", clock.time.value * 0.07f)
                    shader.setFloatUniform("strength", 1f)
                    drawRect(brush, blendMode = BlendMode.Plus)
                } else if (sweep > -0.35f && sweep < 1.35f) {
                    val shift = (sweep - 0.25f) * size.width * 1.5f
                    drawContext.transform.translate(shift, 0f)
                    drawRect(fallback, topLeft = Offset(-shift, 0f), blendMode = BlendMode.Plus)
                    drawContext.transform.translate(-shift, 0f)
                }
            }
        },
    )
}

/** Le faisceau du projecteur, qui tombe du haut de l'écran sur l'emplacement [target] de la grande carte. */
@Composable
internal fun ProjectorBeam(clock: IntroClock, accent: Color, target: () -> Rect, modifier: Modifier) {
    val shader = remember { createMythicShader(PROJECTOR_BEAM_AGSL) }
    val brush = remember(shader) { createMythicBrush(shader) }
    val cone = remember { Path() }
    Box(
        modifier.drawWithCache {
            val fallback = Brush.verticalGradient(listOf(LightWarm.copy(alpha = 0.30f), LightWarm.copy(alpha = 0.04f)), 0f, size.height * 0.75f)
            onDrawBehind {
                val strength = clock.beam()
                val card = target()
                if (strength <= 0f || card.width <= 0f) return@onDrawBehind
                val lampX = size.width / 2f
                val lampY = -size.height * 0.05f
                val half = card.width / 2f
                if (Build.VERSION.SDK_INT >= 33 && shader != null && brush != null) {
                    shader.setFloatUniform("lamp", lampX, lampY)
                    shader.setFloatUniform("target", card.center.x, card.center.y)
                    shader.setFloatUniform("halfW", half)
                    shader.setFloatUniform("time", clock.time.value)
                    shader.setFloatUniform("strength", strength.coerceIn(0f, 1f))
                    shader.setFloatUniform("dp", density)
                    shader.setFloatUniform("tint", accent.red, accent.green, accent.blue)
                    drawRect(brush, blendMode = BlendMode.Plus)
                } else {
                    cone.rewind()
                    cone.moveTo(lampX - half * 0.12f, lampY)
                    cone.lineTo(lampX + half * 0.12f, lampY)
                    cone.lineTo(card.center.x + half * 1.5f, card.bottom)
                    cone.lineTo(card.center.x - half * 1.5f, card.bottom)
                    cone.close()
                    drawPath(cone, fallback, alpha = strength.coerceIn(0f, 1f), blendMode = BlendMode.Plus)
                    drawFallbackDust(card, lampY, clock.time.value, strength)
                }
            }
        },
    )
}

private const val FALLBACK_DUST = 28

/** Repli sans shader : quelques grains de poussière qui montent dans le faisceau. */
private fun DrawScope.drawFallbackDust(card: Rect, top: Float, time: Float, strength: Float) {
    for (i in 0 until FALLBACK_DUST) {
        val seed = (i * 0.618034f) % 1f
        val rise = (seed * 7f + time * (0.02f + 0.025f * ((i % 5) / 5f))) % 1f
        val y = card.bottom - rise * (card.bottom - top)
        val reach = card.width * 0.65f * (1f - rise * 0.8f)
        val x = card.center.x + sin(i * 12.9f + time * 0.4f) * reach
        drawCircle(LightWarm, (0.7f + seed) * density, Offset(x, y), alpha = 0.5f * strength * sin(rise * PI.toFloat()), blendMode = BlendMode.Plus)
    }
}

private const val SPARK_COUNT = 34

/** Arrivée au centre : une onde à la forme de la carte et une gerbe d'étincelles qui retombent. Positions calculées, rien n'est alloué par grain. */
private fun DrawScope.drawImpactBurst(entry: Float, exit: Float, accent: Color, corner: Float, motion: Boolean) {
    val t = phase(entry, IMPACT_MS, BURST_LEN_MS)
    if (!motion || exit > 0f || t <= 0f || t >= 1f) return
    val grow = easeOut(t)
    val fade = 1f - t
    for (ring in 0..1) {
        val out = grow * (34f + 30f * ring) * density
        drawRoundRect(
            color = if (ring == 0) LightWarm else accent, topLeft = Offset(-out, -out), size = Size(size.width + 2f * out, size.height + 2f * out),
            cornerRadius = CornerRadius(corner + out), style = Stroke((3.5f - 1.5f * ring) * density * fade + 0.5f), alpha = fade * fade * 0.8f,
            blendMode = BlendMode.Plus,
        )
    }
    for (i in 0 until SPARK_COUNT) {
        val a = (i * 0.618034f) % 1f
        val b = (i * 0.754877f) % 1f
        val angle = i * (2f * PI.toFloat() / SPARK_COUNT) + a * 0.5f
        val dirX = cos(angle)
        val dirY = sin(angle)
        // Départ sur le bord de la carte, dans la direction du grain
        val edge = minOf(
            size.width / 2f / maxOf(kotlin.math.abs(dirX), 0.001f),
            size.height / 2f / maxOf(kotlin.math.abs(dirY), 0.001f),
        )
        val travel = edge + grow * (30f + 70f * b) * density
        val drop = t * t * 36f * density * (0.4f + a)
        val head = Offset(center.x + dirX * travel, center.y + dirY * travel + drop)
        val tail = (5f + 11f * b) * density * fade
        drawLine(
            color = if (i % 3 == 0) LightWarm else BattleColors.Gold, start = Offset(head.x - dirX * tail, head.y - dirY * tail), end = head,
            strokeWidth = (1f + 1.4f * a) * density * fade + 0.4f, alpha = fade, blendMode = BlendMode.Plus,
        )
    }
}

/** Le siège s'illumine : un voile bref puis un contour qui s'élargit en s'éteignant. */
private fun DrawScope.drawSeatGlow(seat: Rect, t: Float, accent: Color) {
    val fade = 1f - t
    val corner = 5.dp.toPx()
    drawRoundRect(LightWarm, seat.topLeft, seat.size, CornerRadius(corner), alpha = fade * fade * 0.55f, blendMode = BlendMode.Plus)
    for (ring in 0..1) {
        val out = easeOut(t) * (10f + 12f * ring) * density
        drawRoundRect(
            color = if (ring == 0) LightWarm else accent, topLeft = Offset(seat.left - out, seat.top - out),
            size = Size(seat.width + 2f * out, seat.height + 2f * out), cornerRadius = CornerRadius(corner + out),
            style = Stroke((3f - ring) * density * fade + 0.5f), alpha = fade,
        )
    }
}

/** Apparition d'un texte sous le titre du mythe : il monte en se dévoilant, et s'efface au départ. */
internal fun Modifier.mythTextReveal(clock: IntroClock): Modifier = graphicsLayer {
    val p = easeOut(phase(clock.entry(), EFFECT_START_MS, EFFECT_LEN_MS))
    alpha = p * clock.textOut()
    translationY = (1f - p) * 22.dp.toPx()
}

/** Titre du mythe, en lettres d'or : un trait de lumière le découvre de gauche à droite. */
@Composable
internal fun MythTitle(title: String, clock: IntroClock) {
    Text(
        title.uppercase(),
        style = TextStyle(
            brush = MythTitleBrush, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp, textAlign = TextAlign.Center,
        ),
        modifier = Modifier
            .graphicsLayer {
                val p = easeOut(phase(clock.entry(), TITLE_START_MS, TITLE_LEN_MS))
                alpha = clock.textOut()
                scaleX = 1.08f - 0.08f * p
                scaleY = scaleX
            }
            .drawWithContent {
                val p = easeOut(phase(clock.entry(), TITLE_START_MS, TITLE_LEN_MS))
                if (p >= 1f) {
                    drawContent()
                } else if (p > 0f) {
                    val edge = size.width * p
                    clipRect(right = edge) { this@drawWithContent.drawContent() }
                    drawRect(
                        LightWarm, topLeft = Offset(edge - 2.dp.toPx(), -4.dp.toPx()), size = Size(2.5.dp.toPx(), size.height + 8.dp.toPx()),
                        alpha = 1f - p * p, blendMode = BlendMode.Plus,
                    )
                }
            },
    )
}

/** Filet d'or qui s'ouvre depuis le centre, autour d'un losange à la couleur du camp. */
@Composable
internal fun AnimatedMythDivider(clock: IntroClock, accent: Color, modifier: Modifier) {
    Box(
        modifier.drawWithCache {
            val line = mythDividerBrush()
            onDrawBehind { drawMythDivider(line, accent, easeOut(phase(clock.entry(), DIVIDER_START_MS, DIVIDER_LEN_MS)), clock.textOut()) }
        },
    )
}

internal fun mythDividerBrush(): Brush = Brush.horizontalGradient(listOf(Color.Transparent, BattleColors.Gold, Color.Transparent))

/** Le filet et son losange, ouverts à la proportion [p] (1 : au repos). */
internal fun DrawScope.drawMythDivider(line: Brush, accent: Color, p: Float = 1f, alpha: Float = 1f) {
    if (p <= 0f) return
    val gap = 12.dp.toPx()
    val reach = (size.width / 2f - gap) * p
    val thickness = 1.5.dp.toPx()
    val y = center.y - thickness / 2f
    drawRect(line, Offset(center.x - gap - reach, y), Size(reach, thickness), alpha = alpha)
    drawRect(line, Offset(center.x + gap, y), Size(reach, thickness), alpha = alpha)
    val side = 8.dp.toPx() * p
    rotate(45f + (1f - p) * 180f) {
        drawRect(accent, Offset(center.x - side / 2f, center.y - side / 2f), Size(side, side), alpha = alpha)
        drawRect(GoldPale, Offset(center.x - side / 2f, center.y - side / 2f), Size(side, side), alpha = alpha, style = Stroke(1.dp.toPx()))
    }
}

/** Invitation à toucher, affichée seulement quand le toucher est accepté ; elle respire doucement. */
@Composable
internal fun TapHint(text: String, visible: Boolean, clock: IntroClock) {
    val shown by animateFloatAsState(if (visible) 1f else 0f, tween(if (clock.motion) 280 else 0), label = "tapHint")
    Text(
        text,
        color = BattleColors.CinemaSilver, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.5.sp, textAlign = TextAlign.Center,
        modifier = Modifier.width(300.dp).graphicsLayer {
            val pulse = if (clock.motion) 0.78f + 0.22f * sin(clock.time.value * 3.4f) else 1f
            alpha = shown * pulse
            translationY = (1f - shown) * 8.dp.toPx()
        },
    )
}
