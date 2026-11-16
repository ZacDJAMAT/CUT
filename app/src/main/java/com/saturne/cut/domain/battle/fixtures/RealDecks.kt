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

    /**
     * Les 5 decks d'équilibrage, tous palier 1. Même gabarit : 2 réalisateurs (coût 2) + 2 acteurs (coût 3), tous liés
     * à un film de leur deck (bonus doublé), et 8 films à 2 de coût 1, 3 de coût 2, 3 de coût 3. Ainsi le coût total
     * est identique et seules les stats des films et les liens distinguent les decks.
     */
    val all: List<NamedDeck> by lazy {
        listOf(
            NamedDeck(
                "batman", "Batman", 1,
                deck(
                    "batman-robin", "catwoman", "batman-forever", "hulk", "green-lantern", "suicide-squad", "under-the-dome", "obi-wan-kenobi",
                    "joel-schumacher", "david-ayer", "george-clooney", "val-kilmer",
                ),
            ),
            NamedDeck(
                "blockbusters", "Blockbusters", 1,
                deck(
                    "speed-2", "catwoman", "hulk", "independence-day-resurgence", "green-lantern", "jurassic-world-fallen-kingdom", "star-trek-discovery", "once-upon-a-time",
                    "ang-lee", "roland-emmerich", "sandra-bullock", "bryce-dallas-howard",
                ),
            ),
            NamedDeck(
                "series", "Petit écran", 1,
                deck(
                    "catwoman", "batman-robin", "independence-day-resurgence", "batman-forever", "she-hulk", "arrow", "under-the-dome", "obi-wan-kenobi",
                    "joel-schumacher", "roland-emmerich", "halle-berry", "george-clooney",
                ),
            ),
            NamedDeck(
                "chaos", "Chaos", 1,
                deck(
                    "speed-2", "batman-robin", "hulk", "batman-forever", "she-hulk", "suicide-squad", "spectre", "once-upon-a-time",
                    "david-ayer", "ang-lee", "val-kilmer", "george-clooney",
                ),
            ),
            NamedDeck(
                "mosaique", "Mosaïque", 1,
                deck(
                    "speed-2", "batman-robin", "independence-day-resurgence", "terminator-genisys", "green-lantern", "jurassic-world-fallen-kingdom", "arrow", "star-trek-discovery",
                    "joel-schumacher", "roland-emmerich", "sandra-bullock", "bryce-dallas-howard",
                ),
            ),
        )
    }
}
