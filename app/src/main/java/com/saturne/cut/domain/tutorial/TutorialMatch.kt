package com.saturne.cut.domain.tutorial

import com.saturne.cut.domain.battle.fixtures.MythicTestDecks
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealCardCatalog
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.TurnPlan

/**
 * Partie scriptée du tutoriel : decks fixes, salles imposées et graine figée. Avec [TUTORIAL_SEED], le mélange donne au
 * joueur chaque carte du script au tour où il doit la poser, et l'IA gloutonne adverse perd (vérifié par
 * `TutorialMatchScriptTest`). Toute modification d'un deck, d'une salle ou d'un plan oblige à relancer la recherche de graine.
 *
 * Les cartes du joueur sont désignées par leur index dans [playerDeck] : c'est leur identifiant d'instance dans la partie
 * (camp A), donc l'id d'affichage de la carte à l'écran.
 */
object TutorialMatch {
    /** Graine trouvée par `TutorialMatchScriptTest.searchSeed` (voir la classe). */
    const val TUTORIAL_SEED: Long = 590_676L

    // Index des cartes du joueur dans [playerDeck] (= instanceId)
    const val BATMAN_ROBIN = 0
    const val CATWOMAN = 1
    const val BATMAN_FOREVER = 2
    const val LUMIERE = 3
    const val INDEPENDENCE_DAY_RESURGENCE = 4
    const val INDEPENDENCE_DAY = 5
    const val JURASSIC_WORLD = 6
    const val CASINO = 7
    const val SCHUMACHER = 8
    const val CLOONEY = 9
    const val EMMERICH = 10
    const val HALLE_BERRY = 11

    // Salles, dans l'ordre de leur révélation (jours 1, 2 et 3)
    const val ROOM_IMAX = 0
    const val ROOM_RETROSPECTIVE = 1
    const val ROOM_BIG_SCREEN = 2

    /** Identifiants réels des sagas (base `cut_database.db`, colonne saga_id) : le catalogue réel ne les porte pas. */
    private const val SAGA_BATMAN = 120794
    private const val SAGA_INDEPENDENCE_DAY = 304378
    private const val LUMIERE_ID = "c20424"

    val config: BattleConfig = RealBattleConfig.WITH_ROOMS.copy(
        forcedRooms = listOf(RoomEffect.IMAX, RoomEffect.RETROSPECTIVE, RoomEffect.BIG_SCREEN),
    )

    private fun saga(id: String, sagaId: Int, sagaName: String): FilmDef =
        RealCardCatalog.film(id).copy(sagaId = sagaId, sagaName = sagaName)

    private val lumiere: CardDef = MythicTestDecks.all.flatMap { it.cards }.first { it.id == LUMIERE_ID }

    /** L'ordre fixe les index ci-dessus. */
    val playerDeck: NamedDeck = NamedDeck(
        id = "tutoriel-joueur", name = "Deck du tutoriel", tier = 1,
        cards = listOf(
            saga("batman-robin", SAGA_BATMAN, "Batman"),
            RealCardCatalog.card("catwoman"),
            saga("batman-forever", SAGA_BATMAN, "Batman"),
            lumiere,
            saga("independence-day-resurgence", SAGA_INDEPENDENCE_DAY, "Independence Day"),
            saga("independence-day", SAGA_INDEPENDENCE_DAY, "Independence Day"),
            RealCardCatalog.card("jurassic-world-fallen-kingdom"),
            RealCardCatalog.card("casino"),
            RealCardCatalog.card("joel-schumacher"),
            RealCardCatalog.card("george-clooney"),
            RealCardCatalog.card("roland-emmerich"),
            RealCardCatalog.card("halle-berry"),
        ),
    )

    val opponentDeck: NamedDeck = NamedDeck(
        id = "tutoriel-adversaire", name = "Adversaire du tutoriel", tier = 1,
        cards = listOf(
            "speed-2", "green-lantern", "hulk", "suicide-squad", "spectre", "she-hulk",
            "arrow", "under-the-dome", "ang-lee", "david-ayer", "sandra-bullock", "dean-norris",
        ).map(RealCardCatalog::card),
    )

    /** Poses du joueur, jour par jour (index 0 = jour 1). L'ordre des poses fixe l'ordre des sièges. */
    val placements: List<List<PlaceCard>> = listOf(
        listOf(PlaceCard(BATMAN_ROBIN, ROOM_IMAX)),
        listOf(PlaceCard(LUMIERE, ROOM_BIG_SCREEN)),
        listOf(
            PlaceCard(BATMAN_FOREVER, ROOM_IMAX),
            PlaceCard(SCHUMACHER, ROOM_IMAX),
            PlaceCard(INDEPENDENCE_DAY, ROOM_RETROSPECTIVE),
        ),
        listOf(PlaceCard(CLOONEY, ROOM_IMAX)),
        listOf(PlaceCard(EMMERICH, ROOM_RETROSPECTIVE), PlaceCard(INDEPENDENCE_DAY_RESURGENCE, ROOM_RETROSPECTIVE)),
        listOf(PlaceCard(CASINO, ROOM_BIG_SCREEN)),
    )

    /** Plan du joueur au jour [turn] (1 à 6) ; vide hors de la partie. */
    fun planFor(turn: Int): TurnPlan = TurnPlan(placements.getOrElse(turn - 1) { emptyList() })

    /** Carte attendue au jour [turn] dans la salle [roomIndex] : vrai si la pose fait partie du script de ce jour. */
    fun isScripted(turn: Int, cardIndex: Int, roomIndex: Int): Boolean =
        placements.getOrElse(turn - 1) { emptyList() }.any { it.instanceId == cardIndex && it.roomIndex == roomIndex }
}
