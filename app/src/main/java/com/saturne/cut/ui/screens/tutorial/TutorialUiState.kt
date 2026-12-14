package com.saturne.cut.ui.screens.tutorial

import androidx.compose.runtime.Immutable
import com.saturne.cut.domain.tutorial.TutorialAction
import com.saturne.cut.domain.tutorial.TutorialCondition
import com.saturne.cut.domain.tutorial.TutorialFocus
import com.saturne.cut.domain.tutorial.TutorialLine
import com.saturne.cut.domain.tutorial.TutorialMode
import com.saturne.cut.domain.tutorial.TutorialPart
import com.saturne.cut.domain.tutorial.TutorialSceneTitle
import com.saturne.cut.domain.tutorial.ShellTab

/**
 * État du tutoriel pour l'interface. [run] change à chaque lancement : la partie scriptée repart d'un combat neuf.
 * [lineKey] change à chaque étape, même quand la réplique est la même : le texte se retape.
 */
@Immutable
data class TutorialUiState(
    val active: Boolean = false,
    val mode: TutorialMode = TutorialMode.FIRST_RUN,
    val part: TutorialPart = TutorialPart.MATCH,
    val run: Int = 0,
    val sceneNumber: Int = 0,
    val sceneTitle: TutorialSceneTitle? = null,
    /** Null : le dictaphone se tait (attente d'une annonce, d'un déroulé). */
    val line: TutorialLine? = null,
    val lineKey: Int = 0,
    val focus: TutorialFocus = TutorialFocus.None,
    /** « Suite » attendu. */
    val awaitsNarration: Boolean = false,
    /** Explication en cours : le plateau est figé. */
    val freezeBoard: Boolean = false,
    val canSkip: Boolean = false,
    /** Action attendue (une seule) : « Faites-le pour moi » la joue. Null hors d'une étape d'action. */
    val expected: TutorialAction? = null,
    /** Le passage à l'image suivante du déroulé est libre (sinon il est retenu jusqu'à « Suite »). */
    val advanceAllowed: Boolean = true,
    /** Packs et partie 2 : ce que l'étape attend du joueur (onglet, page, deck), pour « Faites-le pour moi ». Null hors d'une attente. */
    val tourGoal: TutorialCondition? = null,
) {
    /** Les packs de bienvenue (premier lancement) : onglets Boosters puis Combat. */
    val inPacks: Boolean get() = active && part == TutorialPart.PACKS

    /**
     * Seul onglet que la barre de navigation accepte, null si elle est libre : Boosters pendant les packs de bienvenue,
     * Combat quand le tutoriel y envoie le joueur.
     */
    val lockedTab: ShellTab?
        get() = when {
            !inPacks -> null
            tourGoal == TutorialCondition.TabOpened(ShellTab.COMBAT) -> ShellTab.COMBAT
            else -> ShellTab.BOOSTERS
        }

    /** Les packs de bienvenue sont demandés à l'onglet Boosters. */
    val wantsStarterPacks: Boolean get() = inPacks && mode == TutorialMode.FIRST_RUN

    /** Ouverture libre des packs : rien n'est voilé, le dictaphone se tait, seule la barre de navigation est bloquée. */
    val freeContent: Boolean get() = active && focus == TutorialFocus.FreeContent

    /** Le calque du tutoriel couvre toute l'app, barre de navigation comprise (hors partie scriptée et ouverture libre). */
    val coversApp: Boolean get() = active && part != TutorialPart.MATCH && !freeContent

    /** La partie scriptée occupe l'onglet Combat. */
    val inMatch: Boolean get() = active && part == TutorialPart.MATCH

    /** La partie 2 (page DECK de CinéClap) : son calque couvre toute l'app, barre de navigation comprise. */
    val inTour: Boolean get() = active && part == TutorialPart.TOUR
}
