package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Decks de test pour les capacités mythiques de palier 1 (CineClap/02-regles/mythiques.md). Ce ne sont pas des decks
 * d'équilibrage : ils ne respectent pas les règles de composition, et servent à voir les capacités à l'écran.
 * Stats, titres et descriptions des mythes lus dans la base (`cut_database.db`) ; les personnes viennent
 * du catalogue réel ([RealCardCatalog]).
 */
object MythicTestDecks {
    private fun mythic(
        dbId: Int, name: String, kind: CardKind, cost: Int, atk: Int, pv: Int, ability: MythicAbility,
        mythicTitle: String, mythicDescription: String,
    ) = FilmDef(
        "c$dbId", name, CardRarity.MYTHIC, cost, kind, atk, pv, null, null, ability, mythicTitle, mythicDescription,
    )

    private val pulpFiction = mythic(
        20403, "Pulp Fiction", CardKind.MOVIE, 6, 44, 32, MythicAbility.PETIT_BUDGET,
        "Le Triomphe Indé",
        "Premier film indépendant à petit budget à remporter la Palme d'Or tout en devenant un raz-de-marée pop culture mondial.",
    )
    private val blancheNeige = mythic(
        20418, "Blanche-Neige et les Sept Nains", CardKind.MOVIE, 5, 31, 20, MythicAbility.SEPT_NAINS,
        "Premier Long-Métrage Animé",
        "Premier film d'animation de plus d'une heure, lançant l'industrie du dessin animé au cinéma.",
    )
    private val titanic = mythic(
        20410, "Titanic", CardKind.MOVIE, 6, 50, 22, MythicAbility.CAP_DU_MILLIARD,
        "Le Cap du Milliard",
        "Premier film de l'histoire à franchir le palier symbolique du milliard de dollars au box-office mondial.",
    )
    private val saltonSea = mythic(
        20423, "Salton Sea", CardKind.MOVIE, 3, 9, 14, MythicAbility.SANS_TRUCAGE,
        "Le Vrai Plan-Séquence",
        "Premier long-métrage de plus de 90 minutes tourné en une seule prise réelle ininterrompue, sans aucun trucage.",
    )
    private val iLoveLucy = mythic(
        20438, "I Love Lucy", CardKind.SERIES, 3, 5, 22, MythicAbility.PUBLIC_EN_DIRECT,
        "La Formule Sitcom",
        "Première comédie tournée avec trois caméras simultanées devant un vrai public, devenue la norme télévisuelle.",
    )
    private val pierrafeu = mythic(
        20437, "Les Pierrafeu", CardKind.SERIES, 4, 13, 24, MythicAbility.PRIME_TIME,
        "Le Cartoon du Soir",
        "Première série animée diffusée en prime time, pionnière du dessin animé familial du soir.",
    )
    private val demineurs = mythic(
        20417, "Démineurs", CardKind.MOVIE, 5, 31, 20, MythicAbility.SACRE,
        "Première Réalisatrice Sacrée",
        "Premier film dont la réalisatrice (Kathryn Bigelow) remporte l'Oscar de la Meilleure réalisation.",
    )
    private val twinPeaks = mythic(
        20434, "Twin Peaks", CardKind.SERIES, 5, 15, 43, MythicAbility.VISION_DAUTEUR,
        "La Série d'Auteur",
        "Première fois qu'un grand cinéaste (David Lynch) transpose une vision artistique radicale et mystique à la télévision.",
    )
    private val deuxTours = mythic(
        20405, "Le Seigneur des anneaux : Les Deux Tours", CardKind.MOVIE, 6, 43, 32, MythicAbility.PERFORMANCE_CAPTUREE,
        "Révolution Motion Capture",
        "Premier film intégrant un personnage principal numérique (Gollum) animé en direct par le jeu d'un acteur sur le tournage.",
    )
    private val parrain2 = mythic(
        20406, "Le Parrain, 2e partie", CardKind.MOVIE, 6, 32, 41, MythicAbility.DEUX_ACTEURS_UN_ROLE,
        "Même Rôle, Deux Oscars",
        "Première fois qu'un même personnage (Vito Corleone) fait remporter un Oscar à deux acteurs distincts (Marlon Brando et Robert De Niro).",
    )

    /** Personnes du catalogue réel : deux acteurs (Clooney, Berry) et deux réalisateurs (Schumacher, Lee). */
    private val persons: List<CardDef> = listOf("george-clooney", "halle-berry", "joel-schumacher", "ang-lee").map(RealCardCatalog::card)

    /** Huit mythiques dont Démineurs et Twin Peaks, qui profitent des réalisateurs de la liste. */
    private val films: List<CardDef> = listOf(pulpFiction, blancheNeige, titanic, saltonSea, iLoveLucy, pierrafeu, demineurs, twinPeaks)

    /** Huit mythiques dont Les Deux Tours et Le Parrain 2, qui profitent des acteurs de la liste. */
    private val personsDecks: List<CardDef> = listOf(deuxTours, parrain2, demineurs, twinPeaks, pulpFiction, titanic, blancheNeige, saltonSea)

    val all: List<NamedDeck> = listOf(
        NamedDeck(
            "test-mythiques-films", "Test · Mythiques films", 3, films + persons,
            "Capacités de palier 1 : Pulp Fiction, Blanche-Neige, Titanic, Salton Sea, I Love Lucy, Les Pierrafeu, Démineurs, Twin Peaks.",
        ),
        NamedDeck(
            "test-mythiques-acteurs", "Test · Mythiques acteurs", 3, personsDecks + persons,
            "Capacités de palier 1 qui comptent les personnes : Les Deux Tours, Le Parrain 2, Démineurs, Twin Peaks.",
        ),
    )
}
