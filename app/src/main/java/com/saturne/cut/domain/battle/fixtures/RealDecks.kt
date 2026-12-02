package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.CardDef

/**
 * Deck de test avec de vraies cartes. [tier] : palier dont les plafonds de rareté et de coût sont respectés
 * (CineClap/02-regles/composition-decks.md). Ce ne sont PAS les decks scriptés officiels.
 */
data class NamedDeck(val id: String, val name: String, val tier: Int, val cards: List<CardDef>, val description: String = "")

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

    private class DeckStyle(val id: String, val name: String, val description: String)

    private val balanceStyles = listOf(
        DeckStyle("muraille", "Muraille", "Des films bien notés mais peu votés : beaucoup de PV, peu d'ATK. On tient, on use l'adversaire."),
        DeckStyle("blockbusters", "Blockbusters", "Des films très votés mais moins bien notés : beaucoup d'ATK, peu de PV. On frappe fort, on tombe vite."),
        DeckStyle("equilibre", "Équilibre", "ATK et PV proches sur chaque carte : pas de point faible, pas de point fort."),
        DeckStyle("rush", "Rush", "Des frappeurs aux petits coûts, des cartes solides aux gros coûts : on attaque tôt, on tient ensuite."),
        DeckStyle("releve", "Relève", "Des cartes solides aux petits coûts pour tenir le début, des frappeurs aux gros coûts pour finir fort."),
    )

    /**
     * Les 5 decks d'équilibrage, au coût maximum de chaque case de la structure de deck : films 1-1-2-2-3-3-4-5 (1 légendaire,
     * 1 épique) et personnes 3-3-5-5 (2 légendaires), soit les plafonds de rareté du palier 5, sans mythique. Même courbe de
     * coûts pour tous, donc ils diffèrent par le **profil** de leurs films (curseur ATK/PV de `calcul-stats.md` section 3) et non
     * par leur puissance. Les films viennent de la base : choisis par `DeckSearchTest`, qui rapproche les taux de victoire
     * de 50 % (salles neutres et salles à effet), et écrits dans [RealBalanceDeckData] (fichier généré : relancer la recherche
     * plutôt que d'éditer à la main). Chaque deck a au moins 2 films liés à une de ses personnes (liens de casting réels de
     * la base), donc le casting joue : la recherche tient ces liens compte (`DeckSearchTest`, `MIN_LINKS`).
     * Niveau mesuré par `RealDecksMatrixTest`, garanti par `RealDecksBalanceTest`.
     */
    val all: List<NamedDeck> by lazy {
        balanceStyles.map { s ->
            NamedDeck(s.id, s.name, 5, deck(*RealBalanceDeckData.deckCards.getValue(s.id).toTypedArray()), s.description)
        }
    }
}
