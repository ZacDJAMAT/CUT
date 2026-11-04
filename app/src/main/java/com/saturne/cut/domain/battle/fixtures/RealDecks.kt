package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.CardDef

/**
 * Deck de test avec de vraies cartes. [tier] : palier dont les plafonds de rareté et de coût sont respectés
 * (CineClap/02-regles/composition-decks.md). Ce ne sont PAS les decks scriptés officiels.
 */
data class NamedDeck(val id: String, val name: String, val tier: Int, val cards: List<CardDef>)

/**
 * Decks de 12 cartes (8 films ou séries + 4 personnes, une copie chacune) construits sur [RealCardCatalog].
 * CineClap/02-regles/composition-decks.md.
 */
object RealDecks {
    private fun deck(vararg ids: String) = ids.map { RealCardCatalog.card(it) }

    /** Palier 1 : coûts 1 à 3, communes et rares uniquement. Casting Batman, Hulk, Catwoman. */
    val PALIER_1: List<CardDef> = deck(
        "batman-robin", "catwoman", "batman-forever", "hulk", "green-lantern", "suicide-squad",
        "jurassic-world-fallen-kingdom", "spectre",
        "joel-schumacher", "ang-lee", "george-clooney", "halle-berry",
    )

    /** Courbe complète : coûts 1 à 5 (palier 3 : 3 épiques ou mieux au plus, dont 1 légendaire). */
    val FULL_CURVE: List<CardDef> = deck(
        "speed-2", "green-lantern", "independence-day-resurgence", "suicide-squad",
        "jurassic-world-fallen-kingdom", "independence-day", "casino", "inception",
        "roland-emmerich", "sandra-bullock", "bryce-dallas-howard", "david-ayer",
    )

    /** Blockbusters : Terminator, Matrix, Man of Steel, Interstellar (palier 4 : 5 épiques ou mieux, dont 2 légendaires). */
    val BLOCKBUSTERS: List<CardDef> = deck(
        "batman-robin", "batman-forever", "terminator-genisys", "matrix-revolutions", "man-of-steel", "spectre",
        "terminator", "interstellar",
        "arnold-schwarzenegger", "zack-snyder", "lana-wachowski", "val-kilmer",
    )

    /** Séries : huit séries et quatre acteurs, sans réalisateur (la base n'en a pas pour ces séries) (palier 3). */
    val SERIES: List<CardDef> = deck(
        "she-hulk", "arrow", "under-the-dome", "supergirl", "star-trek-discovery", "once-upon-a-time",
        "obi-wan-kenobi", "big-bang-theory",
        "david-ramsey", "dean-norris", "mike-vogel", "melissa-benoist",
    )

    val all: List<NamedDeck> by lazy {
        listOf(
            NamedDeck("palier-1", "Palier 1", 1, PALIER_1),
            NamedDeck("courbe-complete", "Courbe complète", 3, FULL_CURVE),
            NamedDeck("blockbusters", "Blockbusters", 4, BLOCKBUSTERS),
            NamedDeck("series", "Séries", 3, SERIES),
        )
    }
}
