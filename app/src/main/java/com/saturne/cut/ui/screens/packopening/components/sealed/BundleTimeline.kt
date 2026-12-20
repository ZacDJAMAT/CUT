package com.saturne.cut.ui.screens.packopening.components.sealed

import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.BODY_DROP_START_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.OPENING_MS

/** Le premier pack de derrière cède juste après l'éclair du pack de devant (190 ms), le temps de le voir s'affiner. */
internal const val BUNDLE_FIRST_BEHIND_DELAY_MS = 250

/** Écart entre deux découpes de la pile de derrière : un « tac-tac » rapide, lisible sans traîner. */
internal const val BUNDLE_CUT_STAGGER_MS = 120

/**
 * Chronologie de l'ouverture de [packCount] packs empilés, bâtie sur [OpeningTimeline]. Le pack de devant (rang 0) joue
 * sa découpe telle quelle dès t = 0 ; chaque pack de derrière (rang 1 à N-1) rejoue éclair, rabat, bord lumineux et
 * ondulation décalés de [behindDelayMs]. La lumière (une seule, aux couleurs de la meilleure carte de tous les packs)
 * et la chute des corps (tous ensemble) attendent la dernière découpe : décalées de [delayMs].
 *
 * Ne prend que le nombre de packs : aucune durée ne dépend de la rareté (les raretés cachées restent indiscernables).
 * Avec un seul pack, tout est identique à [OpeningTimeline].
 */
internal class BundleTimeline(val packCount: Int) {
    /** Décalage de la lumière et de la chute : la dernière découpe de la pile, 0 pour un pack seul. */
    val delayMs: Int = if (packCount >= 2) behindDelayMs(packCount - 1) else 0

    /** Durée totale de l'ouverture, de la découpe du devant à la sortie des corps. */
    val totalMs: Int = OPENING_MS + delayMs

    /** Les cartes prennent la main ici (`onOpened`), au début de la chute des corps. */
    val openedMs: Int = BODY_DROP_START_MS + delayMs

    /** Temps propre du pack de rang [rank] (0 = devant) pour sa découpe : éclair, rabat, bord lumineux, ondulation. */
    fun packMs(ms: Float, rank: Int): Float = if (rank == 0) ms else ms - behindDelayMs(rank)

    /** Temps du projecteur et de la chute des corps, communs à toute la pile. */
    fun lightMs(ms: Float): Float = ms - delayMs

    override fun equals(other: Any?): Boolean = other is BundleTimeline && other.packCount == packCount
    override fun hashCode(): Int = packCount

    companion object {
        /** Départ de la découpe du pack de derrière de rang [rank] (1 = juste derrière le devant). */
        fun behindDelayMs(rank: Int): Int = BUNDLE_FIRST_BEHIND_DELAY_MS + (rank - 1) * BUNDLE_CUT_STAGGER_MS
    }
}
