package com.saturne.cut.ui.screens.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.saturne.cut.R
import com.saturne.cut.domain.tutorial.TutorialFocus
import com.saturne.cut.domain.tutorial.TutorialTarget
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled

/**
 * Hôte des parties du tutoriel hors combat (packs de bienvenue, page DECK de CinéClap), posé autour de toute l'app, barre de
 * navigation comprise : le joueur ne peut pas quitter l'endroit montré en cours de route. Il fournit toujours le registre des
 * cibles ([LocalTutorialTargets]) ; quand le calque couvre l'app ([TutorialUiState.coversApp]), il pose par-dessus le voile percé sur la cible, les zones qui bloquent le
 * reste et le dictaphone. Le contenu est alors caché à TalkBack : les blocages ne retiennent que le doigt, et TalkBack
 * ouvrirait n'importe quel bouton. Seul le dictaphone reste lisible, et son « Faites-le pour moi » fait l'action attendue.
 *
 * [onDoForMe] : null quand l'étape n'a pas de raccourci (sinon, réplique de repli si la cible est hors champ). Le contenu
 * reste au même endroit de la composition, que la partie 2 soit en cours ou non : son état n'est jamais perdu.
 */
@Composable
fun TutorialHost(
    ui: TutorialUiState,
    onNext: () -> Unit,
    onDoForMe: (() -> Unit)?,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    /** Clé de l'écran affiché : le « Retour » du tutoriel se réinscrit après ceux des écrans qui viennent d'apparaître. */
    screenKey: Any? = null,
    content: @Composable () -> Unit,
) {
    val registry = remember { TutorialTargetRegistry() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Ouverture libre des packs : rien par-dessus, la barre de navigation est bloquée par la coque
    val tour = ui.coversApp
    val skipRequest = rememberSkipRequest()
    val density = LocalDensity.current.density
    val target = (ui.focus as? TutorialFocus.Target)?.target?.takeIf { tour }
    val hole = target?.let { registry[it] }?.let { TourHoles.hole(it.left, it.top, it.right, it.bottom, origin.x, origin.y, density) }
    // TalkBack ne lit que le dictaphone pendant une explication, ou quand « Faites-le pour moi » fait l'action à sa place.
    // Sans ce raccourci, l'app reste lisible : sinon la cible (cachée à TalkBack avec le reste) serait inatteignable. Une
    // cible voulue mais pas encore affichée laisse tout libre, comme les blocages
    val guided = tour && (ui.awaitsNarration || (onDoForMe != null && (target == null || hole != null)))
    CompositionLocalProvider(LocalTutorialTargets provides registry) {
        Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
            Box(Modifier.fillMaxSize().then(if (guided) Modifier.clearAndSetSemantics { } else Modifier)) { content() }
            if (tour) {
                // Cible hors champ (grande police, petit écran) : la consigne envoie vers le raccourci, seul geste possible
                val outOfSight = TourHoles.outOfSight(onDoForMe != null, target != null, hole != null)
                TourOverlay(ui, target, hole, outOfSight, onNext, onDoForMe, onSkip = { skipRequest.value = true })
            }
        }
    }
    if (!tour) return
    // Après le contenu, et réinscrit à chaque étape ou écran
    TutorialSkipGate(skipRequest, canSkip = ui.canSkip, onSkip = onSkip, backKey = ui.lineKey to screenKey)
}

@Composable
private fun TourOverlay(
    ui: TutorialUiState,
    target: TutorialTarget?,
    hole: HoleRect?,
    outOfSight: Boolean,
    onNext: () -> Unit,
    onDoForMe: (() -> Unit)?,
    onSkip: () -> Unit,
) {
    val motion = rememberSystemMotionEnabled()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val holes = listOfNotNull(hole)
        val screen = HoleRect(0f, 0f, maxWidth.value, maxHeight.value)
        // Cible pas encore affichée : pas de voile, le joueur n'est pas enfermé (voir TourHoles.blockers)
        // Le sachet se suffit à lui-même : trou sans cadre doré autour
        SpotlightOverlay(
            holes, shown = ui.line != null && (target == null || hole != null), motion = motion,
            outlined = target != TutorialTarget.SEALED_PACK,
        )
        TouchBlockers(TourHoles.blockers(screen, hole, targetWanted = target != null, explaining = ui.awaitsNarration))
        val line = ui.line ?: return@BoxWithConstraints
        val top = with(density) { WindowInsets.safeDrawing.getTop(this).toDp().value }
        val bottom = with(density) { WindowInsets.safeDrawing.getBottom(this).toDp().value }
        // Du côté qui cache le moins la cible
        val text = if (outOfSight) stringResource(R.string.tuto_out_of_sight) else tutorialLineText(line, emptyList())
        PlacedDictaphone(
            ui, text, DictaphoneSpot(screen, holes, top, bottom), motion,
            showDoForMe = onDoForMe != null, onNext = onNext, onDoForMe = { onDoForMe?.invoke() }, onSkip = onSkip,
        )
    }
}
