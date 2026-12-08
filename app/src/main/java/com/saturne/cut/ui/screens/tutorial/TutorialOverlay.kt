package com.saturne.cut.ui.screens.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.tutorial.TutorialFocus
import com.saturne.cut.domain.tutorial.TutorialLine

/** Hauteur supposée du dictaphone avant sa première mise en page ; ensuite, sa hauteur mesurée choisit son côté. */
private const val DICTAPHONE_ESTIMATED_HEIGHT_DP = 190f
private const val DICTAPHONE_MARGIN_DP = 10f

/** Répliques qui présentent l'effet d'une salle, écrit en son centre : elles gardent le choix du côté le moins couvrant. */
private val ROOM_PRESENTATIONS = setOf(TutorialLine.ROOM_IMAX, TutorialLine.ROOM_RETROSPECTIVE, TutorialLine.ROOM_BIG_SCREEN)

/**
 * Calque du tutoriel par-dessus l'écran de combat : voile percé, zones qui bloquent les touchers hors des trous, et
 * dictaphone du côté où il cache le moins la cible.
 */
@Composable
internal fun TutorialBattleOverlay(
    ui: TutorialUiState,
    roomEffects: List<String>,
    motion: Boolean,
    onNext: () -> Unit,
    onDoForMe: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val safe = WindowInsets.safeDrawing
        val insets = with(density) {
            // Côtés physiques : l'écran de combat se pose de la même façon quel que soit le sens de lecture
            val start = safe.getLeft(this, direction).toDp().value
            val end = safe.getRight(this, direction).toDp().value
            ScreenInsets(
                left = if (direction == LayoutDirection.Ltr) start else end,
                top = safe.getTop(this).toDp().value,
                right = if (direction == LayoutDirection.Ltr) end else start,
                bottom = safe.getBottom(this).toDp().value,
            )
        }
        val width = maxWidth.value
        val height = maxHeight.value
        val focus = ui.focus
        val holes = remember(focus, width, height, insets, density.fontScale) {
            BattleHoles.holesFor(focus, BattleHoles.zones(width, height, insets, density.fontScale))
        }
        val screen = HoleRect(0f, 0f, width, height)
        SpotlightOverlay(holes, shown = ui.line != null, motion = motion)
        TouchBlockers(remember(holes, screen) { HoleGeometry.blockers(screen, holes) })
        val line = ui.line ?: return@BoxWithConstraints
        PlacedDictaphone(
            ui, tutorialLineText(line, roomEffects), DictaphoneSpot(screen, holes, insets.top, insets.bottom,
                // Plein écran (intro de mythique) : en haut, sur l'affiche, pour laisser lisible le texte de la capacité, posé en bas
                forceTop = focus == TutorialFocus.WholeScreen,
                // Salle commentée : le côté joueur est en bas. Les présentations de salle visent l'effet, au centre
                bottomMatters = focus is TutorialFocus.Room && line !in ROOM_PRESENTATIONS),
            motion, showDoForMe = ui.expected != null, onNext = onNext, onDoForMe = onDoForMe, onSkip = onSkip,
        )
    }
}

/**
 * Où poser le dictaphone : l'écran, ses trous, les barres système (dp) ; [forceTop] : toujours en haut ; [bottomMatters] :
 * le bas des trous prime (voir [HoleGeometry.dictaphoneOnTop]).
 */
internal data class DictaphoneSpot(
    val screen: HoleRect,
    val holes: List<HoleRect>,
    val topInset: Float,
    val bottomInset: Float,
    val forceTop: Boolean = false,
    val bottomMatters: Boolean = false,
)

/**
 * Le dictaphone en haut ou en bas de l'écran, hors des barres système, du côté où il cache le moins les trous (d'après sa
 * hauteur mesurée). Il prend une grande part de la hauteur utile si sa bande ne cache aucun trou, une part réduite sinon.
 */
@Composable
internal fun PlacedDictaphone(
    ui: TutorialUiState,
    text: String,
    spot: DictaphoneSpot,
    motion: Boolean,
    showDoForMe: Boolean,
    onNext: () -> Unit,
    onDoForMe: () -> Unit,
    onSkip: () -> Unit,
) {
    val title = ui.sceneTitle?.let { stringResource(sceneTitleRes(it)) }.orEmpty()
    val density = LocalDensity.current
    var measured by remember { mutableFloatStateOf(DICTAPHONE_ESTIMATED_HEIGHT_DP) }
    val usable = spot.screen.height - spot.topInset - spot.bottomInset
    // Hauteur bornée à la petite part : le côté ne dépend pas de la part qu'il recevra, il ne fait pas de va-et-vient
    val sideHeight = minOf(measured, usable * DICTAPHONE_COMPACT_FRACTION) + 2 * DICTAPHONE_MARGIN_DP
    val onTop = spot.forceTop || HoleGeometry.dictaphoneOnTop(
        spot.screen, spot.holes, sideHeight, spot.topInset, spot.bottomInset, bottomMatters = spot.bottomMatters,
    )
    val fraction = HoleGeometry.dictaphoneMaxFraction(spot.screen, spot.holes, onTop, spot.topInset, spot.bottomInset)
    Box(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(DICTAPHONE_MARGIN_DP.dp),
        contentAlignment = if (onTop) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        Dictaphone(
            content = DictaphoneContent(
                sceneNumber = ui.sceneNumber, sceneTitle = title, text = text, lineKey = ui.lineKey,
                showNext = ui.awaitsNarration, showDoForMe = showDoForMe, showSkip = ui.canSkip,
            ),
            motion = motion,
            maxHeight = (usable * fraction).dp,
            onNext = onNext, onDoForMe = onDoForMe, onSkip = onSkip,
            roomy = fraction >= DICTAPHONE_LARGE_FRACTION,
            modifier = Modifier.onSizeChanged { measured = with(density) { it.height.toDp().value } },
        )
    }
}
