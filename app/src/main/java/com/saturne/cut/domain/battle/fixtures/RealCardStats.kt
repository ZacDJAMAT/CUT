package com.saturne.cut.domain.battle.fixtures

/** Stats stockées d'une carte réelle. Pour un film : [atk]/[pv] ; pour une personne : [bonus] (ATK si acteur, PV si réalisateur). */
internal data class StoredStats(val cost: Int, val atk: Int, val pv: Int, val bonus: Int)

/**
 * Stats figées des cartes de [RealCardCatalog], produites par `RealCardStatsGeneratorTest` à partir de la formule
 * « variante prudente » et de l'export de la base. Fichier généré : ne pas modifier à la main.
 */
internal object RealCardStats {
    val byId: Map<String, StoredStats> = mapOf(
        "batman-robin" to StoredStats(cost = 1, atk = 3, pv = 7, bonus = 0),
        "catwoman" to StoredStats(cost = 1, atk = 3, pv = 7, bonus = 0),
        "speed-2" to StoredStats(cost = 1, atk = 2, pv = 6, bonus = 0),
        "batman-forever" to StoredStats(cost = 2, atk = 4, pv = 10, bonus = 0),
        "hulk" to StoredStats(cost = 2, atk = 4, pv = 11, bonus = 0),
        "green-lantern" to StoredStats(cost = 2, atk = 4, pv = 10, bonus = 0),
        "independence-day-resurgence" to StoredStats(cost = 2, atk = 4, pv = 10, bonus = 0),
        "suicide-squad" to StoredStats(cost = 3, atk = 6, pv = 15, bonus = 0),
        "jurassic-world-fallen-kingdom" to StoredStats(cost = 3, atk = 7, pv = 17, bonus = 0),
        "spectre" to StoredStats(cost = 3, atk = 7, pv = 17, bonus = 0),
        "terminator-genisys" to StoredStats(cost = 2, atk = 5, pv = 12, bonus = 0),
        "independence-day" to StoredStats(cost = 3, atk = 7, pv = 18, bonus = 0),
        "matrix-revolutions" to StoredStats(cost = 3, atk = 7, pv = 18, bonus = 0),
        "man-of-steel" to StoredStats(cost = 3, atk = 7, pv = 18, bonus = 0),
        "casino" to StoredStats(cost = 4, atk = 8, pv = 36, bonus = 0),
        "terminator" to StoredStats(cost = 4, atk = 12, pv = 25, bonus = 0),
        "inception" to StoredStats(cost = 5, atk = 17, pv = 31, bonus = 0),
        "interstellar" to StoredStats(cost = 5, atk = 16, pv = 35, bonus = 0),
        "she-hulk" to StoredStats(cost = 2, atk = 4, pv = 11, bonus = 0),
        "arrow" to StoredStats(cost = 3, atk = 6, pv = 17, bonus = 0),
        "under-the-dome" to StoredStats(cost = 3, atk = 6, pv = 18, bonus = 0),
        "star-trek-discovery" to StoredStats(cost = 3, atk = 5, pv = 15, bonus = 0),
        "once-upon-a-time" to StoredStats(cost = 3, atk = 5, pv = 24, bonus = 0),
        "obi-wan-kenobi" to StoredStats(cost = 3, atk = 6, pv = 17, bonus = 0),
        "supergirl" to StoredStats(cost = 3, atk = 6, pv = 21, bonus = 0),
        "big-bang-theory" to StoredStats(cost = 4, atk = 10, pv = 32, bonus = 0),
        "joel-schumacher" to StoredStats(cost = 2, atk = 0, pv = 0, bonus = 5),
        "ang-lee" to StoredStats(cost = 2, atk = 0, pv = 0, bonus = 5),
        "roland-emmerich" to StoredStats(cost = 2, atk = 0, pv = 0, bonus = 5),
        "david-ayer" to StoredStats(cost = 2, atk = 0, pv = 0, bonus = 5),
        "zack-snyder" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 6),
        "lana-wachowski" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 6),
        "george-clooney" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 5),
        "halle-berry" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 4),
        "sandra-bullock" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 5),
        "bryce-dallas-howard" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 4),
        "val-kilmer" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 4),
        "arnold-schwarzenegger" to StoredStats(cost = 3, atk = 0, pv = 0, bonus = 5),
        "david-ramsey" to StoredStats(cost = 2, atk = 0, pv = 0, bonus = 4),
        "dean-norris" to StoredStats(cost = 2, atk = 0, pv = 0, bonus = 5),
        "mike-vogel" to StoredStats(cost = 1, atk = 0, pv = 0, bonus = 2),
        "melissa-benoist" to StoredStats(cost = 2, atk = 0, pv = 0, bonus = 4),
    )
}
