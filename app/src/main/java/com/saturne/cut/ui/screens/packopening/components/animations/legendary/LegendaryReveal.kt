package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import com.saturne.cut.data.repository.LegendaryInfoRepository
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.domain.model.LegendaryInfoItem
import com.saturne.cut.ui.components.LegendaryRevealState
import kotlinx.coroutines.CompletableDeferred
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
 * 3. [filmOut] : la caméra dézoome vers la carte, dont l'affiche et le titre sont dévoilés en même temps ;
 *    la pellicule continue de défiler jusqu'à la fin du dézoom ;
 * 4. [playEpic] : séquence épique dorée sur la carte complète.
 *
 * Quand [skip] est complété pendant les étapes 1 et 2, on saute directement à la séquence épique : les infos
 * sont toutes posées d'un coup et le dézoom est écourté (`filmOut(true)`).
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
    onVibrate: (LegendaryVibration) -> Unit,
    onState: (LegendaryRevealState) -> Unit,
) = coroutineScope {
    val outerScope = this
    val loadedItems = async { LegendaryInfoRepository.load(card) }
    var impact = 0
    var confetti = 0
    var revealed = emptyList<LegendaryInfoItem>()
    var items = emptyList<LegendaryInfoItem>()
    // La carte reste vide et sans lecteur vidéo : la pellicule (derrière la carte) a le sien
    fun state(finished: Boolean = false) =
        LegendaryRevealState(revealed, items, finished, playVideo = false, impact = impact, confetti = confetti)

    onState(state())
    // Longue vibration de plus en plus forte à l'apparition de la carte ; le premier impact d'info la relaie
    onVibrate(LegendaryVibration.START)

    // Toute la partie pellicule est annulable d'un coup (triple appui)
    val filmPhase = launch {
        delay(CARD_HOLD_MS)
        items = loadedItems.await()
        onState(state())
        // Le zoom de la caméra et la première course de la pellicule se font en même temps
        launch { filmIn() }

        items.forEachIndexed { index, item ->
            // L'info se pose sur la carte au moment où elle passe au milieu de la pellicule
            scroller.passInfo(
                frame = infoFrameIndex(index).toFloat(),
                // Les confettis tombent dès que le texte apparaît en haut de l'écran
                onAppear = {
                    confetti++
                    onState(state())
                },
                // Vibration et rebond du texte quand il atteint son zoom maximal, juste avant la pose sur la carte
                onNear = {
                    impact++
                    onState(state())
                    onVibrate(LegendaryVibration.IMPACT)
                },
                onCenter = {
                    revealed = revealed + item
                    onState(state())
                }
            )
            // Entre deux infos : exactement la même longue vibration croissante qu'avant la première,
            // jusqu'au prochain impact
            if (index < items.lastIndex) onVibrate(LegendaryVibration.START)
        }
        // La dernière info quitte l'écran en défilant (jamais figée), puis la pellicule continue sur des images vides
        if (items.isNotEmpty()) scroller.flyOut(infoFrameIndex(items.lastIndex).toFloat())
    }
    val skipWatcher = launch {
        skip.await()
        filmPhase.cancel()
    }
    filmPhase.join()
    skipWatcher.cancel()
    val skipped = skip.isCompleted
    // Saut : plus aucun retour haptique de la pellicule, on passe directement à celui de la séquence épique
    if (skipped) onVibrate(LegendaryVibration.STOP)

    // Elle continue de défiler jusqu'à la fin du dézoom (lancée hors de la phase annulable)
    val coastJob = outerScope.launch { scroller.coast() }
    if (skipped) {
        // Toutes les infos sont posées d'un coup
        if (items.isEmpty()) items = loadedItems.await()
        revealed = items
    } else {
        delay(BEFORE_FINALE_MS)
        burnFilm?.invoke()
    }
    // L'affiche se prépare sous la fenêtre de la bobine, qui se referme à la fin du dézoom
    onState(state(finished = true))
    filmOut(skipped)
    coastJob.cancel()
    onVibrate(LegendaryVibration.EPIC)
    playEpic()
    // « Poc » final, pile à la fin de la séquence épique : le même coup sec que quand une info atteint son zoom
    onVibrate(LegendaryVibration.IMPACT)
    delay(FINAL_IMPACT_MS)
}
