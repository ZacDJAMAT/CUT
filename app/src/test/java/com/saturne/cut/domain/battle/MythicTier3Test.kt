package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.model.AbilityFizzled
import com.saturne.cut.domain.battle.model.AbilityTriggered
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatModified
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenCreated
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test

/** Capacités mythiques du palier 3 : effets « à la révélation », jetons, ATK planétaire. */
class MythicTier3Test {
    private fun myth(
        id: String, ability: MythicAbility, atk: Int = 1, pv: Int = 10, kind: CardKind = CardKind.MOVIE, year: Int? = null,
    ) = FilmDef(id, id, CardRarity.MYTHIC, 6, kind, atk, pv, ability = ability, releaseYear = year)

    private fun seatAt(id: Int, def: CardDef, placedTurn: Int = 0, damage: Int = 0) =
        SeatedCard(CardInstance(id, def), damage, false, placedTurn)

    private fun seats(st: BattleState, room: Int, side: Side) = Kit.seats(st, room, side)

    /** Tour 2 (Acte I, sans combat) : A pose la carte 0 de sa main en salle [roomIndex]. */
    private fun placeA(
        card: FilmDef, roomIndex: Int = 0, rooms: List<RoomState> = emptyList(), turn: Int = 2, deckA: List<CardInstance> = emptyList(),
        handB: List<CardInstance> = emptyList(), sink: ListSinkHelper = ListSinkHelper(), cfg: BattleConfig = Kit.config,
    ): BattleState {
        val st = Kit.state(turn, rooms, handA = listOf(Kit.card(0, card)), handB = handB, deckA = deckA, energyA = 6, energyB = 6)
        return Kit.resolve(st, Kit.plan(0 to roomIndex), cfg = cfg, sink = sink.sink)
    }

    @Test fun recetteDuJour_grantsFourEnergyNextTurn() {
        val after = placeA(myth("RJ", MythicAbility.RECETTE_DU_JOUR))
        assertEquals(4, after.playerA.bonusEnergy)
        val next = BattleEngine.beginTurn(after, Kit.config)
        assertEquals(Kit.config.energyAt(3) + 4, next.playerA.energy)
    }

    @Test fun toutDUnCoup_drawsFourCards() {
        val deck = (1..5).map { Kit.card(it, film("D$it", 1, 1)) }
        val after = placeA(myth("HC", MythicAbility.TOUT_D_UN_COUP, kind = CardKind.SERIES), deckA = deck)
        assertEquals(4, after.playerA.hand.size)
        assertEquals(1, after.playerA.deck.size)
    }

    @Test fun vague3D_boostsAllFilmsIncludingLaterOnes() {
        val after = placeA(myth("AV", MythicAbility.VAGUE_3D), roomIndex = 1)
        assertEquals(5, after.playerA.globalAtkBonus)
        // Au tour de combat suivant, un film posé plus tard profite aussi du bonus
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(5, film("F", 4, 10))), b = listOf(seatAt(12, film("X", 1, 100)))))
        val st = Kit.state(3, rooms).let { it.withPlayer(Side.A, it.playerA.copy(globalAtkBonus = 5)) }
        assertEquals(9, seats(Kit.resolve(st), 0, Side.B)[0].damage)
    }

    @Test fun jeuMortel_weakestEnemyFlops() {
        val sink = ListSinkHelper()
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, film("Big", 1, 30)), seatAt(13, film("Small", 1, 10)))))
        val after = placeA(myth("SQ", MythicAbility.JEU_MORTEL, kind = CardKind.SERIES), rooms = rooms, sink = sink)
        assertFalse(seats(after, 0, Side.B)[0].flopped)
        assertTrue(seats(after, 0, Side.B)[1].flopped)
        assertEquals(listOf(13), sink.of<CardFlopped>().map { it.instanceId })
    }

    @Test fun satire_takesElevenAtkFromEveryEnemyCardInEveryRoom_butNotFromFlopsOrAllies() {
        val flopped = SeatedCard(CardInstance(14, film("Dead", 5, 10)), 0, true, 0)
        val rooms = listOf(
            Kit.room(0, a = listOf(seatAt(5, film("Mine", 4, 10))), b = listOf(seatAt(12, film("Weak", 5, 10)), seatAt(13, film("Strong", 31, 10)))),
            Kit.room(1, b = listOf(seatAt(15, film("Other", 2, 10)), flopped)),
        )
        val sink = ListSinkHelper()
        val after = placeA(myth("SI", MythicAbility.SATIRE, kind = CardKind.SERIES), rooms = rooms, sink = sink)
        assertEquals(-11, seats(after, 0, Side.B)[0].atkMod)
        assertEquals(-11, seats(after, 0, Side.B)[1].atkMod)
        assertEquals(-11, seats(after, 1, Side.B)[0].atkMod)
        assertEquals(0, seats(after, 1, Side.B)[1].atkMod)
        assertEquals(0, seats(after, 0, Side.A)[0].atkMod)
        assertEquals(listOf(12, 13, 15), sink.of<SeatModified>().map { it.instanceId })
    }

    @Test fun detronerLesReseaux_gainsPvOnlyIfOpponentHasMoreThanOtherFilms() {
        fun soprano() = myth("SO", MythicAbility.DETRONER_LES_RESEAUX, pv = 43, kind = CardKind.SERIES)
        val rich = listOf(Kit.room(0, b = listOf(seatAt(12, film("Rich", 1, 100)))))
        assertEquals(MythicValues.SOPRANO_PV, seats(placeA(soprano(), rooms = rich), 0, Side.A)[0].pvMod)
        val ahead = listOf(Kit.room(0, a = listOf(seatAt(5, film("Strong", 1, 50))), b = listOf(seatAt(12, film("Poor", 1, 5)))))
        assertEquals(0, seats(placeA(soprano(), rooms = ahead), 0, Side.A)[1].pvMod)
        assertEquals(0, seats(placeA(soprano(), rooms = emptyList()), 0, Side.A)[0].pvMod)
    }

    @Test fun finDuStopMotion_hitsEveryRoom_harderForOldMovies() {
        fun movie(id: String, year: Int?, kind: CardKind = CardKind.MOVIE) =
            FilmDef(id, id, CardRarity.COMMON, 1, kind, 1, 90, releaseYear = year, ability = null)
        val rooms = listOf(
            Kit.room(0, b = listOf(seatAt(12, movie("Old", 1980)), seatAt(13, movie("New", 1995)))),
            Kit.room(1, b = listOf(seatAt(14, movie("OldSeries", 1980, CardKind.SERIES)), seatAt(15, movie("NoYear", null)))),
        )
        val after = placeA(myth("JP", MythicAbility.FIN_DU_STOP_MOTION, year = 1993), rooms = rooms)
        assertEquals(
            listOf(-MythicValues.JURASSIC_OLD_PV_LOSS, -MythicValues.JURASSIC_PV_LOSS),
            seats(after, 0, Side.B).map { it.pvMod },
        )
        // Les séries sont touchées aussi ; sans année connue, rien
        assertEquals(listOf(-MythicValues.JURASSIC_OLD_PV_LOSS, 0), seats(after, 1, Side.B).map { it.pvMod })
    }

    @Test fun salaireEgal_equalizesRemainingPvThenRaisesEveryone() {
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(5, film("Low", 1, 12)))))
        val after = placeA(myth("FR", MythicAbility.SALAIRE_EGAL, pv = 36, kind = CardKind.SERIES), rooms = rooms)
        val raise = MythicValues.FRIENDS_PV
        assertEquals(12 + raise, seats(after, 0, Side.A)[0].pvMod) // 12 -> 24, puis l'augmentation
        assertEquals(-12 + raise, seats(after, 0, Side.A)[1].pvMod) // 36 -> 24, puis l'augmentation
    }

    @Test fun infiltration_navetsFillFreeSeatsOnly() {
        val sink = ListSinkHelper()
        val two = placeA(myth("PA", MythicAbility.INFILTRATION), sink = sink)
        val navets = seats(two, 0, Side.B)
        assertEquals(3, navets.size)
        assertTrue(navets.all { it.flopped && it.card.def === TokenDefs.NAVET })
        assertEquals(listOf(100, 101, 102), navets.map { it.card.instanceId })
        assertEquals(103, two.nextTokenId)
        val crowded = listOf(Kit.room(0, b = listOf(seatAt(12, film("a", 1, 9)), seatAt(13, film("b", 1, 9)), seatAt(14, film("c", 1, 9)))))
        assertEquals(4, seats(placeA(myth("PA", MythicAbility.INFILTRATION), rooms = crowded), 0, Side.B).size)
    }

    @Test fun produitsDerives_figurinesKeepTheStarWarsSaga() {
        val one = listOf(Kit.room(0, a = listOf(seatAt(5, film("F", 1, 9)))))
        val two = seats(placeA(myth("SW", MythicAbility.PRODUITS_DERIVES), rooms = one), 0, Side.A)
        assertEquals(4, two.size)
        val figurines = two.filter { it.card.def === TokenDefs.FIGURINE }
        assertEquals(2, figurines.size)
        assertTrue(figurines.none { it.flopped })
        assertNull(TokenDefs.FIGURINE.sagaId)
        val crowded = listOf(Kit.room(0, a = listOf(seatAt(5, film("F", 1, 9)), seatAt(6, film("G", 1, 9)))))
        assertEquals(4, seats(placeA(myth("SW", MythicAbility.PRODUITS_DERIVES), rooms = crowded), 0, Side.A).size)
    }

    @Test fun produitsDerives_tellsTheScreenWhenTheRoomIsFull_andOnlyThen() {
        val full = listOf(Kit.room(0, a = (0..2).map { seatAt(30 + it, film("F$it", 1, 9)) }))
        val fullSink = ListSinkHelper()
        val after = seats(placeA(myth("SW", MythicAbility.PRODUITS_DERIVES), rooms = full, sink = fullSink), 0, Side.A)
        assertEquals(4, after.size)
        assertTrue(after.none { it.card.def === TokenDefs.FIGURINE })
        assertEquals(AbilityFizzled(Side.A, 0, 0), fullSink.of<AbilityFizzled>().single())
        assertTrue(fullSink.of<TokenCreated>().isEmpty())
        // Un siège libre : une seule Figurine, rien à signaler
        val oneFree = listOf(Kit.room(0, a = listOf(seatAt(5, film("F", 1, 9)), seatAt(6, film("G", 1, 9)))))
        val freeSink = ListSinkHelper()
        placeA(myth("SW", MythicAbility.PRODUITS_DERIVES), rooms = oneFree, sink = freeSink)
        assertEquals(1, freeSink.of<TokenCreated>().size)
        assertTrue(freeSink.of<AbilityFizzled>().isEmpty())
    }

    @Test fun sortieEstivale_hitsEveryEnemyRoomButNotFrozenOnes() {
        val rooms = listOf(
            Kit.room(0, b = listOf(seatAt(12, film("B0", 1, 100)))),
            Kit.room(1, a = listOf(seatAt(6, myth("MX", MythicAbility.TEMPS_FIGE), placedTurn = 2)), b = listOf(seatAt(13, film("B1", 1, 100)))),
            Kit.room(2, b = listOf(seatAt(14, film("B2", 1, 100)))),
        )
        val sink = ListSinkHelper()
        val after = placeA(myth("DM", MythicAbility.SORTIE_ESTIVALE), rooms = rooms, sink = sink)
        assertEquals(8, seats(after, 0, Side.B)[0].damage)
        assertEquals(0, seats(after, 1, Side.B)[0].damage)
        assertEquals(8, seats(after, 2, Side.B)[0].damage)
        assertTrue(sink.of<DamageDealt>().all { it.source == 0 })
    }

    @Test fun sortieEstivale_respectsArmoredCap() {
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, film("B0", 1, 100))), effect = RoomEffect.ARMORED))
        val after = placeA(myth("DM", MythicAbility.SORTIE_ESTIVALE), rooms = rooms)
        assertEquals(3, seats(after, 0, Side.B)[0].damage)
    }

    @Test fun directPlanetaire_countsInTheOtherRoomsButNotInActOne() {
        val got = myth("GOT", MythicAbility.DIRECT_PLANETAIRE, atk = 10, pv = 30, kind = CardKind.SERIES)
        val rooms = listOf(
            Kit.room(0, a = listOf(seatAt(0, got)), b = listOf(seatAt(12, film("B0", 0, 100)))),
            Kit.room(1, a = listOf(seatAt(1, film("A1", 1, 9))), b = listOf(seatAt(13, film("B1", 0, 100)))),
            Kit.room(2, b = listOf(seatAt(14, film("B2", 0, 100)))),
        )
        val after = Kit.resolve(Kit.state(3, rooms))
        assertEquals(10, seats(after, 0, Side.B)[0].damage)
        assertEquals(11, seats(after, 1, Side.B)[0].damage)
        assertEquals(10, seats(after, 2, Side.B)[0].damage)
        val actOne = Kit.resolve(Kit.state(2, rooms))
        assertEquals(0, seats(actOne, 1, Side.B)[0].damage)
    }

    @Test fun revealOrderFollowsTurnParity() {
        fun firstSide(turn: Int): Side {
            val sink = ListSinkHelper()
            val st = Kit.state(
                turn, handA = listOf(Kit.card(0, myth("RA", MythicAbility.RECETTE_DU_JOUR))),
                handB = listOf(Kit.card(12, myth("RB", MythicAbility.RECETTE_DU_JOUR))), energyA = 6, energyB = 6,
            )
            Kit.resolve(st, Kit.plan(0 to 0), Kit.plan(12 to 0), sink = sink.sink)
            return sink.of<AbilityTriggered>().first().side
        }
        assertEquals(Side.A, firstSide(3))
        assertEquals(Side.B, firstSide(4))
    }

    @Test fun abilityIsCancelledWhenItsSourceFlopsFirst() {
        val squidA = myth("SA", MythicAbility.JEU_MORTEL, pv = 5, kind = CardKind.SERIES)
        val squidB = myth("SB", MythicAbility.JEU_MORTEL, pv = 23, kind = CardKind.SERIES)
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(1, film("W", 1, 50)))))
        val st = Kit.state(
            4, rooms, handA = listOf(Kit.card(0, squidA)), handB = listOf(Kit.card(12, squidB)), energyA = 6, energyB = 6,
        )
        val after = Kit.resolve(st, Kit.plan(0 to 0), Kit.plan(12 to 0))
        assertTrue(seats(after, 0, Side.A)[1].flopped) // B passe en premier au tour pair
        assertFalse(seats(after, 0, Side.B)[0].flopped) // la capacité de A est annulée
    }

    @Test fun chaqueSeconde_attacksFirstAndKilledCardsDoNotRetaliate() {
        fun run(ability: MythicAbility?): BattleState {
            val chrono = FilmDef("C", "C", CardRarity.MYTHIC, 4, CardKind.SERIES, 10, 50, ability = ability)
            val rooms = listOf(Kit.room(0, a = listOf(seatAt(0, chrono)), b = listOf(seatAt(12, film("B", 100, 5)))))
            return Kit.resolve(Kit.state(3, rooms))
        }
        val with = run(MythicAbility.CHAQUE_SECONDE_COMPTE)
        assertTrue(seats(with, 0, Side.B)[0].flopped)
        assertEquals(0, seats(with, 0, Side.A)[0].damage)
        val without = run(null)
        assertEquals(50, seats(without, 0, Side.A)[0].damage)
    }

    @Test fun chaqueSeconde_bothSidesStaySimultaneous() {
        val a = FilmDef("CA", "CA", CardRarity.MYTHIC, 4, CardKind.SERIES, 10, 50, ability = MythicAbility.CHAQUE_SECONDE_COMPTE)
        val b = FilmDef("CB", "CB", CardRarity.MYTHIC, 4, CardKind.SERIES, 100, 5, ability = MythicAbility.CHAQUE_SECONDE_COMPTE)
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(0, a)), b = listOf(seatAt(12, b))))
        val after = Kit.resolve(Kit.state(3, rooms))
        val boost = MythicValues.CHAQUE_SECONDE_ATK
        assertEquals(50, seats(after, 0, Side.A)[0].damage)
        assertEquals(5, seats(after, 0, Side.B)[0].damage)
        assertTrue(boost > 0)
    }

    /** salles.md, Combat, 4 : Grand Écran double aussi les dégâts d'une capacité. */
    @Test fun sortieEstivale_isDoubledOnBigScreen() {
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, film("B0", 1, 100))), effect = RoomEffect.BIG_SCREEN))
        val after = placeA(myth("DM", MythicAbility.SORTIE_ESTIVALE), rooms = rooms)
        assertEquals(16, seats(after, 0, Side.B)[0].damage)
    }
}
