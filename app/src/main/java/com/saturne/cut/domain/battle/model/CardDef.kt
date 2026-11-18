package com.saturne.cut.domain.battle.model

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Définition d'une carte de combat (immuable). CineClap/03-stats/calcul-stats.md.
 * Séparée de `CutCardModel`, qui ne porte aucune stat de combat.
 */
sealed interface CardDef {
    val id: String
    val name: String
    val rarity: CardRarity
    val cost: Int
    val kind: CardKind
}

/**
 * Film ou série : seules cartes qui attaquent, sont ciblées et peuvent flop.
 * [sagaId] : saga du film (null sans saga, et pour les séries) ; deux films de même saga se donnent un bonus
 * (regles-combat.md section 5, [SagaValues]). [sagaName] : nom de la saga, pour l'affichage seulement.
 */
data class FilmDef(
    override val id: String,
    override val name: String,
    override val rarity: CardRarity,
    override val cost: Int,
    override val kind: CardKind,
    val atk: Int,
    val pv: Int,
    val sagaId: Int? = null,
    val sagaName: String? = null,
    /** Capacité d'une carte mythique ; nulle pour les autres. */
    val ability: MythicAbility? = null,
    /** Titre et description du mythe (base de données) ; nuls pour les autres cartes. */
    val mythicTitle: String? = null,
    val mythicDescription: String? = null,
    /** Année de sortie (base de données) ; null si inconnue. Utile à Fin du stop-motion. */
    val releaseYear: Int? = null,
) : CardDef {
    init {
        require(!kind.isPerson) { "FilmDef doit être un film ou une série : $kind" }
    }
}

/**
 * Acteur (bonus d'ATK) ou réalisateur (bonus de PV). Immortelle, non ciblable.
 * [castingLinks] : ids des [FilmDef] avec lesquels existe un lien de casting réel.
 */
data class PersonDef(
    override val id: String,
    override val name: String,
    override val rarity: CardRarity,
    override val cost: Int,
    override val kind: CardKind,
    val bonus: Int,
    val castingLinks: Set<String> = emptySet(),
) : CardDef {
    init {
        require(kind.isPerson) { "PersonDef doit être un acteur ou un réalisateur : $kind" }
    }
}

/** Exemplaire d'une carte dans une partie. Camp A : 0..11, camp B : 12..23. */
data class CardInstance(val instanceId: Int, val def: CardDef) {
    companion object {
        /** Décalage des identifiants d'instance du camp B. */
        const val SIDE_B_OFFSET = 12

        /** Premier identifiant d'instance des jetons (les vraies cartes vont de 0 à 23). */
        const val TOKEN_ID_START = 100
    }
}
