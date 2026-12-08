package com.saturne.cut.ui.screens.tutorial

import com.saturne.cut.domain.tutorial.CineClapPage
import com.saturne.cut.domain.tutorial.TutorialCondition

/** Marge autour d'une cible : le contour doré ne mord pas sur l'élément. */
private const val TOUR_HOLE_MARGIN_DP = 4f

/**
 * En dessous de cette largeur ou hauteur visible, une cible compte comme introuvable : sortie de l'écran ou presque (grande
 * police, petit écran), elle ne laisserait au joueur qu'une fente à toucher.
 */
private const val MIN_VISIBLE_TARGET_DP = 24f

/** Ce que « Faites-le pour moi » fait pendant la partie 2. */
sealed interface TourShortcut {
    /** Ouvre la page de CinéClap (l'onglet CinéClap reste celui affiché, ou y revient). */
    data class OpenPage(val page: CineClapPage) : TourShortcut
    /** Le bouton DECK AUTO, tel quel. */
    data object AutoBuild : TourShortcut
}

/** Trous et blocage de la partie 2 (hors combat). Pur : testé par TourHolesTest. */
object TourHoles {

    /**
     * Trou d'une cible : [left]..[bottom] en pixels dans le repère racine (partie visible), ramenés au repère du calque (dont
     * le coin est en [originX], [originY], en pixels) puis en dp ([density] pixels par dp), avec une petite marge. Null quand
     * la partie visible est trop petite pour être touchée : la cible compte alors comme introuvable (voir [blockers]).
     */
    fun hole(left: Float, top: Float, right: Float, bottom: Float, originX: Float, originY: Float, density: Float): HoleRect? {
        val visible = HoleRect(
            (left - originX) / density, (top - originY) / density, (right - originX) / density, (bottom - originY) / density,
        )
        if (visible.width < MIN_VISIBLE_TARGET_DP || visible.height < MIN_VISIBLE_TARGET_DP) return null
        return visible.inflate(TOUR_HOLE_MARGIN_DP)
    }

    /**
     * Zones qui avalent les touchers. Pendant une explication, tout l'écran (le trou ne fait que montrer). Une cible voulue
     * mais introuvable (élément pas encore affiché) ne bloque rien : le joueur n'est jamais enfermé, au premier lancement
     * il n'a pas de « Passer ».
     */
    fun blockers(screen: HoleRect, hole: HoleRect?, targetWanted: Boolean, explaining: Boolean): List<HoleRect> = when {
        explaining -> listOf(screen)
        targetWanted && hole == null -> emptyList()
        else -> HoleGeometry.blockers(screen, listOfNotNull(hole))
    }

    /**
     * Réplique de repli : la cible voulue est introuvable ([holeFound] faux : hors champ en grande police ou sur petit écran)
     * et l'étape a un raccourci ([hasShortcut]). Sans elle, la consigne demanderait un geste impossible.
     */
    fun outOfSight(hasShortcut: Boolean, targetWanted: Boolean, holeFound: Boolean): Boolean =
        hasShortcut && targetWanted && !holeFound

    /** Raccourci de l'étape d'attente [goal] ; null : pas de « Faites-le pour moi ». */
    fun shortcut(goal: TutorialCondition?, canAutoBuild: Boolean): TourShortcut? = when (goal) {
        is TutorialCondition.PageOpened -> TourShortcut.OpenPage(goal.page)
        TutorialCondition.DeckReady -> if (canAutoBuild) TourShortcut.AutoBuild else null
        TutorialCondition.AutoBuildUnavailable, TutorialCondition.EndGame, is TutorialCondition.DayOpen, null -> null
    }
}
