package com.saturne.cut.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.data.repository.CardDetailsRepository
import com.saturne.cut.data.repository.localCardDetails
import com.saturne.cut.domain.model.CardDetails
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.battle.AnimatedMythDivider
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.IntroClock
import com.saturne.cut.ui.components.battle.MYTHIC_INTRO_ENTRY_MS
import com.saturne.cut.ui.components.battle.MythTitle
import com.saturne.cut.ui.components.battle.MythTitleBrush
import com.saturne.cut.ui.components.battle.ProjectorBackdrop
import com.saturne.cut.ui.components.battle.ProjectorBeam
import com.saturne.cut.ui.components.battle.mythTextReveal
import com.saturne.cut.ui.components.battle.rememberEffectTime
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardAuraOverlay
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.rememberGyroscopeParallax
import com.saturne.cut.ui.theme.toPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/*
 * Aperçu d'une carte, sous le projecteur de « La Projection » (voir MythicIntro.kt), en deux états :
 * 1. la carte en grand, que le doigt fait pivoter ;
 * 2. la fiche : la carte rétrécit jusqu'à la vignette de l'en-tête pendant que les informations montent.
 * On passe de l'un à l'autre en glissant vers le haut ou vers le bas ; la transition suit le doigt. Depuis la grande carte, un toucher bref
 * n'importe où ou un glissement vers le bas renvoie la carte à sa place. Une légendaire ou une mythique est posée
 * devant l'image de son œuvre, floutée, qui bouge avec le téléphone.
 * Les valeurs animées sont lues en phase de rendu seulement : aucune recomposition par image.
 */

/** Durée de la chronologie de la lumière et des textes (celle de la présentation du combat, jouée un peu plus vite). */
private const val ENTRY_DURATION_MS = 900

/** Durée de l'agrandissement de la carte, et de son retour. */
private const val ZOOM_IN_MS = 420
private const val ZOOM_OUT_MS = 320

/** Fin de la chronologie de départ de [IntroClock] (le voile est alors éteint). */
private const val EXIT_TIMELINE_MS = 500f

private const val REDUCED_FADE_MS = 200

/** Débord de la tranche quand la carte est tournée à fond. */
private val EdgeThickness = 3.dp

/** Part maximale de l'écran prise par la grande carte ; moins haute pour une mythique, qui a son texte dessous. */
private const val CARD_WIDTH_FRACTION = 0.8f
private const val CARD_HEIGHT_FRACTION = 0.74f
private const val MYTHIC_CARD_HEIGHT_FRACTION = 0.56f

/** Hauteur de la vignette dans l'en-tête de la fiche. */
private val ThumbHeight = 112.dp

/** Rotation de la carte au doigt : amplitude maximale, et degrés par pixel glissé. */
private const val MAX_TILT_DEGREES = 20f
private const val TILT_PER_DRAG_PX = 0.06f

/** Part de la hauteur d'écran à parcourir au doigt pour passer d'un état à l'autre. */
private const val SHEET_TRAVEL_FRACTION = 0.5f

/** Part du trajet à partir de laquelle un glissement lent change d'état. */
private const val SHEET_SNAP_FRACTION = 0.25f

/** Depuis la grande carte, part du trajet à tirer vers le bas pour quitter l'aperçu. */
private const val DISMISS_PULL_FRACTION = 0.15f

/** La carte tirée vers le bas suit le doigt avec un peu de retard. */
private const val PULL_FOLLOW = 0.6f

/** Au-delà de cette vitesse (px/s), un glissement choisit l'état, même court. */
private const val SHEET_FLING_VELOCITY = 600f

/** Carte sélectionnée pour l'aperçu en grand, avec sa position d'origine (coordonnées fenêtre). */
data class ZoomedCard(val card: CutCardModel, val origin: Rect, val originAlpha: Float = 1f)

/**
 * Rend l'élément cliquable et fournit ses bornes (coordonnées fenêtre) au clic,
 * pour que [CardZoomOverlay] puisse animer l'agrandissement depuis cette position.
 */
fun Modifier.clickableWithBounds(onClick: (Rect) -> Unit): Modifier = composed {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    this
        // Place entière, même quand la liste en rogne une partie : l'agrandissement part de la vraie taille de la carte
        .onGloballyPositioned { bounds = Rect(it.positionInWindow(), Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        .clickable { onClick(bounds) }
}

/** Ouvre l'aperçu en grand d'une carte ; fourni par [CardZoomHost]. */
val LocalCardZoom = staticCompositionLocalOf<(ZoomedCard) -> Unit> { {} }

/** Identifiant de la carte ouverte en grand, ou null : sa vignette se cache. */
val LocalZoomedCardId = compositionLocalOf<String?> { null }

/** Affiche l'aperçu demandé via [LocalCardZoom] par-dessus tout [content]. */
@Composable
fun CardZoomHost(content: @Composable () -> Unit) {
    var zoomed by remember { mutableStateOf<ZoomedCard?>(null) }
    val open = remember { { card: ZoomedCard -> zoomed = card } }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalCardZoom provides open, LocalZoomedCardId provides zoomed?.card?.id, content = content)
        zoomed?.let { current ->
            key(current) { CardZoomOverlay(zoomed = current, onDismiss = { zoomed = null }) }
        }
    }
}

/**
 * Où en est la fiche : 0, la carte est en grand ; 1, la fiche est ouverte. La valeur suit le doigt puis se cale sur l'un des deux états.
 */
@Stable
private class SheetState(private val scope: CoroutineScope, private val motion: Boolean) {
    var progress by mutableFloatStateOf(0f)
        private set

    /** État vers lequel la fiche va, ou où elle est. */
    var open by mutableStateOf(false)
        private set

    /** Distance au doigt, en pixels, entre les deux états. */
    var travel = 1f

    /** Depuis la grande carte, distance tirée vers le bas (pixels) : au-delà du seuil, [onPulledAway] ferme l'aperçu. */
    var pull by mutableFloatStateOf(0f)
        private set
    var onPulledAway: () -> Unit = {}

    private var animation: Job? = null

    /** Glissement vertical de [dy] pixels (négatif : vers le haut). */
    fun dragBy(dy: Float) {
        animation?.cancel()
        // Fiche fermée dès le début du geste : vers le bas, c'est la carte qu'on tire
        if (!open && progress == 0f && (dy > 0f || pull > 0f)) {
            val next = pull + dy
            pull = next.coerceAtLeast(0f)
            if (next < 0f) progress = (-next / travel).coerceAtMost(1f)
            return
        }
        progress = (progress - dy / travel).coerceIn(0f, 1f)
    }

    /** Doigt levé à la vitesse [velocityY] : un geste vif décide, sinon il faut avoir quitté l'état de départ d'au moins [SHEET_SNAP_FRACTION]. */
    fun settle(velocityY: Float) {
        if (!open && pull > 0f) {
            // La carte tirée garde sa place : elle repart de là vers sa vignette
            if (pull > travel * DISMISS_PULL_FRACTION || velocityY > SHEET_FLING_VELOCITY) onPulledAway() else releasePull()
            return
        }
        val opened = when {
            velocityY < -SHEET_FLING_VELOCITY -> true
            velocityY > SHEET_FLING_VELOCITY -> false
            else -> if (open) progress > 1f - SHEET_SNAP_FRACTION else progress > SHEET_SNAP_FRACTION
        }
        animateTo(opened)
    }

    private fun releasePull() {
        animation?.cancel()
        animation = scope.launch {
            animate(pull, 0f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f)) { value, _ -> pull = value }
        }
    }

    fun animateTo(opened: Boolean) {
        open = opened
        val target = if (opened) 1f else 0f
        animation?.cancel()
        if (!motion) {
            progress = target
            return
        }
        animation = scope.launch {
            animate(progress, target, animationSpec = spring(dampingRatio = 0.86f, stiffness = 220f)) { value, _ ->
                progress = value.coerceIn(0f, 1f)
            }
        }
    }
}

/**
 * Partage les glissements entre la fiche et son défilement : vers le haut, elle finit d'abord de s'ouvrir ; vers le bas, un geste commencé tout
 * en haut du texte la referme.
 */
private fun sheetScrollConnection(sheet: SheetState, scroll: ScrollState) = object : NestedScrollConnection {
    private var startedAtTop: Boolean? = null

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (startedAtTop == null) startedAtTop = scroll.value == 0
        if (sheet.progress >= 1f) return Offset.Zero
        sheet.dragBy(available.y)
        return Offset(0f, available.y)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f || startedAtTop != true) return Offset.Zero
        sheet.dragBy(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        startedAtTop = null
        if (sheet.progress >= 1f) return Velocity.Zero
        sheet.settle(available.y)
        return available
    }
}

/**
 * Aperçu plein écran d'une carte. Glisser vers le haut ouvre la fiche ; depuis la grande carte, un toucher bref, un glissement vers le bas ou
 * « retour » ferme.
 */
@Composable
fun CardZoomOverlay(
    zoomed: ZoomedCard,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = zoomed.card
    val motion = rememberSystemMotionEnabled()
    val scope = rememberCoroutineScope()
    val entry = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    /** 0 : la carte est à sa place d'origine ; 1 : dans l'aperçu. */
    val zoom = remember { Animatable(if (motion) 0f else 1f) }
    // Opaque dès la première image quand la carte s'anime : elle prend la suite de sa vignette sans trou
    val fade = remember { Animatable(if (motion) 1f else 0f) }
    var closing by remember { mutableStateOf(false) }
    val tilt = remember { Animatable(0f) }
    val sheet = remember(motion) { SheetState(scope, motion) }
    val scroll = rememberScrollState()
    val restTime = remember { mutableFloatStateOf(2f) }
    val time = if (motion) rememberEffectTime() else restTime
    val clock = remember(motion, time) {
        IntroClock(entry = { if (motion) entry.value else MYTHIC_INTRO_ENTRY_MS.toFloat() }, exit = { exit.value }, time = time, motion = motion)
    }
    val accent = remember(card.rarity) { card.rarity.toPalette().background }
    val mythTitle = card.mythRecord?.takeIf { card.rarity == CardRarity.MYTHIC && it.isNotBlank() }
    val loaded by produceState(initialValue = LoadedDetails(localCardDetails(card), loading = true), card) {
        val remote = CardDetailsRepository.load(card)
        value = LoadedDetails(remote ?: value.details, loading = false, unavailable = remote == null)
    }

    LaunchedEffect(Unit) {
        if (motion) {
            launch { zoom.animateTo(1f, tween(ZOOM_IN_MS, easing = FastOutSlowInEasing)) }
            entry.animateTo(MYTHIC_INTRO_ENTRY_MS.toFloat(), tween(ENTRY_DURATION_MS, easing = LinearEasing))
        } else {
            fade.animateTo(1f, tween(REDUCED_FADE_MS))
        }
    }
    // Revenue à la grande carte, la fiche repartira du début
    LaunchedEffect(sheet.open) { if (!sheet.open) scroll.animateScrollTo(0) }

    fun settleTilt() {
        scope.launch { tilt.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 150f)) }
    }

    fun close() {
        if (closing) return
        closing = true
        settleTilt()
        sheet.animateTo(false)
        scope.launch {
            if (motion) {
                entry.stop()
                coroutineScope {
                    launch { exit.animateTo(EXIT_TIMELINE_MS, tween(ZOOM_OUT_MS, easing = LinearEasing)) }
                    launch { zoom.animateTo(0f, tween(ZOOM_OUT_MS, easing = FastOutSlowInEasing)) }
                }
            } else {
                fade.animateTo(0f, tween(REDUCED_FADE_MS))
            }
            onDismiss()
        }
    }

    /** « Retour » : de la fiche à la carte, puis de la carte à sa place. */
    fun back() {
        if (sheet.open) sheet.animateTo(false) else close()
    }

    BackHandler(onBack = ::back)
    sheet.onPulledAway = ::close

    // Place de l'aperçu dans la fenêtre, emplacements de la grande carte et de la vignette : lus en phase de rendu
    var containerOrigin by remember { mutableStateOf(Offset.Zero) }
    var bigSlot by remember { mutableStateOf(Rect.Zero) }
    var thumbSlot by remember { mutableStateOf(Rect.Zero) }
    val currentClose = rememberUpdatedState(::close)
    val sheetShown by remember(sheet) { derivedStateOf { sheet.progress > 0.5f } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { containerOrigin = it.positionInWindow() }
            .graphicsLayer { alpha = fade.value }
            // Depuis la grande carte, un toucher bref n'importe où ferme ; un appui maintenu ne fait rien. Pendant la lecture de la fiche, non plus.
            .pointerInput(sheet) {
                detectTapGestures(
                    // Déclaré pour qu'un appui maintenu ne soit pas compté comme un toucher au relâchement
                    onLongPress = {},
                    onTap = { if (!sheet.open) currentClose.value() },
                )
            }
            // Un geste est soit horizontal (la carte pivote), soit vertical (la fiche monte ou descend)
            .pointerInput(sheet) {
                var vertical: Boolean? = null
                val velocity = VelocityTracker()
                fun release(velocityY: Float) {
                    if (vertical == true) sheet.settle(velocityY)
                    settleTilt()
                }
                detectDragGestures(
                    onDragStart = {
                        vertical = null
                        velocity.resetTracking()
                    },
                    onDragEnd = { release(velocity.calculateVelocity().y) },
                    onDragCancel = { release(0f) },
                    onDrag = { change, drag ->
                        change.consume()
                        if (closing) return@detectDragGestures
                        velocity.addPosition(change.uptimeMillis, change.position)
                        val isVertical = vertical ?: (abs(drag.y) > abs(drag.x)).also { vertical = it }
                        if (isVertical) {
                            sheet.dragBy(drag.y)
                        } else if (!sheet.open) {
                            scope.launch { tilt.snapTo((tilt.value + drag.x * TILT_PER_DRAG_PX).coerceIn(-MAX_TILT_DEGREES, MAX_TILT_DEGREES)) }
                        }
                    },
                )
            },
    ) {
        sheet.travel = constraints.maxHeight * SHEET_TRAVEL_FRACTION
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
        val heightFraction = if (mythTitle != null) MYTHIC_CARD_HEIGHT_FRACTION / fontScale else CARD_HEIGHT_FRACTION
        val cardWidth = min(maxWidth * CARD_WIDTH_FRACTION, maxHeight * (heightFraction * CardDimensions.ASPECT_RATIO))
        val cardHeight = cardWidth / CardDimensions.ASPECT_RATIO

        ProjectorBackdrop(clock, Modifier.fillMaxSize())
        if (card.rarity == CardRarity.LEGENDARY || card.rarity == CardRarity.MYTHIC) {
            val url = TmdbNetworkClient.buildBackdropUrl(loaded.details.backdropPath)
            if (url != null) {
                LegendaryBackdrop(
                    backdropUrl = url,
                    modifier = Modifier.graphicsLayer { alpha = clock.dim() },
                    // Lissage nul quand les animations sont réduites : l'image reste immobile
                    parallax = rememberGyroscopeParallax(smoothing = if (motion) 0.08f else 0f),
                    tint = accent,
                    heatHaze = motion,
                )
                // Voile qui s'épaissit avec la fiche : elle reste lisible sur les images claires
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = clock.dim() * (0.15f + 0.55f * sheet.progress) }.background(Color.Black))
            }
        }
        // Le projecteur éclaire la grande carte et se tamise quand la fiche s'ouvre
        ProjectorBeam(
            clock, accent, { bigSlot.translate(-containerOrigin.x, -containerOrigin.y) },
            Modifier.fillMaxSize().graphicsLayer { alpha = 1f - 0.75f * sheet.progress },
        )

        // État 2 : la fiche, sous son en-tête
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            SheetHeader(
                card = card,
                headline = loaded.details.headline,
                reveal = { sheet.progress },
                onThumbPositioned = { thumbSlot = it },
                modifier = if (sheetShown) Modifier.clickable(onClickLabel = "Revoir la carte en grand") { sheet.animateTo(false) } else Modifier,
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                val visibleHeight = maxHeight
                val connection = remember(sheet, scroll) { sheetScrollConnection(sheet, scroll) }
                val hiddenOffset = constraints.maxHeight * 1.2f
                // La zone qui reçoit le doigt reste fixe, seul son contenu monte : sinon le geste se mesurerait par rapport à une cible mobile
                Box(Modifier.fillMaxSize().nestedScroll(connection).verticalScroll(scroll)) {
                    CardSheetContent(
                        details = loaded.details,
                        accent = accent,
                        mythTitle = mythTitle,
                        mythDescription = card.mythDescription,
                        notice = when {
                            loaded.loading -> "Chargement de la fiche…"
                            loaded.unavailable -> "Fiche complète indisponible : vérifiez la connexion."
                            else -> null
                        },
                        minHeight = visibleHeight,
                        reveal = { sheet.progress },
                        modifier = Modifier.graphicsLayer {
                            translationY = (1f - sheet.progress) * hiddenOffset
                            alpha = clock.textOut()
                        },
                    )
                }
            }
        }

        // État 1 : la grande carte, le texte du mythe et l'invitation à ouvrir la fiche. Dessiné en dernier : la carte survole la fiche.
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.6f))
            Box(
                Modifier.size(cardWidth, cardHeight).zIndex(1f).onGloballyPositioned {
                    bigSlot = Rect(it.positionInWindow(), Size(it.size.width.toFloat(), it.size.height.toFloat()))
                },
            ) {
                FlyingCollectionCard(
                    zoomed = zoomed, width = cardWidth, zoom = { zoom.value }, reveal = { sheet.progress },
                    bigSlot = { bigSlot }, thumbSlot = { thumbSlot }, tilt = { tilt.value }, pull = { sheet.pull * PULL_FOLLOW },
                )
            }
            if (mythTitle != null) {
                Column(
                    Modifier.padding(top = 20.dp).graphicsLayer {
                        alpha = (1f - sheet.progress * 3f).coerceIn(0f, 1f)
                        translationY = sheet.progress * 120.dp.toPx()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MythTitle(mythTitle, clock)
                    AnimatedMythDivider(clock, accent, Modifier.padding(vertical = 8.dp).size(220.dp, 14.dp))
                    card.mythDescription?.takeIf { it.isNotBlank() }?.let { myth ->
                        Text(
                            myth,
                            color = BattleColors.OnDark, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 340.dp).mythTextReveal(clock),
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            SheetHandle(clock, reveal = { sheet.progress }, enabled = !sheetShown && !closing) { sheet.animateTo(true) }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** La fiche affichée : celle de la base locale tant que TMDB n'a pas répondu. */
private data class LoadedDetails(val details: CardDetails, val loading: Boolean, val unavailable: Boolean = false)

/** En-tête de la fiche : la place de la vignette, puis le nom et les informations courtes, qui glissent depuis la droite. */
@Composable
private fun SheetHeader(
    card: CutCardModel,
    headline: List<String>,
    reveal: () -> Float,
    onThumbPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(
            Modifier.size(ThumbHeight * CardDimensions.ASPECT_RATIO, ThumbHeight).onGloballyPositioned {
                onThumbPositioned(Rect(it.positionInWindow(), Size(it.size.width.toFloat(), it.size.height.toFloat())))
            },
        )
        Column(
            Modifier.padding(start = 16.dp).graphicsLayer {
                val p = ((reveal() - 0.5f) * 2f).coerceIn(0f, 1f)
                alpha = p
                translationX = (1f - p) * 48.dp.toPx()
            },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                card.name, color = BattleColors.OnDark, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(card.kind.label, color = BattleColors.CinemaSilver, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (headline.isNotEmpty() && !card.kind.isPerson) {
                Text(headline.joinToString("  •  "), color = BattleColors.CinemaSilver, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

/** « Plus d'informations », en bas de l'état 1 : un chevron qui invite à glisser vers le haut, et un bouton. */
@Composable
private fun SheetHandle(clock: IntroClock, reveal: () -> Float, enabled: Boolean, onOpen: () -> Unit) {
    Column(
        Modifier
            .graphicsLayer { alpha = clock.textOut() * (1f - reveal() * 3f).coerceIn(0f, 1f) }
            .then(if (enabled) Modifier.clickable(interactionSource = null, indication = null, onClickLabel = "Afficher plus d'informations", onClick = onOpen) else Modifier)
            .padding(horizontal = 32.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(28.dp, 12.dp).graphicsLayer { if (clock.motion) translationY = sin(clock.time.value * 3.4f) * 3.dp.toPx() }.drawBehind {
                val stroke = 2.5.dp.toPx()
                val top = Offset(size.width / 2f, stroke)
                drawLine(BattleColors.Gold, Offset(stroke, size.height - stroke), top, stroke, StrokeCap.Round)
                drawLine(BattleColors.Gold, top, Offset(size.width - stroke, size.height - stroke), stroke, StrokeCap.Round)
            },
        )
        Text(
            "PLUS D'INFORMATIONS",
            style = TextStyle(brush = MythTitleBrush, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp),
        )
    }
}

/**
 * La carte de collection. Elle arrive de sa place d'origine ([zoom]), puis passe de la grande taille à la vignette de la fiche ([reveal]) en
 * suivant une courbe, avec un mouvement de pivot au milieu du trajet. En grand, le doigt la fait pivoter ([tilt]) et sa tranche apparaît.
 * Seules les mythiques portent un effet : leurs éclairs.
 */
@Composable
private fun FlyingCollectionCard(
    zoomed: ZoomedCard,
    width: Dp,
    zoom: () -> Float,
    reveal: () -> Float,
    bigSlot: () -> Rect,
    thumbSlot: () -> Rect,
    tilt: () -> Float,
    pull: () -> Float,
) {
    val widthPx = with(LocalDensity.current) { width.toPx() }
    val origin = zoomed.origin
    /** Rotation due au doigt : la vignette de la fiche reste de face. */
    fun fingerTilt() = tilt() * zoom() * (1f - reveal())

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val z = zoom()
                val p = reveal()
                val big = bigSlot()
                val thumb = thumbSlot().takeIf { it.width > 0f } ?: big
                // Dans l'aperçu : l'horizontale part doucement, la verticale vite, d'où la courbe
                val eased = p * p * (3f - 2f * p)
                val targetX = lerp(big.center.x, thumb.center.x, eased)
                val targetY = lerp(big.center.y, thumb.center.y, p * (2f - p)) + pull()
                val targetScale = lerp(1f, thumb.width / widthPx, p)
                val from = if (origin.width > 0f) origin.center else big.center
                val fromScale = if (origin.width > 0f) origin.width / widthPx else 1f
                scaleX = lerp(fromScale, targetScale, z)
                scaleY = scaleX
                translationX = lerp(from.x, targetX, z) - big.center.x
                translationY = lerp(from.y, targetY, z) - big.center.y
                val arc = sin(p * PI.toFloat())
                rotationY = fingerTilt() - arc * 32f
                rotationZ = -arc * 7f
                cameraDistance = 16f * density
                alpha = lerp(zoomed.originAlpha, 1f, z)
            },
    ) {
        // Tranche : surépaisseur du côté qu'on regarde, noire pour les légendaires et mythiques (comme dans la pile du booster)
        val rarity = zoomed.card.rarity
        val edge = if (rarity == CardRarity.LEGENDARY || rarity == CardRarity.MYTHIC) Color.Black else rarity.toPalette().accent
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = -EdgeThickness.toPx() * fingerTilt() / MAX_TILT_DEGREES }
                .background(edge, RoundedCornerShape(CardDimensions.Corner * (width / CardDimensions.Width))),
        )
        ScaledCutCard(card = zoomed.card, modifier = Modifier.fillMaxSize())
        if (zoomed.card.rarity == CardRarity.MYTHIC) MythicCardAuraOverlay(zoomed.card.id, Modifier.fillMaxSize())
    }
}
