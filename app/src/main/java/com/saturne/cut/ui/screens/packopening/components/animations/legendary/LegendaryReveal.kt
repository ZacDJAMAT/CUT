package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import com.saturne.cut.data.repository.LegendaryInfoRepository
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.domain.model.LegendaryInfoItem
import com.saturne.cut.ui.components.LegendaryRevealState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Les vibrations du téléphone, déclenchées par la séquence et jouées par l'écran. */
enum class LegendaryVibration {
    /**
     * Longue vibration lisse, démarrant doucement et montant en puissance : depuis l'apparition de la carte
     * jusqu'à la première info, puis rejouée à l'identique entre chaque info.
     */
    START,

    /** Gros coup sec quand le texte d'une info atteint son zoom maximal. */
    IMPACT,

    /** Gronde qui monte pendant la séquence épique, frappe à l'éclat, puis s'estompe. */
    EPIC,

    /** Carte épique normale : juste quatre petits tapotements légers (bien plus discret que celle de la légendaire). */
    EPIC_CARD,

    /** Carte mythique : crépitement du feu qui consume la pellicule, de plus en plus fort (durée de [MYTHIC_BURN_MS]). */
    BURN,

    /** Coupe immédiatement toute vibration en cours (saut de la pellicule). */
    STOP,
}

/** Laisse le temps au coup sec final de se jouer avant que l'écran ne coupe les vibrations. */
private const val FINAL_IMPACT_MS = 250L

private const val CARD_HOLD_MS = 500L   // La carte vide reste visible avant le zoom
private const val BEFORE_FINALE_MS = 500L

/**
 * Déroule la révélation d'une carte légendaire à la façon d'un walkout FIFA :
 * 1. la carte vide est affichée puis la caméra zoome sur sa pellicule ([filmIn]) ;
 * 2. la pellicule défile sans s'arrêter, très vite entre les infos et lentement quand l'une d'elles la traverse ;
 *    l'info se pose sur la carte quand elle passe au milieu ;
 * 2b. [burnFilm] (mythique seulement, jamais si on saute) : la pellicule prend feu et se consume juste avant le dézoom ;
 * 2c. [veilFilm] (mythique seulement, uniquement si on saute) : la carte et sa pellicule s'effacent en fondu vers
 *     l'écran noir, pour que le saut rejoigne la chute de la carte sans coupure brutale ;
 * 3. [filmOut] : la caméra dézoome vers la carte, dont l'affiche et le titre sont dévoilés en même temps ;
 *    la pellicule continue de défiler jusqu'à la fin du dézoom ;
 * 4. [playEpic] : séquence épique dorée sur la carte complète.
 *
 * Quand [skip] est complété pendant les étapes 1 et 2, on saute directement à la séquence épique : les infos
 * sont toutes posées d'un coup et le dézoom est écourté (`filmOut(true)`). Pour une mythique, [veilFilm] joue d'abord un
 * fondu vers le noir, sous lequel les infos sont posées.
 * Les détails sont chargés en parallèle ; la fonction retourne quand la séquence est terminée.
 */
suspend fun playLegendaryReveal(
    card: CutCardModel,
    scroller: ReelScroller,
    skip: CompletableDeferred<Unit>,
    filmIn: suspend () -> Unit,
    filmOut: suspend (fast: Boolean) -> Unit,
    playEpic: suspend () -> Unit,
    burnFilm: (suspend () -> Unit)? = null,
    veilFilm: (suspend () -> Unit)? = null,
    onVibrate: (LegendaryVibration) -> Unit,
    onState: (LegendaryRevealState) -> Unit,
) = coroutineScope {
    val loadedItems = async { LegendaryInfoRepository.load(card) }
    val tracker = RevealTracker(onState)

    tracker.publish()
    // Longue vibration de plus en plus forte à l'apparition de la carte ; le premier impact d'info la relaie
    onVibrate(LegendaryVibration.START)

    val skipped = runSkippableFilm(skip) { playFilm(tracker, scroller, loadedItems, filmIn, onVibrate) }
    // Saut : plus aucun retour haptique de la pellicule, on passe directement à celui de la séquence épique
    if (skipped) onVibrate(LegendaryVibration.STOP)

    // Elle continue de défiler jusqu'à la fin du dézoom (lancée hors de la phase annulable)
    val coastJob = launch { scroller.coast() }
    if (skipped) {
        // Mythique : fondu vers le noir AVANT de poser les infos et l'affiche, qui se mettent ainsi en place sous le noir
        veilFilm?.invoke()
        // Toutes les infos sont posées d'un coup
        if (tracker.items.isEmpty()) tracker.items = loadedItems.await()
        tracker.revealed = tracker.items
    } else {
        delay(BEFORE_FINALE_MS)
        burnFilm?.invoke()
    }
    // L'affiche se prépare sous la fenêtre de la bobine, qui se referme à la fin du dézoom
    tracker.publish(finished = true)
    filmOut(skipped)
    coastJob.cancel()
    onVibrate(LegendaryVibration.EPIC)
    playEpic()
    // « Poc » final, pile à la fin de la séquence épique : le même coup sec que quand une info atteint son zoom
    onVibrate(LegendaryVibration.IMPACT)
    delay(FINAL_IMPACT_MS)
}

/** Ce qui est affiché sur la carte pendant la révélation ; chaque [publish] envoie l'état courant à l'écran. */
private class RevealTracker(private val onState: (LegendaryRevealState) -> Unit) {
    var impact = 0
    var confetti = 0
    var revealed = emptyList<LegendaryInfoItem>()
    var items = emptyList<LegendaryInfoItem>()

    // La carte reste vide et sans lecteur vidéo : la pellicule (derrière la carte) a le sien
    fun publish(finished: Boolean = false) =
        onState(LegendaryRevealState(revealed, items, finished, playVideo = false, impact = impact, confetti = confetti))
}

/** Lance [film], annulable d'un coup par [skip] (triple appui) ; retourne vrai si on l'a sautée. */
private suspend fun runSkippableFilm(skip: CompletableDeferred<Unit>, film: suspend () -> Unit): Boolean = coroutineScope {
    val filmPhase = launch { film() }
    val skipWatcher = launch {
        skip.await()
        filmPhase.cancel()
    }
    filmPhase.join()
    skipWatcher.cancel()
    skip.isCompleted
}

/** Zoom sur la pellicule puis défilement de toutes les infos, avec confettis, impacts et vibrations. */
private suspend fun playFilm(
    tracker: RevealTracker,
    scroller: ReelScroller,
    loadedItems: Deferred<List<LegendaryInfoItem>>,
    filmIn: suspend () -> Unit,
    onVibrate: (LegendaryVibration) -> Unit,
) = coroutineScope {
    delay(CARD_HOLD_MS)
    tracker.items = loadedItems.await()
    tracker.publish()
    // Le zoom de la caméra et la première course de la pellicule se font en même temps
    launch { filmIn() }

    val items = tracker.items
    items.forEachIndexed { index, item ->
        passInfo(tracker, scroller, index, item, onVibrate)
        // Entre deux infos : exactement la même longue vibration croissante qu'avant la première, jusqu'au prochain impact
        if (index < items.lastIndex) onVibrate(LegendaryVibration.START)
    }
    // La dernière info quitte l'écran en défilant (jamais figée), puis la pellicule continue sur des images vides
    if (items.isNotEmpty()) scroller.flyOut(infoFrameIndex(items.lastIndex).toFloat())
}

/** L'info se pose sur la carte au moment où elle passe au milieu de la pellicule. */
private suspend fun passInfo(
    tracker: RevealTracker,
    scroller: ReelScroller,
    index: Int,
    item: LegendaryInfoItem,
    onVibrate: (LegendaryVibration) -> Unit,
) {
    scroller.passInfo(
        frame = infoFrameIndex(index).toFloat(),
        // Les confettis tombent dès que le texte apparaît en haut de l'écran
        onAppear = {
            tracker.confetti++
            tracker.publish()
        },
        // Vibration et rebond du texte quand il atteint son zoom maximal, juste avant la pose sur la carte
        onNear = {
            tracker.impact++
            tracker.publish()
            onVibrate(LegendaryVibration.IMPACT)
        },
        onCenter = {
            tracker.revealed = tracker.revealed + item
            tracker.publish()
        }
    )
}
