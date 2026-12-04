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

    /** Visuels des 39 mythiques (ids de la base `c<id>`, affiches lues dans `cut_database.db`). Sans eux, la carte n'a que ses initiales. */
    private val MYTHIC_VISUALS: Map<String, CardVisual> = mapOf(
        "c20402" to CardVisual("Psychose", "/lzF8b44dAvXFagQnB1UZa2AF87q.jpg", 1960, CardKind.MOVIE, 539),
        "c20403" to CardVisual("Pulp Fiction", "/4TBdF7nFw2aKNM0gPOlDNq3v3se.jpg", 1994, CardKind.MOVIE, 680),
        "c20404" to CardVisual("Parasite", "/7hLSzZX2jROmEXz2aEoh6JKUFy2.jpg", 2019, CardKind.MOVIE, 496243),
        "c20405" to CardVisual("Le Seigneur des anneaux : Les Deux Tours", "/qVHBqQYLDRs7ESjP9q6o9iPHLWj.jpg", 2002, CardKind.MOVIE, 121),
        "c20406" to CardVisual("Le Parrain, 2e partie", "/fATmEcLwO3tTiisa8gYxhV3x4sS.jpg", 1974, CardKind.MOVIE, 240),
        "c20407" to CardVisual("La Guerre des étoiles", "/qelTNHrBSYjPvwdzsDBPVsqnNzc.jpg", 1977, CardKind.MOVIE, 11),
        "c20408" to CardVisual("Matrix", "/pEoqbqtLc4CcwDUDqxmEDSWpWTZ.jpg", 1999, CardKind.MOVIE, 603),
        "c20409" to CardVisual("Avatar", "/7N8L80OaG8EBTDdRBjGqT8PBzCM.jpg", 2009, CardKind.MOVIE, 19995),
        "c20410" to CardVisual("Titanic", "/vpsvHLkoeKUjceIMeNSqCp3xEyY.jpg", 1997, CardKind.MOVIE, 597),
        "c20411" to CardVisual("Iron Man", "/uZrsDJkn0PPnGc51fQhtCqwPPVM.jpg", 2008, CardKind.MOVIE, 1726),
        "c20412" to CardVisual("Toy Story", "/4cWLRhub0yY9VJpdw0nqoTPYyiN.jpg", 1995, CardKind.MOVIE, 862),
        "c20413" to CardVisual("Jurassic Park", "/2E2dKGPTWoyiaSzgNaer9zpP49n.jpg", 1993, CardKind.MOVIE, 329),
        "c20414" to CardVisual("Les Dents de la Mer", "/wuRf6gkX0JUJsu1MeECPubhMRdd.jpg", 1975, CardKind.MOVIE, 578),
        "c20415" to CardVisual("La Corde", "/3RPGC82EQVY3syzvD6ECeZCg39w.jpg", 1948, CardKind.MOVIE, 1580),
        "c20416" to CardVisual("Boyhood", "/mptsEv59gjAtAAuRUrERSMCFkAj.jpg", 2014, CardKind.MOVIE, 85350),
        "c20417" to CardVisual("Démineurs", "/mk9FGer03HxwLwFQeHkMiYtQi8o.jpg", 2008, CardKind.MOVIE, 12162),
        "c20418" to CardVisual("Blanche-Neige et les Sept Nains", "/pf2dhaGRYNtBgjkw24ot3AAXfPi.jpg", 1938, CardKind.MOVIE, 408),
        "c20419" to CardVisual("Le Voyage dans la Lune", "/3jD6TlobtVWK5jDUCyPGy6nEzm4.jpg", 1902, CardKind.MOVIE, 775),
        "c20420" to CardVisual("Star Wars, épisode II - L'Attaque des clones", "/3nqpcTkODCBhuKuDQJ1dtRhgTqZ.jpg", 2002, CardKind.MOVIE, 1894),
        "c20421" to CardVisual("Black Mirror: Bandersnatch", "/fR0VZ0VE598zl1lrYf7IfBqEwQ2.jpg", 2018, CardKind.MOVIE, 569547),
        "c20422" to CardVisual("Le Projet Blair Witch", "/uSx9GZIdrYv8MQtDq6eaT0kYfTY.jpg", 1999, CardKind.MOVIE, 2667),
        "c20423" to CardVisual("Salton Sea", "/wEg81IPlB3N0n7H0jT6HBH8glHO.jpg", 2002, CardKind.MOVIE, 11468),
        "c20424" to CardVisual("La Sortie de l'usine Lumière à Lyon", "/cxrOGMYOASLBgidmrhmz6jQNe5T.jpg", 1895, CardKind.MOVIE, 774),
        "c20425" to CardVisual("Fantasmagorie", "/bDlC9FuKEZgpz9rRPNHZO22ARZD.jpg", 1908, CardKind.MOVIE, 85221),
        "c20426" to CardVisual("The Room", "/9QscHN4pXj6Ja1k7e1ZT4vWDGnr.jpg", 2003, CardKind.MOVIE, 17473),
        "c20427" to CardVisual("Le Chanteur de jazz", "/pltmgXoapD0Xtm2ZqLWSpixtPqq.jpg", 1927, CardKind.MOVIE, 939),
        "c20428" to CardVisual("Breaking Bad", "/hVVxgGZFR3JaXmkstnG1IR9Qbt6.jpg", 2008, CardKind.SERIES, 1396),
        "c20429" to CardVisual("Game of Thrones", "/eRMfekBOnwyE9G0ffyEJIBOjX2n.jpg", 2011, CardKind.SERIES, 1399),
        "c20430" to CardVisual("Squid Game", "/heV89pC6pv5fz1plikfyQxYuE4L.jpg", 2021, CardKind.SERIES, 93405),
        "c20431" to CardVisual("Les Simpson", "/py1CAYqgpKKtLBdtctLIXfDYDjW.jpg", 1989, CardKind.SERIES, 456),
        "c20432" to CardVisual("Friends", "/2koX1xLkpTQM4IZebYvKysFW1Nh.jpg", 1994, CardKind.SERIES, 1668),
        "c20433" to CardVisual("Les Soprano", "/qxEIC2pMudIdnPTyfSXr0y866I8.jpg", 1999, CardKind.SERIES, 1398),
        "c20434" to CardVisual("Twin Peaks", "/4DLOp2jfHtbDUXYoKfAsPIDfeS8.jpg", 1990, CardKind.SERIES, 1920),
        "c20435" to CardVisual("House of Cards", "/hKWxWjFwnMvkWQawbhvC0Y7ygQ8.jpg", 2013, CardKind.SERIES, 1425),
        "c20436" to CardVisual("24 heures chrono", "/pez9BcRmtzaf0FMPJcgUl89gxhs.jpg", 2001, CardKind.SERIES, 1973),
        "c20437" to CardVisual("Les Pierrafeu", "/gwgJ4oU5b9LVSBQ1huVwUIAcwr.jpg", 1960, CardKind.SERIES, 1996),
        "c20438" to CardVisual("I Love Lucy", "/mPUSrFTvQqwEqTtfukxJBtkbxWj.jpg", 1951, CardKind.SERIES, 2730),
        "c20439" to CardVisual("Racines", "/ahu8LXSLi5RxjWQ9UauFWlikUKe.jpg", 1977, CardKind.SERIES, 13555),
        "c20440" to CardVisual("Dallas", "/wAtcgtkpbpUnvYgQQFUkuUqOsFc.jpg", 1978, CardKind.SERIES, 40),
    )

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
        "thor" to CardVisual("Thor", "/q8pF6s9b9veTQvxTqMDIQf9nJKi.jpg", 2011, CardKind.MOVIE, 10195),
        "keanu-reeves" to CardVisual("Keanu Reeves", "/8RZLOyYGsoRe9p44q3xin9QkMHv.jpg", null, CardKind.ACTOR, 6384),
        "liam-neeson" to CardVisual("Liam Neeson", "/sRLev3wJioBgun3ZoeAUFpkLy0D.jpg", null, CardKind.ACTOR, 3896),
        "anthony-hopkins" to CardVisual("Anthony Hopkins", "/iaf7SHSkGDpnyrDh1Jolilwk2TD.jpg", null, CardKind.ACTOR, 4173),
        "christopher-nolan" to CardVisual("Christopher Nolan", "/xuAIuYSmsUzKlUMBFGVZaWsY3DZ.jpg", null, CardKind.DIRECTOR, 525),
        "steven-spielberg" to CardVisual("Steven Spielberg", "/tZxcg19YQ3e8fJ0pOs7hjlnmmr6.jpg", null, CardKind.DIRECTOR, 488),
        "martin-scorsese" to CardVisual("Martin Scorsese", "/g3DjfKsgZQWZiw30I20hZVk1oMX.jpg", null, CardKind.DIRECTOR, 1032),
        "quentin-tarantino" to CardVisual("Quentin Tarantino", "/1gjcpAa99FAOWGnrUvHEXXsRs7o.jpg", null, CardKind.DIRECTOR, 138),
        "peter-jackson" to CardVisual("Peter Jackson", "/bNc908d59Ba8VDNr4eCcm4G1cR.jpg", null, CardKind.DIRECTOR, 108),
        "morgan-freeman" to CardVisual("Morgan Freeman", "/905k0RFzH0Kd6gx8oSxRdnr6FL.jpg", null, CardKind.ACTOR, 192),
        "samuel-l-jackson" to CardVisual("Samuel L. Jackson", "/AiAYAqwpM5xmiFrAIeQvUXDCVvo.jpg", null, CardKind.ACTOR, 2231),
        "robert-de-niro" to CardVisual("Robert De Niro", "/cT8htcckIuyI1Lqwt1CvD02ynTh.jpg", null, CardKind.ACTOR, 380),
        "leonardo-dicaprio" to CardVisual("Leonardo DiCaprio", "/wo2hJpn04vbtmh0B9utCFdsQhxM.jpg", null, CardKind.ACTOR, 6193),
        "harrison-ford" to CardVisual("Harrison Ford", "/pjBMJVPpcZK23Vt1nzr1zEBTWrP.jpg", null, CardKind.ACTOR, 3),
        "django-unchained" to CardVisual("Django Unchained", "/vRXUnWrXUgXRoX0BaEcuNMfyeQt.jpg", 2012, CardKind.MOVIE, 68718),
        "communaute-de-l-anneau" to CardVisual("Le Seigneur des anneaux : La Communauté de l'anneau", "/5OPg6M0yHr21Ovs1fni2H1xpKuF.jpg", 2001, CardKind.MOVIE, 120),
    ) + MYTHIC_VISUALS + RealBalanceDeckData.visuals // cartes des 5 decks d'équilibrage (fichier généré)

    /** Visuels des cartes des decks du joueur, lus dans la base à l'exécution. */
    private val runtime = java.util.concurrent.ConcurrentHashMap<String, CardVisual>()

    fun register(visuals: Map<String, CardVisual>) = runtime.putAll(visuals)

    fun find(defId: String): CardVisual? = all[defId] ?: runtime[defId]

    fun of(defId: String): CardVisual = requireNotNull(find(defId)) { "visuel inconnu : $defId" }

    /** URL complète d'une image TMDB, ex. `w342` pour une affiche, `w185` pour une miniature. */
    fun imageUrl(imagePath: String, size: String = DEFAULT_IMAGE_SIZE): String = TMDB_IMAGE_BASE + size + imagePath
}
