package com.saturne.cut.ui.screens.packopening.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.screens.packopening.components.animations.drawCutScrim
import com.saturne.cut.ui.components.BoosterStyle
import com.saturne.cut.ui.screens.packopening.components.animations.drawPackSpotlight
import com.saturne.cut.ui.screens.packopening.components.animations.PackSpotlight
import com.saturne.cut.ui.screens.packopening.components.sealed.BundleStack
import com.saturne.cut.ui.screens.packopening.components.sealed.FloatingPack
import com.saturne.cut.ui.screens.packopening.components.sealed.drawBundleFlashes
import com.saturne.cut.ui.screens.packopening.components.sealed.PackMotion
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline
import com.saturne.cut.ui.screens.packopening.components.sealed.PackHeight
import com.saturne.cut.ui.screens.packopening.components.sealed.PackStage
import com.saturne.cut.ui.screens.packopening.components.sealed.PackWidth
import com.saturne.cut.ui.screens.packopening.components.sealed.SealedPackCallbacks
import com.saturne.cut.ui.screens.packopening.components.sealed.SealedPackState
import com.saturne.cut.ui.screens.packopening.components.sealed.detectPackGestures
import com.saturne.cut.ui.screens.packopening.components.sealed.packGeometry
import com.saturne.cut.ui.screens.packopening.components.sealed.spotlightUniforms
import com.saturne.cut.ui.screens.packopening.components.sealed.watchTouch
import kotlin.math.roundToInt

/** Marge minimale de chaque côté du sachet approché, ajoutée à la zone du geste « retour » (au moins [MinGestureInset]). */
private val MinGestureInset = 32.dp
private val SideSafeExtra = 16.dp

private const val MS_PER_SECOND = 1000f

/** Consigne lisible sans concurrencer la ligne lumineuse. */
private const val INSTRUCTION_ALPHA = 0.85f
private val InstructionFontSize = 14.sp

/**
 * Booster scellé qui lévite. Un glissement le tourne légèrement ; un appui l'approche et affiche la ligne à suivre,
 * d'un bord à l'autre, pour couper son haut. Une fois coupé, un éclair blanc, puis un projecteur venu d'en haut aux
 * couleurs de la meilleure carte (le chrome pour les mythiques et légendaires, qui restent indiscernables) ; le corps
 * descend pendant que la première carte monte.
 *
 * @param spotlight projecteur partagé par les packs successifs (shader compilé une fois), voir `rememberPackSpotlight`.
 * @param onCut le sachet vient d'être coupé : les cartes doivent être acquises avant que la lumière ne révèle quoi que ce soit.
 * @param onOpened place aux cartes ; `skipped` vrai si l'ouverture a été passée d'un appui.
 * @param onExited le sachet a fini de sortir : il peut quitter la composition.
 * @param onFocusChange vrai tant que le sachet est approché pour la découpe.
 * @param focusRequested l'écran demande l'approche (bouton « Ouverture ×N » ou groupe prêt), comme un appui sur le
 * sachet ; repasse à faux quand le sachet retourne en lévitation, pour qu'une nouvelle demande soit vue.
 * @param packCount packs ouverts par la découpe : au-delà d'un, les autres s'empilent derrière ([BundleStack]) et
 * cèdent à leur tour ; la lumière, unique, attend la dernière découpe.
 * @param motion horloges de la lévitation, partagées avec le sachet décoratif pour qu'un pack qui revient ne saute pas.
 * @param style logo du pack acheté : seule la couleur du logo change d'un niveau à l'autre
 * @param restingBottomInset bas du conteneur recouvert au repos (barre des boutons) : seule la position de repos s'en écarte.
 */
@Composable
internal fun SealedBoosterPackView(
    bestRarity: CardRarity,
    spotlight: PackSpotlight,
    onCutTick: () -> Unit,
    onCut: () -> Unit,
    onOpened: (skipped: Boolean) -> Unit,
    onExited: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    focusRequested: Boolean,
    packCount: Int,
    motion: PackMotion,
    restingBottomInset: Dp,
    style: BoosterStyle,
    modifier: Modifier = Modifier,
    restingPackModifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val callbacks = SealedPackCallbacks(onCutTick, onCut, onOpened, onExited, onFocusChange)
    val state = remember { SealedPackState(scope, callbacks) }
    SideEffect {
        state.callbacks = callbacks
        state.updatePackCount(packCount)
    }
    LaunchedEffect(focusRequested) { if (focusRequested) state.requestFocus() }
    // Mêmes uniformes pour mythique et légendaire : la lumière ne trahit pas laquelle est dans le pack
    val spotlightColors = remember(bestRarity) { spotlightUniforms(bestRarity) }
    val density = LocalDensity.current
    val sideSafe = rememberSideSafe()
    var touching by remember { mutableStateOf(false) }
    val packDescription = stringResource(R.string.pack_sealed_description)
    val openAction = stringResource(R.string.pack_open_action)

    BackHandler(enabled = state.stage == PackStage.FOCUSED, onBack = state::onBack)
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Figée à la première mesure (sachet en lévitation, barre de navigation visible) : la barre qui disparaît à
        // l'approche agrandit le conteneur par le bas sans déplacer le sachet. Une rotation (largeur) la remesure.
        val referenceHeight = remember(constraints.maxWidth) { constraints.maxHeight.toFloat() }
        val geometry = remember(constraints, referenceHeight, density, sideSafe, restingBottomInset) {
            val container = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
            density.packGeometry(container, referenceHeight, sideSafe, restingBottomInset)
        }
        val bob: () -> Float = { with(density) { motion.bobPx(this) } * (1f - state.focus.value) }
        // En sortie, les appuis passent à la pile dessous : la première carte est déjà révélable
        val gestures = if (state.stage != PackStage.EXITING) {
            Modifier.pointerInput(geometry) { detectPackGestures(state, geometry, bob) }
        } else {
            Modifier
        }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { watchTouch { touching = it } }
                .then(gestures)
                // De bas en haut : voile, sachet (contenu), projecteur, éclair
                .drawBehind { drawCutScrim(state.cutDim) }
                .drawWithContent {
                    drawContent()
                    val lightMs = state.lightMs
                    drawPackSpotlight(
                        spotlight = spotlight,
                        uniforms = spotlightColors,
                        time = lightMs / MS_PER_SECOND,
                        strength = OpeningTimeline.spotStrength(lightMs),
                        rise = OpeningTimeline.spotRise(lightMs),
                        lamp = geometry.lamp,
                        target = geometry.spotTarget,
                        halfWidth = geometry.mouthWidth(focus = 1f) / 2f,
                    )
                    drawBundleFlashes(state, geometry, bob())
                }
        ) {
            // La ligne longe presque toute la largeur : le geste « retour » ne doit pas la voler depuis les bords
            if (state.stage == PackStage.FOCUSED) CutGestureExclusion(geometry.exclusionBand())
            CutInstruction(
                alpha = { state.focus.value * (1f - OpeningTimeline.flashGrow(state.openingMs)) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, geometry.instructionY.roundToInt()) },
            )
            // Place du sachet au repos, sans le flottement : un repère immobile pour l'appelant (cible du tutoriel) et
            // pour TalkBack, dont l'action d'ouverture remplace le geste de découpe
            Spacer(
                restingPackModifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, geometry.translationY(focus = 0f, bob = 0f).roundToInt()) }
                    .size(PackWidth, PackHeight)
                    .then(if (state.stage == PackStage.IDLE) Modifier.packSemantics(packDescription, openAction, state::openWithoutGesture) else Modifier)
            )
            BundleStack(
                state = state,
                geometry = geometry,
                motion = motion,
                bob = bob,
                style = style,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(PackWidth, PackHeight),
            )
            FloatingPack(
                state = state,
                geometry = geometry,
                motion = motion,
                bob = bob,
                style = style,
                showTapHint = state.stage == PackStage.IDLE && !touching,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(PackWidth, PackHeight),
            )
        }
    }
}

/** Sachet fermé pour TalkBack : son nom et l'action qui l'ouvre (aucun texte affiché). */
private fun Modifier.packSemantics(description: String, action: String, onOpen: () -> Unit): Modifier = semantics {
    contentDescription = description
    onClick(label = action) { onOpen(); true }
}

/** Marge latérale du sachet approché : hors des zones du geste système « retour », plus une respiration. */
@Composable
private fun rememberSideSafe(): Dp {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.systemGestures
    val gesturePx = maxOf(insets.getLeft(density, direction), insets.getRight(density, direction))
    return maxOf(with(density) { gesturePx.toDp() }, MinGestureInset) + SideSafeExtra
}

/** Bande où Android renonce au geste « retour », sur la ligne de découpe. */
@Composable
private fun CutGestureExclusion(band: Rect) {
    val density = LocalDensity.current
    Spacer(
        Modifier
            .offset { IntOffset(band.left.roundToInt(), band.top.roundToInt()) }
            .size(with(density) { band.width.toDp() }, with(density) { band.height.toDp() })
            .systemGestureExclusion()
    )
}

/** Consigne de découpe, au-dessus du sachet approché. */
@Composable
private fun CutInstruction(alpha: () -> Float, modifier: Modifier = Modifier) {
    Text(
        text = "Trace la ligne pour ouvrir",
        color = Color.White.copy(alpha = INSTRUCTION_ALPHA),
        fontSize = InstructionFontSize,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = modifier.graphicsLayer { this.alpha = alpha() },
    )
}
