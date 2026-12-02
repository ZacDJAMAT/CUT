package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Description d'une carte réelle avant calcul : [dbId] est l'identifiant de la ligne dans `cut_database.db`
 * (et dans `cards-export.csv`), [links] les ids des films et séries du catalogue où la personne a réellement joué
 * ou qu'elle a réalisés.
 */
internal data class RealCardSource(
    val id: String,
    val dbId: Int,
    val name: String,
    val kind: CardKind,
    val rarity: CardRarity,
    val links: Set<String> = emptySet(),
)

/**
 * Catalogue de vraies œuvres et de vraies personnes pour l'écran de test. CineClap/03-stats/calcul-stats.md.
 * Les raretés sont celles de la base ; les stats (coût, ATK, PV, bonus) viennent de [RealCardStats], calculées par
 * [com.saturne.cut.domain.battle.stats.CardStatsFormula] (variante prudente). La base ne distingue pas acteur et
 * réalisateur : le rôle est assigné à la main d'après la réalité (commentaire sur chaque personne).
 */
object RealCardCatalog {
    private fun film(id: String, dbId: Int, name: String, rarity: CardRarity) =
        RealCardSource(id, dbId, name, CardKind.MOVIE, rarity)

    private fun series(id: String, dbId: Int, name: String, rarity: CardRarity) =
        RealCardSource(id, dbId, name, CardKind.SERIES, rarity)

    private fun actor(id: String, dbId: Int, name: String, rarity: CardRarity, vararg links: String) =
        RealCardSource(id, dbId, name, CardKind.ACTOR, rarity, links.toSet())

    private fun director(id: String, dbId: Int, name: String, rarity: CardRarity, vararg links: String) =
        RealCardSource(id, dbId, name, CardKind.DIRECTOR, rarity, links.toSet())

    private val C = CardRarity.COMMON
    private val R = CardRarity.RARE
    private val E = CardRarity.EPIC
    private val L = CardRarity.LEGENDARY

    /** Cartes saisies à la main (avec leurs liens de casting réels) ; les cartes des decks d'équilibrage s'y ajoutent dans [sources]. */
    internal val baseSources: List<RealCardSource> = listOf(
        // Films
        film("batman-robin", 6532, "Batman & Robin", C),
        film("catwoman", 6103, "Catwoman", C),
        film("speed-2", 7036, "Speed 2 : Cap sur le danger", C),
        film("batman-forever", 985, "Batman Forever", C),
        film("hulk", 583, "Hulk", C),
        film("green-lantern", 2342, "Green Lantern", C),
        film("independence-day-resurgence", 1760, "Independence Day : Resurgence", C),
        film("suicide-squad", 12723, "Suicide Squad", R),
        film("jurassic-world-fallen-kingdom", 11797, "Jurassic World : Fallen Kingdom", R),
        film("spectre", 11798, "Spectre", R),
        film("terminator-genisys", 13817, "Terminator Genisys", R),
        film("independence-day", 18446, "Independence Day", E),
        film("matrix-revolutions", 18652, "Matrix Revolutions", E),
        film("man-of-steel", 18610, "Man of Steel", E),
        film("casino", 17873, "Casino", E),
        film("terminator", 20110, "Terminator", L),
        film("inception", 19912, "Inception", L),
        film("interstellar", 19910, "Interstellar", L),
        film("thor", 18283, "Thor", E), // film d'Anthony Hopkins (liens de casting)
        // Séries
        series("she-hulk", 16462, "She-Hulk : Avocate", R),
        series("arrow", 15483, "Arrow", R),
        series("under-the-dome", 15466, "Under the Dome", R),
        series("star-trek-discovery", 15900, "Star Trek: Discovery", R),
        series("once-upon-a-time", 15453, "Once Upon a Time", R),
        series("obi-wan-kenobi", 15625, "Obi-Wan Kenobi", R),
        series("supergirl", 19342, "Supergirl", E),
        series("big-bang-theory", 20248, "The Big Bang Theory", L),
        // Les films et séries des 5 decks d'équilibrage sont dans [RealBalanceDeckData] (fichier généré).
        // Réalisateurs
        director("joel-schumacher", 9352, "Joel Schumacher", C, "batman-forever", "batman-robin"), // réalisateur des deux Batman
        director("ang-lee", 17261, "Ang Lee", R, "hulk", "chevauchee-avec-le-diable-5715", "un-jour-dans-la-vie-de-billy-lyn-4107"), // réalisateur de Hulk (2003)
        director("roland-emmerich", 9310, "Roland Emmerich", C, "independence-day", "independence-day-resurgence", "le-jour-d-apres-11856", "midway-12290"), // réalisateur des deux Independence Day
        director("david-ayer", 17650, "David Ayer", R, "suicide-squad", "au-bout-de-la-nuit-14068"), // réalisateur de Suicide Squad
        director("zack-snyder", 16522, "Zack Snyder", R, "man-of-steel"), // réalisateur de Man of Steel
        director("lana-wachowski", 16861, "Lana Wachowski", R, "matrix-revolutions"), // co-réalisatrice de Matrix Revolutions
        // Acteurs
        actor("george-clooney", 16579, "George Clooney", R, "batman-robin"), // Batman dans Batman & Robin
        actor("halle-berry", 16976, "Halle Berry", R, "catwoman", "kings-7615"), // rôle-titre de Catwoman, et Kings
        actor("sandra-bullock", 16554, "Sandra Bullock", R, "speed-2"), // Annie dans Speed 2
        actor("bryce-dallas-howard", 16940, "Bryce Dallas Howard", R, "jurassic-world-fallen-kingdom"), // Claire dans Fallen Kingdom
        actor("val-kilmer", 16844, "Val Kilmer", R, "batman-forever"), // Batman dans Batman Forever
        actor("arnold-schwarzenegger", 19704, "Arnold Schwarzenegger", E, "terminator", "terminator-genisys", "batman-robin", "maggie-4557"), // Terminator x2, Mr. Freeze
        actor("david-ramsey", 9952, "David Ramsey", C, "arrow"), // John Diggle dans Arrow
        actor("dean-norris", 9300, "Dean Norris", C, "under-the-dome"), // Big Jim dans Under the Dome
        actor("mike-vogel", 10675, "Mike Vogel", C, "under-the-dome"), // Dale Barbara dans Under the Dome
        actor("melissa-benoist", 10393, "Melissa Benoist", C, "supergirl"), // rôle-titre de Supergirl
        // Acteurs de coût 4 : la 4e case des personnes des decks d'équilibrage
        actor("bruce-willis", 19455, "Bruce Willis", E, "wire-room-7190"),
        actor("keanu-reeves", 19483, "Keanu Reeves", E, "matrix-revolutions", "au-bout-de-la-nuit-14068", "the-bad-batch-5742"),
        actor("liam-neeson", 19569, "Liam Neeson", E, "made-in-italy-6057", "un-flic-a-chicago-6470"),
        actor("woody-harrelson", 19538, "Woody Harrelson", E, "midway-12290", "sexe-entre-amis-11987", "the-electric-state-14413"),
        actor("anthony-hopkins", 19497, "Anthony Hopkins", E, "thor"),
    )

    /** Toutes les sources : les cartes saisies à la main, puis celles des decks d'équilibrage (fichier généré). */
    internal val sources: List<RealCardSource> by lazy { baseSources + RealBalanceDeckData.sources }

    private fun build(s: RealCardSource): CardDef {
        val st = requireNotNull(RealCardStats.byId[s.id]) { "stats absentes pour ${s.id} : relancer RealCardStatsGeneratorTest" }
        return if (s.kind.isPerson) PersonDef(s.id, s.name, s.rarity, st.cost, s.kind, st.bonus, s.links)
        else FilmDef(s.id, s.name, s.rarity, st.cost, s.kind, st.atk, st.pv)
    }

    /** Toutes les cartes du catalogue (calculées au premier accès). */
    val all: List<CardDef> by lazy { sources.map(::build) }

    private val byId: Map<String, CardDef> by lazy { all.associateBy { it.id } }

    fun find(id: String): CardDef? = byId[id]

    fun card(id: String): CardDef = requireNotNull(byId[id]) { "carte réelle inconnue : $id" }

    fun film(id: String): FilmDef = card(id) as FilmDef

    fun person(id: String): PersonDef = card(id) as PersonDef
}
