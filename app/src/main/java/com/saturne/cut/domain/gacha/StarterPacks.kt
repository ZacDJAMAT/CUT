package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.tutorial.TutorialStage

/** Une case d'un pack de départ : la carte est tirée au hasard parmi celles de [rarity] et [kind], de coût au plus [maxCost] s'il est donné. */
data class StarterSlot(val rarity: CardRarity, val kind: CardKind, val maxCost: Int? = null)

/**
 * Packs de départ du premier lancement : une recette par case, pas de cartes imposées ([StarterPackDraw] tire les cartes).
 *
 * Coûts du catalogue : commune 1-2, rare 2-3, épique 3-4, légendaire 4-5. Au pire des tirages, la recette donne 10 films
 * (coûts 1, 1, 2, 2, 2, 3, 3, 4, 4, 5) et 5 personnes (coûts 2, 3, 3, 3, 4, dont 2 réalisateurs) : assez pour
 * `DeckBuilder.canComplete` sur un deck vide, quelles que soient les cartes tirées. Une seule légendaire, aucune mythique,
 * pas de série (le premier deck reste lisible). Chaque pack est rangé par rareté croissante par le ViewModel.
 */
object StarterPacks {
    val PACKS: List<List<StarterSlot>> = listOf(
        listOf(
            StarterSlot(CardRarity.COMMON, CardKind.MOVIE, maxCost = 1),
            StarterSlot(CardRarity.COMMON, CardKind.MOVIE, maxCost = 1),
            StarterSlot(CardRarity.COMMON, CardKind.MOVIE, maxCost = 2),
            StarterSlot(CardRarity.RARE, CardKind.MOVIE, maxCost = 2),
            StarterSlot(CardRarity.EPIC, CardKind.MOVIE),
        ),
        listOf(
            StarterSlot(CardRarity.COMMON, CardKind.MOVIE, maxCost = 2),
            StarterSlot(CardRarity.COMMON, CardKind.DIRECTOR),
            StarterSlot(CardRarity.RARE, CardKind.MOVIE),
            StarterSlot(CardRarity.RARE, CardKind.ACTOR, maxCost = 3),
            StarterSlot(CardRarity.EPIC, CardKind.ACTOR, maxCost = 3),
        ),
        listOf(
            StarterSlot(CardRarity.RARE, CardKind.MOVIE),
            StarterSlot(CardRarity.EPIC, CardKind.MOVIE),
            StarterSlot(CardRarity.EPIC, CardKind.ACTOR),
            StarterSlot(CardRarity.EPIC, CardKind.DIRECTOR, maxCost = 3),
            StarterSlot(CardRarity.LEGENDARY, CardKind.MOVIE),
        ),
    )

    val COUNT: Int = PACKS.size

    /**
     * Les packs de départ sont dus, dès la première ouverture de l'app, tant que le tutoriel n'a pas commencé et qu'ils ne sont pas tous ouverts ([opened]).
     * Un tutoriel déjà entamé ou fini n'en redonne jamais : on n'offre pas deux fois les packs de bienvenue.
     */
    fun isDue(stage: TutorialStage, opened: Int): Boolean = stage == TutorialStage.NOT_STARTED && opened < COUNT
}
