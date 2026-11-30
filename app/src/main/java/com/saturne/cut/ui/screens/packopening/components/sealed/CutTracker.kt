package com.saturne.cut.ui.screens.packopening.components.sealed

import kotlin.math.floor

/**
 * Largeur, en fraction du sachet, de la zone de départ à l'intérieur de chaque bord : une découpe commence près d'un
 * bord pour traverser le sachet d'un seul trait, jamais au milieu. Au-delà du sachet, tout l'espace jusqu'au bord de
 * l'écran compte aussi comme départ (abscisse négative à gauche, supérieure à 1 à droite).
 */
internal const val START_ZONE_FRACTION = 0.2f

/**
 * Au-delà de cette part de la ligne, le rabat est déjà bien soulevé : revenir en arrière n'aurait plus de sens, la
 * découpe se termine d'elle-même sans que le doigt aille jusqu'à l'autre bord.
 */
internal const val CUT_AUTO_FINISH_FRACTION = 0.7f

/** Une vibration légère à chaque palier de progression. */
internal const val CUT_TICK_FRACTION = 0.15f

/** Ce que produit un mouvement du doigt pendant la découpe. */
internal enum class CutEvent { None, Tick, Lost, Completed }

/**
 * Suivi d'une découpe le long de la ligne, sans Compose pour être testé seul. Les abscisses sont en fraction de la
 * largeur du sachet (0 = bord gauche, 1 = bord droit). Le sens est fixé au départ ; ensuite la progression suit le
 * doigt, en avant comme en arrière, jusqu'à [CUT_AUTO_FINISH_FRACTION] où la découpe devient irréversible.
 */
internal class CutTracker {
    /** Vrai entre un départ accepté et la fin (découpe complète, ratée ou relâchée). */
    var isCutting: Boolean = false
        private set

    /** Part coupée de la ligne, de 0 à 1, mesurée depuis le bord de départ : la position du doigt sur la ligne. */
    var progress: Float = 0f
        private set

    /** Vrai si la découpe part du bord droit (elle va alors de droite à gauche). */
    var fromRight: Boolean = false
        private set

    /** Palier de vibration atteint, qui redescend avec le doigt pour vibrer de nouveau en repartant en avant. */
    private var tickLevel = 0

    /** Commence une découpe si [xFraction] est dans une zone de départ ; refuse sinon (milieu de la ligne). */
    fun start(xFraction: Float): Boolean {
        val fromRightEdge = when {
            xFraction <= START_ZONE_FRACTION -> false
            xFraction >= 1f - START_ZONE_FRACTION -> true
            else -> return false
        }
        fromRight = fromRightEdge
        isCutting = true
        tickLevel = 0
        progress = progressAt(xFraction)
        return true
    }

    /** Amène la découpe sous le doigt en [xFraction] ; [onLine] faux signifie que le doigt a quitté la ligne. */
    fun move(xFraction: Float, onLine: Boolean): CutEvent {
        if (!isCutting) return CutEvent.None
        if (!onLine) {
            release()
            return CutEvent.Lost
        }
        progress = progressAt(xFraction)
        if (progress >= CUT_AUTO_FINISH_FRACTION) {
            isCutting = false
            return CutEvent.Completed
        }
        val level = floor(progress / CUT_TICK_FRACTION).toInt()
        // Un palier par mouvement : un geste très rapide rattrape ses vibrations au mouvement suivant plutôt qu'en rafale
        if (level > tickLevel) {
            tickLevel++
            return CutEvent.Tick
        }
        tickLevel = level
        return CutEvent.None
    }

    /** Doigt levé ou sorti de la ligne avant le seuil : la découpe s'arrête, sa progression reste pour se refermer. */
    fun release() {
        isCutting = false
        tickLevel = 0
    }

    /** Sachet renvoyé en lévitation : tout repart de zéro. */
    fun reset() {
        release()
        progress = 0f
    }

    private fun progressAt(xFraction: Float): Float =
        (if (fromRight) 1f - xFraction else xFraction).coerceIn(0f, 1f)
}
