package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Decks de test pour les capacités des 39 mythiques (CineClap/02-regles/mythiques.md). Ce ne sont pas des decks
 * d'équilibrage : ils ne respectent pas les règles de composition, et servent à voir les capacités à l'écran.
 * Stats, années, sagas, titres et descriptions des mythes lus dans la base (`cut_database.db`) ; les personnes viennent
 * du catalogue réel ([RealCardCatalog]). Les cinq decks couvrent ensemble les 39 capacités.
 */
object MythicTestDecks {
    private fun mythic(
        dbId: Int, name: String, kind: CardKind, cost: Int, atk: Int, pv: Int, ability: MythicAbility,
        mythicTitle: String, mythicDescription: String, year: Int, sagaId: Int? = null, sagaName: String? = null,
    ) = FilmDef(
        "c$dbId", name, CardRarity.MYTHIC, cost, kind, atk, pv, sagaId, sagaName, ability, mythicTitle, mythicDescription, year,
    )

    // --- Palier 1 ---
    private val pulpFiction = mythic(
        20403, "Pulp Fiction", CardKind.MOVIE, 6, 44, 32, MythicAbility.PETIT_BUDGET,
        "Le Triomphe Indé",
        "Premier film indépendant à petit budget à remporter la Palme d'Or tout en devenant un raz-de-marée pop culture mondial.",
        1994,
    )
    private val blancheNeige = mythic(
        20418, "Blanche-Neige et les Sept Nains", CardKind.MOVIE, 5, 31, 20, MythicAbility.SEPT_NAINS,
        "Premier Long-Métrage Animé",
        "Premier film d'animation de plus d'une heure, lançant l'industrie du dessin animé au cinéma.",
        1938,
    )
    private val titanic = mythic(
        20410, "Titanic", CardKind.MOVIE, 6, 50, 22, MythicAbility.CAP_DU_MILLIARD,
        "Le Cap du Milliard",
        "Premier film de l'histoire à franchir le palier symbolique du milliard de dollars au box-office mondial.",
        1997,
    )
    private val saltonSea = mythic(
        20423, "Salton Sea", CardKind.MOVIE, 3, 9, 14, MythicAbility.SANS_TRUCAGE,
        "Le Vrai Plan-Séquence",
        "Premier long-métrage de plus de 90 minutes tourné en une seule prise réelle ininterrompue, sans aucun trucage.",
        2002,
    )
    private val iLoveLucy = mythic(
        20438, "I Love Lucy", CardKind.SERIES, 3, 5, 22, MythicAbility.PUBLIC_EN_DIRECT,
        "La Formule Sitcom",
        "Première comédie tournée avec trois caméras simultanées devant un vrai public, devenue la norme télévisuelle.",
        1951,
    )
    private val pierrafeu = mythic(
        20437, "Les Pierrafeu", CardKind.SERIES, 4, 13, 24, MythicAbility.PRIME_TIME,
        "Le Cartoon du Soir",
        "Première série animée diffusée en prime time, pionnière du dessin animé familial du soir.",
        1960,
    )
    private val demineurs = mythic(
        20417, "Démineurs", CardKind.MOVIE, 5, 31, 20, MythicAbility.SACRE,
        "Première Réalisatrice Sacrée",
        "Premier film dont la réalisatrice (Kathryn Bigelow) remporte l'Oscar de la Meilleure réalisation.",
        2008,
    )
    private val twinPeaks = mythic(
        20434, "Twin Peaks", CardKind.SERIES, 5, 15, 43, MythicAbility.VISION_DAUTEUR,
        "La Série d'Auteur",
        "Première fois qu'un grand cinéaste (David Lynch) transpose une vision artistique radicale et mystique à la télévision.",
        1990,
    )
    private val deuxTours = mythic(
        20405, "Le Seigneur des anneaux : Les Deux Tours", CardKind.MOVIE, 6, 43, 32, MythicAbility.PERFORMANCE_CAPTUREE,
        "Révolution Motion Capture",
        "Premier film intégrant un personnage principal numérique (Gollum) animé en direct par le jeu d'un acteur sur le tournage.",
        2002, 119, "Le Seigneur des anneaux - Saga",
    )
    private val parrain2 = mythic(
        20406, "Le Parrain, 2e partie", CardKind.MOVIE, 6, 32, 41, MythicAbility.DEUX_ACTEURS_UN_ROLE,
        "Même Rôle, Deux Oscars",
        "Première fois qu'un même personnage (Vito Corleone) fait remporter un Oscar à deux acteurs distincts (Marlon Brando et Robert De Niro).",
        1974, 230, "Le Parrain - Saga",
    )

    // --- Palier 2 ---
    private val fantasmagorie = mythic(
        20425, "Fantasmagorie", CardKind.MOVIE, 2, 3, 14, MythicAbility.IMAGE_PAR_IMAGE,
        "Premier Dessin Animé",
        "Premier film d'animation de l'histoire réalisé image par image sur pellicule.", 1908,
    )
    private val boyhood = mythic(
        20416, "Boyhood", CardKind.MOVIE, 5, 28, 24, MythicAbility.ILS_GRANDISSENT,
        "Tourné sur 12 Ans",
        "Premier film de fiction tourné sur 12 années consécutives avec les mêmes acteurs qui grandissent et vieillissent réellement à l'écran.",
        2014,
    )
    private val breakingBad = mythic(
        20428, "Breaking Bad", CardKind.SERIES, 6, 35, 40, MythicAbility.RATTRAPAGE,
        "L'Effet Streaming",
        "Première série dont les audiences télévisées ont explosé en direct grâce au rattrapage sur Netflix, prouvant la puissance du streaming.",
        2008,
    )
    private val matrix = mythic(
        20408, "Matrix", CardKind.MOVIE, 6, 48, 27, MythicAbility.TEMPS_FIGE,
        "Le Bullet Time",
        "Premier film à figer l'action en rotation à 360° grâce à une couronne d'appareils photo synchronisés.",
        1999, 2344, "Matrix - Saga",
    )
    private val dallas = mythic(
        20440, "Dallas", CardKind.SERIES, 3, 7, 17, MythicAbility.CLIFFHANGER,
        "L'Invention du Cliffhanger",
        "Avec l'épisode mondial « Qui a tiré sur J.R. ? », la série fige définitivement la mécanique du suspense d'intersaison.",
        1978,
    )
    private val starWars2 = mythic(
        20420, "Star Wars, épisode II - L'Attaque des clones", CardKind.MOVIE, 4, 19, 16, MythicAbility.SANS_PELLICULE,
        "Tournage Tout Numérique",
        "Premier blockbuster majeur tourné intégralement avec des caméras numériques, sans aucune bobine de pellicule 35mm.",
        2002, 10, "Star Wars - Saga",
    )
    private val toyStory = mythic(
        20412, "Toy Story", CardKind.MOVIE, 6, 50, 21, MythicAbility.TROIS_DIMENSIONS,
        "Premier Film 100% 3D",
        "Premier long-métrage entièrement conçu et animé par ordinateur.",
        1995, 10194, "Toy Story - Saga",
    )
    private val racines = mythic(
        20439, "Racines", CardKind.SERIES, 3, 6, 20, MythicAbility.SAISON_EVENEMENT,
        "Première Mini-Série",
        "Premier feuilleton compact diffusé sur des soirs consécutifs, créant le concept de mini-série événementielle.", 1977,
    )
    private val ironMan = mythic(
        20411, "Iron Man", CardKind.MOVIE, 6, 50, 21, MythicAbility.SCENE_POST_GENERIQUE,
        "L'Univers Partagé",
        "Premier film à introduire une scène post-générique interconnectant plusieurs sagas de super-héros au sein d'un univers unique.",
        2008, 131292, "Iron Man - Saga",
    )
    private val theRoom = mythic(
        20426, "The Room", CardKind.MOVIE, 2, 8, 6, MythicAbility.FLOP_CULTE,
        "Le Nanar Célèbre",
        "Unique film de l'histoire devenu mondialement culte et projeté à guichets fermés spécifiquement pour sa nullité légendaire.",
        2003,
    )
    private val psychose = mythic(
        20402, "Psychose", CardKind.MOVIE, 6, 34, 40, MythicAbility.PORTE_FERMEE,
        "Séance à Heure Fixe",
        "Premier film à interdire l'entrée en salle après le début de la projection, créant la ponctualité au cinéma.",
        1960, 119674, "Psychose - Saga",
    )

    // --- Palier 3 ---
    private val squidGame = mythic(
        20430, "Squid Game", CardKind.SERIES, 6, 53, 23, MythicAbility.JEU_MORTEL,
        "Le Triomphe Non-Anglophone",
        "Première série non-anglophone de l'histoire récompensée dans les catégories majeures aux Emmy Awards.", 2021,
    )
    private val houseOfCards = mythic(
        20435, "House of Cards", CardKind.SERIES, 5, 19, 36, MythicAbility.TOUT_D_UN_COUP,
        "Le Binge-Watching",
        "Première série majeure à mettre en ligne tous ses épisodes d'un coup, brisant le rythme du rendez-vous hebdomadaire.", 2013,
    )
    private val lumiere = mythic(
        20424, "La Sortie de l'usine Lumière à Lyon", CardKind.MOVIE, 2, 5, 11, MythicAbility.RECETTE_DU_JOUR,
        "Le Premier Film",
        "Première projection publique et payante de l'histoire du cinéma.", 1895,
    )
    private val soprano = mythic(
        20433, "Les Soprano", CardKind.SERIES, 5, 17, 43, MythicAbility.DETRONER_LES_RESEAUX,
        "Le Sacre du Câble",
        "Première série d'une chaîne câblée payante (HBO) à battre les réseaux hertziens historiques aux Emmy Awards.", 1999,
    )
    private val simpson = mythic(
        20431, "Les Simpson", CardKind.SERIES, 6, 41, 29, MythicAbility.SATIRE,
        "L'Animation Adulte",
        "Première série animée pour adultes en prime time de l'ère moderne, ouvrant la voie à des décennies de satire télévisuelle.", 1989,
    )
    private val jurassicPark = mythic(
        20413, "Jurassic Park", CardKind.MOVIE, 5, 28, 30, MythicAbility.FIN_DU_STOP_MOTION,
        "Révolution Numérique",
        "Le film qui a prouvé le réalisme des images de synthèse et poussé Hollywood à délaisser la stop-motion.",
        1993, 328, "Jurassic Park - Saga",
    )
    private val friends = mythic(
        20432, "Friends", CardKind.SERIES, 5, 23, 36, MythicAbility.SALAIRE_EGAL,
        "Le Contrat Solidaire",
        "Première série dont l'ensemble des acteurs s'est ligué pour négocier un salaire strictement identique, changeant le rapport de force à Hollywood.",
        1994,
    )
    private val avatar = mythic(
        20409, "Avatar", CardKind.MOVIE, 6, 51, 22, MythicAbility.VAGUE_3D,
        "La Vague de la 3D",
        "Le film qui a contraint les cinémas du monde entier à équiper massivement leurs salles de projecteurs numériques 3D.",
        2009, 87096, "Avatar - Saga",
    )
    private val parasite = mythic(
        20404, "Parasite", CardKind.MOVIE, 6, 40, 35, MythicAbility.INFILTRATION,
        "Premier Oscar Non-Anglophone",
        "Premier film non-anglophone de l'histoire à remporter la statuette suprême du Meilleur Film.", 2019,
    )
    private val guerreDesEtoiles = mythic(
        20407, "La Guerre des étoiles", CardKind.MOVIE, 6, 48, 27, MythicAbility.PRODUITS_DERIVES,
        "L'Empire du Jouet",
        "Premier film dont les ventes de produits dérivés ont dépassé les recettes en salles, transformant l'économie des studios.",
        1977, 10, "Star Wars - Saga",
    )
    private val dentsDeLaMer = mythic(
        20414, "Les Dents de la Mer", CardKind.MOVIE, 5, 32, 25, MythicAbility.SORTIE_ESTIVALE,
        "Le Premier Blockbuster",
        "Premier film à inventer la sortie estivale massive avec campagne publicitaire télévisée nationale synchronisée.",
        1975, 2366, "Les Dents de la Mer - Saga",
    )
    private val gameOfThrones = mythic(
        20429, "Game of Thrones", CardKind.SERIES, 6, 43, 33, MythicAbility.DIRECT_PLANETAIRE,
        "Diffusion Mondiale Synchro",
        "Première série diffusée à la même seconde dans plus de 170 pays pour contrer le piratage et créer un direct planétaire.", 2011,
    )

    // --- Palier 4 ---
    private val chanteurDeJazz = mythic(
        20427, "Le Chanteur de jazz", CardKind.MOVIE, 2, 5, 10, MythicAbility.PREMIERS_MOTS,
        "Premier Film Parlant",
        "Premier long-métrage synchronisant dialogues et chansons au son.", 1927,
    )
    private val voyageDansLaLune = mythic(
        20419, "Le Voyage dans la Lune", CardKind.MOVIE, 4, 12, 29, MythicAbility.TRUCAGE,
        "Premiers Effets Spéciaux",
        "Première utilisation de trucages visuels au service d'une histoire imaginaire.", 1902,
    )
    private val laCorde = mythic(
        20415, "La Corde", CardKind.MOVIE, 5, 21, 35, MythicAbility.RACCORD_INVISIBLE,
        "Premier Faux Plan-Séquence",
        "Premier film conçu pour donner l'illusion d'une seule prise continue grâce à des coupes masquées.", 1948,
    )
    private val blairWitch = mythic(
        20422, "Le Projet Blair Witch", CardKind.MOVIE, 4, 18, 15, MythicAbility.CASSETTE_RETROUVEE,
        "Le Phénomène Caméra au Poing",
        "Premier film d'horreur vendu au public comme une authentique cassette retrouvée via une campagne web pionnière.",
        1999, 64750, "Le Projet Blair Witch - Saga",
    )
    private val bandersnatch = mythic(
        20421, "Black Mirror: Bandersnatch", CardKind.MOVIE, 4, 18, 16, MythicAbility.CHOISIS_TON_HISTOIRE,
        "L'Épisode Interactif",
        "Premier épisode télévisuel grand public où les choix du spectateur dictent le scénario avec la télécommande.", 2018,
    )
    private val vingtQuatreHeures = mythic(
        20436, "24 heures chrono", CardKind.SERIES, 4, 12, 29, MythicAbility.CHAQUE_SECONDE_COMPTE,
        "Le Temps Réel",
        "Première fiction où chaque saison raconte 24 heures d'action à raison d'une heure de vie par épisode.", 2001,
    )

    /** Personnes du catalogue réel : deux acteurs (Clooney, Berry) et deux réalisateurs (Schumacher, Lee). */
    private val persons: List<CardDef> = listOf("george-clooney", "halle-berry", "joel-schumacher", "ang-lee").map(RealCardCatalog::card)

    /** Huit mythiques dont Démineurs et Twin Peaks, qui profitent des réalisateurs de la liste. */
    private val films: List<CardDef> = listOf(pulpFiction, blancheNeige, titanic, saltonSea, iLoveLucy, pierrafeu, demineurs, twinPeaks)

    /** Huit mythiques dont Les Deux Tours et Le Parrain 2, qui profitent des acteurs de la liste. */
    private val personsDecks: List<CardDef> = listOf(deuxTours, parrain2, demineurs, twinPeaks, pulpFiction, titanic, blancheNeige, saltonSea)

    private val tier2: List<CardDef> = listOf(
        fantasmagorie, boyhood, breakingBad, matrix, dallas, starWars2, toyStory, racines, ironMan, theRoom, psychose,
        RealCardCatalog.card("george-clooney"),
    )

    private val tier3: List<CardDef> = listOf(
        squidGame, houseOfCards, lumiere, soprano, simpson, jurassicPark, friends, avatar, parasite, guerreDesEtoiles,
        dentsDeLaMer, gameOfThrones,
    )

    private val tier4: List<CardDef> = listOf(
        chanteurDeJazz, voyageDansLaLune, laCorde, blairWitch, bandersnatch, vingtQuatreHeures,
        matrix, squidGame, toyStory, psychose, simpson, dallas,
    )

    val all: List<NamedDeck> = listOf(
        NamedDeck(
            "test-mythiques-films", "Test · Mythiques films", 3, films + persons,
            "Capacités de palier 1 : Pulp Fiction, Blanche-Neige, Titanic, Salton Sea, I Love Lucy, Les Pierrafeu, Démineurs, Twin Peaks.",
        ),
        NamedDeck(
            "test-mythiques-acteurs", "Test · Mythiques acteurs", 3, personsDecks + persons,
            "Capacités de palier 1 qui comptent les personnes : Les Deux Tours, Le Parrain 2, Démineurs, Twin Peaks.",
        ),
        NamedDeck(
            "test-mythiques-p2", "Test · Mythiques palier 2", 3, tier2,
            "Fantasmagorie, Boyhood, Breaking Bad, Matrix, Dallas, Star Wars II, Toy Story, Racines, Iron Man, The Room, Psychose et George Clooney.",
        ),
        NamedDeck(
            "test-mythiques-p3", "Test · Mythiques palier 3", 3, tier3,
            "Squid Game, House of Cards, Sortie Lumière, Soprano, Simpson, Jurassic Park, Friends, Avatar, Parasite, La Guerre des étoiles, Dents de la Mer, Game of Thrones.",
        ),
        NamedDeck(
            "test-mythiques-p4", "Test · Mythiques palier 4", 3, tier4,
            "Chanteur de jazz, Voyage dans la Lune, La Corde, Blair Witch, Bandersnatch, 24 heures chrono, plus Matrix, Squid Game, Toy Story, Psychose, Simpson, Dallas.",
        ),
    )
}
