package com.saturne.cut.domain.tutorial

/** Où l'avancement du tutoriel est gardé (préférences de l'appareil dans l'app, mémoire dans les tests). */
interface TutorialStageStore {
    var stage: TutorialStage

    /** Packs de bienvenue déjà coupés (leurs cartes sont dans la collection). */
    val starterPacksOpened: Int
}
