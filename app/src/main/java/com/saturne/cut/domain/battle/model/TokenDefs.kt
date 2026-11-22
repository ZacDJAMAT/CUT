package com.saturne.cut.domain.battle.model

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Jetons créés par les capacités mythiques (mythiques.md). */
object TokenDefs {
    /** Produits dérivés : jeton allié, sans saga (décision du 2026-11-22 : plus de bonus de saga avec La Guerre des étoiles). */
    val FIGURINE = FilmDef("token-figurine", "Figurine", CardRarity.COMMON, 0, CardKind.MOVIE, 3, 5)

    /** Infiltration : carte flop qui occupe un siège (créée déjà flop). */
    val NAVET = FilmDef("token-navet", "Navet", CardRarity.COMMON, 0, CardKind.MOVIE, 0, 0)

    fun isToken(def: CardDef): Boolean = def === FIGURINE || def === NAVET
}
