package com.saturne.cut.domain.tutorial

/**
 * Premier lancement (« Passer » ne saute que la partie scriptée, la partie 2 est obligatoire) ou relance volontaire
 * (« Passer » quitte tout).
 */
enum class TutorialMode { FIRST_RUN, REPLAY }

/**
 * Partie 0 ([PACKS]) : les packs de bienvenue dans l'onglet Boosters, puis l'envoi vers l'onglet Combat. Partie 1 : la partie
 * scriptée. Partie 2 : la page DECK de CinéClap et la création du deck par DECK AUTO.
 */
enum class TutorialPart { PACKS, MATCH, TOUR }

/**
 * Avancement enregistré (par nom, et par rang sur le compte) : les packs finis donnent [PACKS_DONE] ; une partie 1
 * interrompue recommence, une partie 2 interrompue reprend à son début.
 */
enum class TutorialStage { NOT_STARTED, PACKS_DONE, MATCH_DONE, DONE }

/** Onglets de l'app vus du tutoriel (l'interface y fait correspondre les siens). */
enum class ShellTab { BOOSTERS, SHOP, COLLECTION, COMBAT, PROFILE }

/** Pages de l'onglet CinéClap. */
enum class CineClapPage { DECK, BATTLE }

/** Éléments hors combat que le tutoriel montre ; l'interface les repère par un modificateur. */
enum class TutorialTarget {
    CINECLAP_DECK_TAB, CINECLAP_BATTLE_TAB,
    /** Les 12 cases du deck. */
    DECK_SLOTS,
    DECK_AUTO,
    /** Onglets Boosters et Combat de la barre de navigation. */
    BOOSTERS_TAB, COMBAT_TAB,
    /** Le sachet scellé de l'onglet Boosters. */
    SEALED_PACK,
}

/** Zone éclairée (trou du calque). Les index de salle vont de 0 à 2 ; [Placement.cardIndex] est l'index dans le deck du joueur. */
sealed interface TutorialFocus {
    data class Room(val index: Int) : TutorialFocus
    /** Les trois salles. */
    data object Rooms : TutorialFocus
    data object Hand : TutorialFocus
    /** La main et la salle où poser la carte. */
    data class Placement(val cardIndex: Int, val roomIndex: Int) : TutorialFocus
    data object EndTurn : TutorialFocus
    data object Energy : TutorialFocus
    data object TopBar : TutorialFocus
    data class Target(val target: TutorialTarget) : TutorialFocus
    /** Tout l'écran est ouvert (intro de mythique qui attend un toucher). */
    data object WholeScreen : TutorialFocus
    /** Rien n'est voilé ni bloqué hors de la barre de navigation : le joueur ouvre ses packs librement, dictaphone muet. */
    data object FreeContent : TutorialFocus
    data object None : TutorialFocus
}

/** Action du joueur sur le plateau, telle que le tutoriel la filtre. */
sealed interface TutorialAction {
    data class Select(val cardIndex: Int) : TutorialAction
    data class Place(val cardIndex: Int, val roomIndex: Int) : TutorialAction
    data object EndTurn : TutorialAction
    /** Passage à l'image suivante du déroulé (fin d'une pause, toucher d'une intro de mythique). */
    data object AdvanceFrame : TutorialAction
}

/** Camp qui frappe sur l'image du déroulé. */
enum class FrameAttack { NONE, THEIRS, MINE }

/** Image du déroulé en cours, réduite à ce que le script regarde. */
data class FrameSignal(val focusRoom: Int?, val attack: FrameAttack, val mythicIntroMine: Boolean = false)

/**
 * État du combat vu du tutoriel. [turn] : jour affiché ; [announced] : l'annonce de ce jour est passée (vrai d'office sans
 * animations) ; [resolving] : tour en cours de calcul ou de déroulé ; [endGame] : l'écran de fin est affiché.
 */
data class BattleSignal(
    val turn: Int,
    val announced: Boolean,
    val resolving: Boolean,
    val frame: FrameSignal? = null,
    val endGame: Boolean = false,
)

/**
 * État de l'app hors combat vu du tutoriel (deck observé ; le tutoriel ne le modifie que par le bouton DECK AUTO).
 * [cineClapPage] : page affichée par le hub CinéClap, null hors de l'onglet CinéClap.
 */
data class AppSignal(
    val cineClapPage: CineClapPage?,
    val deckReady: Boolean,
    val canAutoBuild: Boolean,
    /** DECK AUTO est en train de remplir le deck. */
    val autoBuilding: Boolean = false,
)

/**
 * État de la coque de l'app vu du tutoriel : onglet affiché ([tab], null tant qu'il n'est pas connu) et packs de bienvenue
 * ouverts, cartes envoyées dans la collection ([starterPacksOpened]).
 */
data class ShellSignal(val tab: ShellTab?, val starterPacksOpened: Int)

/** Ce qu'une étape d'attente guette. */
sealed interface TutorialCondition {
    /** Le jour [day] est ouvert : annonce passée, plus de déroulé en cours. */
    data class DayOpen(val day: Int) : TutorialCondition
    data object EndGame : TutorialCondition
    data class PageOpened(val page: CineClapPage) : TutorialCondition
    data object DeckReady : TutorialCondition
    /**
     * Le deck n'est pas prêt et DECK AUTO ne peut rien y faire (collection insuffisante, ou deck complet mais injouable) :
     * attendre qu'il le soit enfermerait le joueur.
     */
    data object AutoBuildUnavailable : TutorialCondition
    data class TabOpened(val tab: ShellTab) : TutorialCondition
    /** Au moins [count] packs de bienvenue ouverts. */
    data class StarterPacksOpened(val count: Int) : TutorialCondition
}

/** Image du déroulé à guetter ; un champ nul accepte toute valeur. */
data class FrameMatch(val room: Int? = null, val attack: FrameAttack? = null, val mythicIntro: Boolean = false) {
    fun matches(frame: FrameSignal): Boolean =
        (room == null || frame.focusRoom == room) && (attack == null || frame.attack == attack) &&
            (!mythicIntro || frame.mythicIntroMine)
}

/** Une étape d'une scène. */
sealed interface TutorialStep {
    val line: TutorialLine?
    val focus: TutorialFocus

    /** Explication : le jeu est gelé, « Suite » passe à l'étape suivante. */
    data class Narrate(override val line: TutorialLine, override val focus: TutorialFocus) : TutorialStep

    /** Une seule action valide, [expected] ; « Faites-le pour moi » la joue. */
    data class Do(override val line: TutorialLine, override val focus: TutorialFocus, val expected: TutorialAction) : TutorialStep

    /**
     * Attente d'un état ([condition]). [skipWhen] : l'étape est sautée si cette condition est vraie (DECK AUTO
     * impossible...). Sans [line], le dictaphone se tait.
     */
    data class Await(
        override val line: TutorialLine?,
        override val focus: TutorialFocus,
        val condition: TutorialCondition,
        val skipWhen: TutorialCondition? = null,
    ) : TutorialStep

    /**
     * Pause facultative sur une image du déroulé du jour [day] : à l'image voulue, le déroulé est retenu et [line] est dite.
     * Sans cette image (animations réduites), l'étape est sautée à la fin du déroulé. [byTouch] : l'image se quitte par son
     * propre toucher (intro de mythique), pas par « Suite ».
     */
    data class HoldFrame(
        override val line: TutorialLine,
        override val focus: TutorialFocus,
        val day: Int,
        val match: FrameMatch,
        val byTouch: Boolean = false,
    ) : TutorialStep
}

/**
 * Une scène : [number] s'affiche sur le dictaphone (« SCÈNE 3 · PRISE 1 »). [replaySteps] remplace [steps] en relance.
 * [skipWhen] : la scène est sautée en entier quand cette condition est vraie (packs déjà ouverts par un ancien joueur).
 */
data class TutorialScene(
    val number: Int,
    val title: TutorialSceneTitle,
    val part: TutorialPart,
    val steps: List<TutorialStep>,
    val replaySteps: List<TutorialStep>? = null,
    val skipWhen: TutorialCondition? = null,
) {
    fun stepsFor(mode: TutorialMode): List<TutorialStep> = if (mode == TutorialMode.REPLAY) replaySteps ?: steps else steps
}
