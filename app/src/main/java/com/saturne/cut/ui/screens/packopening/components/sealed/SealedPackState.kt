package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Étapes du sachet scellé : en lévitation, approché pour la découpe, ouverture (éclair, rabat, lumière), puis sortie
 * (le corps descend pendant que les cartes montent).
 */
internal enum class PackStage { IDLE, FOCUSED, OPENING, EXITING }

/** Le sachet se tourne bien moins que la pile de cartes (65°) : on devine son épaisseur, sans plus. */
private const val MAX_TILT_DEGREES = 18f
private const val TILT_PER_DRAG_PX = 0.06f
private const val TILT_SPRING_DAMPING = 0.55f
private const val TILT_SPRING_STIFFNESS = 140f

private const val FOCUS_MS = 450
/** Doigt levé avant le seuil : le rabat se referme et la traînée se rétracte vers le bord de départ. */
private const val CUT_RETRACT_MS = 260
/** Apparition et disparition de la ligne de pointillés et des ciseaux. */
private const val GUIDE_FADE_MS = 200
/** Seuil franchi : la découpe file seule jusqu'à l'autre bord, à peu près à la vitesse d'un geste franc. */
private const val CUT_AUTO_FINISH_MS = 160

/** Réactions attendues par l'écran ; mises à jour à chaque composition. */
internal class SealedPackCallbacks(
    val onCutTick: () -> Unit,
    val onCut: () -> Unit,
    /** Place aux cartes ; [skipped] vrai si le joueur a passé l'ouverture d'un appui. */
    val onOpened: (skipped: Boolean) -> Unit,
    /** Le sachet a fini de sortir : il peut quitter la composition. */
    val onExited: () -> Unit,
    val onFocusChange: (Boolean) -> Unit,
)

/**
 * Porteur d'état du sachet scellé : inclinaison au doigt, approche, découpe le long de la ligne (déléguée à
 * [CutTracker]), puis ouverture pilotée en temps linéaire sur [OpeningTimeline]. Les valeurs animées se lisent au
 * dessin ; les positions du doigt arrivent déjà ramenées à la ligne ([CutProbe]).
 */
@Stable
internal class SealedPackState(private val scope: CoroutineScope, var callbacks: SealedPackCallbacks) {
    var stage by mutableStateOf(PackStage.IDLE)
        private set
    val focus = Animatable(0f)
    val tilt = Animatable(0f)
    /** Ouverture de 0 à 1, linéaire en temps sur [BundleTimeline.totalMs] : lire plutôt [openingMs] pour les fenêtres. */
    val opening = Animatable(0f)
    /** Présence de la découpe en cours (voile, gondolage) : 1 pendant la découpe, 0 une fois le rabat refermé. */
    val cutAlpha = Animatable(0f)
    /** Ligne à suivre : s'efface quand la découpe commence, revient quand elle est annulée. */
    val guideAlpha = Animatable(1f)

    /** Découpe affichée : suit le doigt, se referme au relâchement, file seule jusqu'au bout après le seuil. */
    private val cut = Animatable(0f)
    /** Part coupée de la ligne depuis le bord de départ (0..1). */
    val cutProgress: Float get() = cut.value
    /** Vrai si la découpe part du bord droit. */
    var cutFromRight by mutableStateOf(false)
        private set

    /**
     * Chronologie de la pile : suit le nombre de packs du groupe jusqu'à la découpe, puis figée (un groupe abandonné
     * ou annulé après coup ne change plus les temps d'une ouverture en cours).
     */
    var timeline by mutableStateOf(BundleTimeline(1))
        private set

    private val tracker = CutTracker()
    private var openingJob: Job? = null
    /** Seuil franchi, la découpe finit seule : plus de geste, d'appui ni de retour jusqu'à l'ouverture. */
    private var isFinishingCut = false
    private var opened = false
    private var exited = false
    /** Temps écoulé depuis la découpe, en ms : à passer aux fenêtres de [OpeningTimeline] via [timeline]. */
    val openingMs: Float get() = opening.value * timeline.totalMs
    /** Temps du projecteur et de la chute des corps, décalé après la dernière découpe de la pile. */
    val lightMs: Float get() = timeline.lightMs(openingMs)
    /** Voile sombre de la découpe : suit la progression, puis retombe juste après le pic de l'éclair. */
    val cutDim: Float get() = cutProgress * cutAlpha.value * (1f - OpeningTimeline.dimRelease(openingMs))

    /** Rotation ramenée à -1..1. */
    val tiltFraction: Float get() = tilt.value / MAX_TILT_DEGREES

    /** Nombre de packs ouverts par la découpe (pile de derrière comprise) ; ignoré une fois la découpe engagée. */
    fun updatePackCount(count: Int) {
        if (!isFinishingCut && count != timeline.packCount) timeline = BundleTimeline(count)
    }

    fun onTap(insidePack: Boolean) {
        when (stage) {
            PackStage.IDLE -> if (insidePack) focusIn()
            // Réappuyer (sur le sachet ou à côté) sans couper renvoie le sachet en lévitation
            PackStage.FOCUSED -> if (!isFinishingCut) focusOut()
            PackStage.OPENING -> skipOpening()
            // La surcouche n'écoute plus les gestes en sortie : les appuis vont à la pile, déjà révélable
            PackStage.EXITING -> Unit
        }
    }

    /**
     * Ouverture sans geste (action d'accessibilité, TalkBack) : le même chemin que le doigt, approche puis découpe
     * finie d'elle-même, d'un bord à l'autre. Sans effet hors de la lévitation.
     */
    fun openWithoutGesture() {
        if (stage != PackStage.IDLE) return
        focusIn()
        scope.launch { cutAlpha.snapTo(1f) }
        fadeGuide(visible = false)
        finishCut()
    }

    /**
     * Approche demandée par l'écran (bouton « Ouverture ×N », groupe prêt) : le même chemin qu'un appui sur le sachet.
     * Point d'accroche de l'animation de la pile (approche groupée) ; sans effet hors de la lévitation.
     */
    fun requestFocus() {
        if (stage == PackStage.IDLE) focusIn()
    }

    /** Retour système pendant l'approche : le sachet repart en lévitation au lieu de quitter l'écran. */
    fun onBack() {
        if (stage == PackStage.FOCUSED && !isFinishingCut) focusOut()
    }

    fun onDragStart(probe: CutProbe) {
        if (stage != PackStage.FOCUSED || isFinishingCut || !probe.canStart || !tracker.start(probe.xFraction)) return
        cutFromRight = tracker.fromRight
        publishCut()
        // Une nouvelle découpe interrompt le rabat qui se refermait
        scope.launch { cutAlpha.snapTo(1f) }
        fadeGuide(visible = false)
        callbacks.onCutTick()
    }

    fun onDrag(probe: CutProbe, dragX: Float) {
        when (stage) {
            PackStage.IDLE -> scope.launch {
                tilt.snapTo((tilt.value + dragX * TILT_PER_DRAG_PX).coerceIn(-MAX_TILT_DEGREES, MAX_TILT_DEGREES))
            }
            PackStage.FOCUSED -> extendCut(probe)
            PackStage.OPENING, PackStage.EXITING -> Unit
        }
    }

    fun onDragEnd() {
        when (stage) {
            PackStage.IDLE -> settleTilt()
            // Doigt levé avant le seuil : le rabat se referme
            PackStage.FOCUSED -> if (tracker.isCutting) tracker.release().also { retractCut() }
            PackStage.OPENING, PackStage.EXITING -> Unit
        }
    }

    private fun extendCut(probe: CutProbe) {
        when (tracker.move(probe.xFraction, probe.isOnLine)) {
            // Hors découpe (relâchée, ou partie hors zone), le rabat finit de se refermer sans suivre le doigt
            CutEvent.None -> if (tracker.isCutting) publishCut()
            CutEvent.Tick -> {
                publishCut()
                callbacks.onCutTick()
            }
            // Le doigt a quitté la ligne : le rabat se referme, on recommence depuis un bord
            CutEvent.Lost -> retractCut()
            CutEvent.Completed -> finishCut()
        }
    }

    /** La découpe affichée rejoint le doigt (avance comme recul). */
    private fun publishCut() {
        scope.launch { cut.snapTo(tracker.progress) }
    }

    /** Le rabat se referme vers le bord de départ, puis la traînée disparaît (une nouvelle découpe l'interrompt). */
    private fun retractCut() {
        fadeGuide(visible = true)
        scope.launch {
            cut.animateTo(0f, tween(CUT_RETRACT_MS, easing = FastOutSlowInEasing))
            cutAlpha.snapTo(0f)
        }
    }

    /**
     * Seuil franchi : les cartes sont acquises tout de suite (la suite est inévitable et rien n'est encore révélé), puis
     * la découpe file jusqu'à l'autre bord et le sachet s'ouvre.
     */
    private fun finishCut() {
        isFinishingCut = true
        callbacks.onCut()
        scope.launch {
            cut.animateTo(1f, tween(CUT_AUTO_FINISH_MS, easing = LinearEasing))
            completeCut()
        }
    }

    private fun completeCut() {
        stage = PackStage.OPENING
        val times = timeline
        openingJob = scope.launch {
            // Enfant de l'ouverture : un saut l'annule avec elle, aucune vibration ne survit aux découpes évitées
            launch { tickBehindCuts(times) }
            opening.animateTo(times.openedMs.toFloat() / times.totalMs, tween(times.openedMs, easing = LinearEasing))
            open(skipped = false)
            opening.animateTo(1f, tween(times.totalMs - times.openedMs, easing = LinearEasing))
            exit()
        }
    }

    /** Une impulsion par pack de derrière, au moment où il cède (le devant a eu la sienne à la découpe). */
    private suspend fun tickBehindCuts(times: BundleTimeline) {
        var elapsedMs = 0
        for (rank in 1 until times.packCount) {
            val cutMs = BundleTimeline.behindDelayMs(rank)
            delay((cutMs - elapsedMs).toLong())
            elapsedMs = cutMs
            callbacks.onCutTick()
        }
    }

    /** Un appui pendant l'ouverture passe directement aux cartes, sans montrer la suite (toute la pile comprise). */
    private fun skipOpening() {
        openingJob?.cancel()
        open(skipped = true)
        exit()
    }

    /** Chaque rappel n'est envoyé qu'une fois, que l'ouverture aille à son terme ou soit passée. */
    private fun open(skipped: Boolean) {
        if (opened) return
        opened = true
        stage = PackStage.EXITING
        callbacks.onOpened(skipped)
    }
    private fun exit() {
        if (!exited) callbacks.onExited()
        exited = true
    }

    private fun focusIn() {
        stage = PackStage.FOCUSED
        callbacks.onFocusChange(true)
        settleTilt()
        scope.launch { focus.animateTo(1f, tween(FOCUS_MS, easing = FastOutSlowInEasing)) }
    }

    private fun focusOut() {
        stage = PackStage.IDLE
        tracker.reset()
        scope.launch { cut.snapTo(0f) }
        callbacks.onFocusChange(false)
        scope.launch { cutAlpha.snapTo(0f) }
        scope.launch { guideAlpha.snapTo(1f) }
        scope.launch { focus.animateTo(0f, tween(FOCUS_MS, easing = FastOutSlowInEasing)) }
    }

    private fun fadeGuide(visible: Boolean) {
        scope.launch { guideAlpha.animateTo(if (visible) 1f else 0f, tween(GUIDE_FADE_MS)) }
    }

    private fun settleTilt() {
        scope.launch { tilt.animateTo(0f, spring(dampingRatio = TILT_SPRING_DAMPING, stiffness = TILT_SPRING_STIFFNESS)) }
    }
}
