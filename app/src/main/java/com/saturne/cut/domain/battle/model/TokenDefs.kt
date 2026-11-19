package com.saturne.cut.domain.battle.model

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Jetons créés par les capacités mythiques (mythiques.md). */
object TokenDefs {
    /** Id de saga Star Wars dans la base : les Figurines gardent la saga de La Guerre des étoiles. */
    const val STAR_WARS_SAGA_ID = 10

    /** Produits dérivés : jeton allié, de la saga Star Wars. */
    val FIGURINE = FilmDef(
        "token-figurine", "Figurine", CardRarity.COMMON, 0, CardKind.MOVIE, 3, 5, STAR_WARS_SAGA_ID, "Star Wars",
    )

    /** Infiltration : carte flop qui occupe un siège (créée déjà flop). */
    val NAVET = FilmDef("token-navet", "Navet", CardRarity.COMMON, 0, CardKind.MOVIE, 0, 0)

    fun isToken(def: CardDef): Boolean = def === FIGURINE || def === NAVET
}
