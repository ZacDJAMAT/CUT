package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.model.CardKind

/**
 * Visuel d'une carte réelle : titre affiché, chemin TMDB de l'affiche (ou du portrait pour une personne), année
 * (films et séries), genre et identifiant TMDB. Données copiées de la base de l'app (`cut_database.db`).
 */
data class CardVisual(
    val title: String,
    /** Chemin TMDB relatif, commence par « / » ; à compléter avec [CardVisuals.imageUrl]. */
    val imagePath: String,
    val releaseYear: Int?,
    /** Film, série, ou rôle de la personne (même valeur que `CardDef.kind`). */
    val kind: CardKind,
    val tmdbId: Int,
)

/** Table des visuels des cartes de [RealCardCatalog], indexée par `CardDef.id`. Pure Kotlin, sans dépendance Android. */
object CardVisuals {
    private const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p/"
    const val DEFAULT_IMAGE_SIZE = "w342"

    val all: Map<String, CardVisual> = mapOf(
        "batman-robin" to CardVisual("Batman & Robin", "/rbGlp0egjL8O3BEAjNSSJ66yMMp.jpg", 1997, CardKind.MOVIE, 415),
        "catwoman" to CardVisual("Catwoman", "/k2nCH7FrNM88CV0LsJ555WZhU55.jpg", 2004, CardKind.MOVIE, 314),
        "speed-2" to CardVisual("Speed 2 : Cap sur le danger", "/rqhKm4GdFABBvYv6eDXeWiv4h7k.jpg", 1997, CardKind.MOVIE, 1639),
        "batman-forever" to CardVisual("Batman Forever", "/bDkEP97ql6BMt4BFdo41Mq0sAxF.jpg", 1995, CardKind.MOVIE, 414),
        "hulk" to CardVisual("Hulk", "/9Vdwl3KGZgnhiTCg2YnSKMyG3Vn.jpg", 2003, CardKind.MOVIE, 1927),
        "green-lantern" to CardVisual("Green Lantern", "/7MMrRbyOts9v1YHYoc7LSrz8XnQ.jpg", 2011, CardKind.MOVIE, 44912),
        "independence-day-resurgence" to CardVisual("Independence Day : Resurgence", "/dJa6uYzJ6QjjCJIspxbQl2mrjxO.jpg", 2016, CardKind.MOVIE, 47933),
        "suicide-squad" to CardVisual("Suicide Squad", "/5EmbqsAD7lBt5obT1dVwwbR5sra.jpg", 2016, CardKind.MOVIE, 297761),
        "jurassic-world-fallen-kingdom" to CardVisual("Jurassic World : Fallen Kingdom", "/oseBCjfTaA5ZaeuR3NR6rgwa3kR.jpg", 2018, CardKind.MOVIE, 351286),
        "spectre" to CardVisual("Spectre", "/AwCpcShhgRqoVPWhOzs4JiI4dlK.jpg", 2015, CardKind.MOVIE, 206647),
        "independence-day" to CardVisual("Independence Day", "/bkCauryW2TOWaEkGqyJMuJ0pRUV.jpg", 1996, CardKind.MOVIE, 602),
        "matrix-revolutions" to CardVisual("Matrix Revolutions", "/xOCeckuZDzqydvt3vLlzftZkef1.jpg", 2003, CardKind.MOVIE, 605),
        "man-of-steel" to CardVisual("Man of Steel", "/3HGq0BI0ukKr53oPiTAgOXQprzc.jpg", 2013, CardKind.MOVIE, 49521),
        "terminator-genisys" to CardVisual("Terminator Genisys", "/wt2CmiaMFQ4o8FfzERzecJN286U.jpg", 2015, CardKind.MOVIE, 87101),
        "terminator" to CardVisual("Terminator", "/oShNrYScpLBi4pyOjytPy9BerRr.jpg", 1984, CardKind.MOVIE, 218),
        "casino" to CardVisual("Casino", "/4a0I37pYcdFY6HeutalHQTGs0sl.jpg", 1995, CardKind.MOVIE, 524),
        "inception" to CardVisual("Inception", "/aej3LRUga5rhgkmRP6XMFw3ejbl.jpg", 2010, CardKind.MOVIE, 27205),
        "interstellar" to CardVisual("Interstellar", "/1pnigkWWy8W032o9TKDneBa3eVK.jpg", 2014, CardKind.MOVIE, 157336),
        "she-hulk" to CardVisual("She-Hulk : Avocate", "/poWy1hDzaIFv6UaYtFDNcNfiM2C.jpg", 2022, CardKind.SERIES, 92783),
        "arrow" to CardVisual("Arrow", "/4DVLTc7oVCzHOSmZzlDHefCKyqq.jpg", 2012, CardKind.SERIES, 1412),
        "under-the-dome" to CardVisual("Under the Dome", "/fwH0ePhd7m3swtCuFeubtR49ZTd.jpg", 2013, CardKind.SERIES, 46331),
        "supergirl" to CardVisual("Supergirl", "/90mSQajf4STPROA6H7Hh8OvyWdK.jpg", 2015, CardKind.SERIES, 62688),
        "star-trek-discovery" to CardVisual("Star Trek: Discovery", "/xwpOHgym48Ftz7fbJq5te5xoiwu.jpg", 2017, CardKind.SERIES, 67198),
        "once-upon-a-time" to CardVisual("Once Upon a Time", "/xo2rvKpbKTC8sQ6ELYssjWy2IMP.jpg", 2011, CardKind.SERIES, 39272),
        "obi-wan-kenobi" to CardVisual("Obi-Wan Kenobi", "/slX7j56s5gkuuXMYYOMHo47hFp1.jpg", 2022, CardKind.SERIES, 92830),
        "big-bang-theory" to CardVisual("The Big Bang Theory", "/kMhMKG3IVJV8HhMGK7GEY6X73bP.jpg", 2007, CardKind.SERIES, 1418),
        "joel-schumacher" to CardVisual("Joel Schumacher", "/ttXniaNjekrOBjLQpZqTv89AakA.jpg", null, CardKind.DIRECTOR, 5572),
        "ang-lee" to CardVisual("Ang Lee", "/jrmdsPZI5WT4rmOl20Gb1Y2femb.jpg", null, CardKind.DIRECTOR, 1614),
        "george-clooney" to CardVisual("George Clooney", "/dt0a7DT0SQeHb7NpURD6ifyEzsN.jpg", null, CardKind.ACTOR, 1461),
        "halle-berry" to CardVisual("Halle Berry", "/84HRDZodRCuBSpYGSc3ow8WucI4.jpg", null, CardKind.ACTOR, 4587),
        "roland-emmerich" to CardVisual("Roland Emmerich", "/miJAJBEVokNyXcd3uHzXpSnzTZG.jpg", null, CardKind.DIRECTOR, 6046),
        "sandra-bullock" to CardVisual("Sandra Bullock", "/4rfjISL3Flx16jfiusXoHbpt87X.jpg", null, CardKind.ACTOR, 18277),
        "bryce-dallas-howard" to CardVisual("Bryce Dallas Howard", "/6yhDkPXythZavS6Wk57XQ2sg5AW.jpg", null, CardKind.ACTOR, 18997),
        "david-ayer" to CardVisual("David Ayer", "/7JmWK2wg2StEc9eYjY96s7OJgb7.jpg", null, CardKind.DIRECTOR, 19769),
        "arnold-schwarzenegger" to CardVisual("Arnold Schwarzenegger", "/4jM3vsHIEQVeNFifiTAUDVAmiUo.jpg", null, CardKind.ACTOR, 1100),
        "zack-snyder" to CardVisual("Zack Snyder", "/iD0GDqkvJXDXiNEZej198hjt3Tt.jpg", null, CardKind.DIRECTOR, 15217),
        "lana-wachowski" to CardVisual("Lana Wachowski", "/4nE4ttPQBuw1virOz0LYT08c1Vm.jpg", null, CardKind.DIRECTOR, 9340),
        "val-kilmer" to CardVisual("Val Kilmer", "/j2bJH6rxZkJJt8tHsBFMOxIVZdE.jpg", null, CardKind.ACTOR, 5576),
        "david-ramsey" to CardVisual("David Ramsey", "/bZWO7WfBYI8iojTFozzqN2X3RWL.jpg", null, CardKind.ACTOR, 116774),
        "dean-norris" to CardVisual("Dean Norris", "/mKRrEbsxAX3ro700HsViFArRM7l.jpg", null, CardKind.ACTOR, 14329),
        "mike-vogel" to CardVisual("Mike Vogel", "/s85Qt8oUJZ3QnUeAmQjh5amq6R6.jpg", null, CardKind.ACTOR, 6858),
        "melissa-benoist" to CardVisual("Melissa Benoist", "/1F0fCPNhb5W0WyFe8Tszfbx1DEp.jpg", null, CardKind.ACTOR, 129104),
    ) + RealBalanceDeckData.visuals // cartes des 5 decks d'équilibrage (fichier généré)

    fun find(defId: String): CardVisual? = all[defId]

    fun of(defId: String): CardVisual = requireNotNull(all[defId]) { "visuel inconnu : $defId" }

    /** URL complète d'une image TMDB, ex. `w342` pour une affiche, `w185` pour une miniature. */
    fun imageUrl(imagePath: String, size: String = DEFAULT_IMAGE_SIZE): String = TMDB_IMAGE_BASE + size + imagePath
}
