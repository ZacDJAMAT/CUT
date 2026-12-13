package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.tutorial.TutorialStage

/**
 * Packs de départ du premier lancement : toujours les mêmes cartes (identifiants du catalogue), tirage hors moteur.
 *
 * Ensemble, ils suffisent à `DeckBuilder.canComplete` pour un premier deck de [com.saturne.cut.domain.deck.DeckStructure.SIZE]
 * cartes : 10 films (coûts 1, 1, 2, 2, 2, 3, 3, 3, 4, 4) et 5 personnes (coûts 1, 3, 3, 3, 4, dont 2 réalisateurs), soit de quoi
 * remplir chaque case avec du choix. Une seule légendaire, The Whale, ferme le dernier pack.
 * Chaque pack est rangé par rareté croissante par le ViewModel, comme un pack ordinaire.
 */
object StarterPacks {
    val PACKS: List<List<Int>> = listOf(
        listOf(3896, 3897, 1, 13565, 18446),
        listOf(3, 10452, 11746, 16519, 19679),
        listOf(11749, 17869, 19454, 19695, 20184),
    )

    val COUNT: Int = PACKS.size

    /**
     * Les packs de départ sont dus, dès la première ouverture de l'app, tant que le tutoriel n'a pas commencé et qu'ils ne sont pas tous ouverts ([opened]).
     * Un tutoriel déjà entamé ou fini n'en redonne jamais : on n'offre pas deux fois les mêmes cartes.
     */
    fun isDue(stage: TutorialStage, opened: Int): Boolean = stage == TutorialStage.NOT_STARTED && opened < COUNT
}
