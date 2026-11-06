package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.fixtures.*
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** CineClap/02-regles/composition-decks.md (12 cartes, personnes paires, plafonds de palier) ; decks de TEST. */
class RealDecksTest {
    private val maxCostByTier = mapOf(1 to 3, 2 to 4, 3 to 5, 4 to 6, 5 to 6)
    private val maxEpicByTier = mapOf(1 to 0, 2 to 1, 3 to 3, 4 to 5, 5 to 6)
    private val maxLegendByTier = mapOf(1 to 0, 2 to 0, 3 to 1, 4 to 2, 5 to 3)
    private val statLimit = 99

    @Test fun catalogHasUniqueIdsAndResolvesEveryCard() {
        val ids = RealCardCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.size >= 30)
        assertEquals(RealCardCatalog.sources.map { it.id }, ids)
        assertTrue(RealCardCatalog.all.all { it.cost in 1..5 })
    }

    @Test fun castingLinksPointToFilmsOrSeriesOfTheCatalog() {
        for (p in RealCardCatalog.all.filterIsInstance<PersonDef>()) {
            assertTrue("${p.id} sans lien", p.castingLinks.isNotEmpty())
            for (link in p.castingLinks) assertTrue("${p.id} -> $link", RealCardCatalog.find(link) is FilmDef)
        }
    }

    @Test fun everyCardHasVisualConsistentWithItsDefinition() {
        for (def in RealCardCatalog.all) {
            val v = CardVisuals.find(def.id)
            assertNotNull("visuel manquant : ${def.id}", v)
            assertEquals(def.kind, v!!.kind)
            assertTrue(v.title.isNotBlank())
            assertTrue(v.imagePath.startsWith("/"))
            assertEquals(def.kind.isPerson, v.releaseYear == null)
        }
        assertEquals(RealCardCatalog.all.map { it.id }.toSet(), CardVisuals.all.keys)
    }

    @Test fun decksAreValid() {
        assertTrue(RealDecks.all.size >= 3)
        for (d in RealDecks.all) {
            val cards = d.cards
            assertEquals(d.name, 12, cards.size)
            assertEquals(d.name, 12, cards.map { it.id }.toSet().size)
            val persons = cards.count { it.kind.isPerson }
            assertEquals(d.name, 4, persons)
            assertEquals(0, persons % 2)
            assertEquals(d.name, 8, cards.count { it is FilmDef })
            for (c in cards) {
                if (c is FilmDef) { assertTrue(c.atk <= statLimit); assertTrue(c.pv <= statLimit) }
                if (c is PersonDef) assertTrue(c.bonus <= statLimit)
                assertNotNull("visuel manquant : ${c.id}", CardVisuals.find(c.id))
            }
        }
    }

    @Test fun decksRespectTierCaps() {
        for (d in RealDecks.all) {
            assertTrue("${d.name} : coût max", d.cards.all { it.cost <= maxCostByTier.getValue(d.tier) })
            assertTrue("${d.name} : épiques", d.cards.count { it.rarity >= CardRarity.EPIC } <= maxEpicByTier.getValue(d.tier))
            assertTrue("${d.name} : légendaires", d.cards.count { it.rarity >= CardRarity.LEGENDARY } <= maxLegendByTier.getValue(d.tier))
            assertTrue("${d.name} : mythiques", d.cards.none { it.rarity == CardRarity.MYTHIC })
        }
        assertTrue(RealDecks.PALIER_1.all { it.cost <= 3 && it.rarity <= CardRarity.RARE })
    }

    /** Les 5 decks d'équilibrage partent du même niveau : même palier et même courbe de coûts (donc même coût total). */
    @Test fun fiveBalancedDecksShareTierAndCostCurve() {
        assertEquals(5, RealDecks.all.size)
        assertEquals(RealDecks.all.size, RealDecks.all.map { it.id }.toSet().size)
        assertTrue(RealDecks.all.all { it.tier == 1 })
        val curves = RealDecks.all.map { d -> d.cards.groupingBy { it.cost }.eachCount() }
        assertEquals(1, curves.toSet().size)
        assertEquals(mapOf(1 to 2, 2 to 5, 3 to 5), curves.first())
    }

    @Test fun decksHaveEffectiveCastingLinks() {
        for (d in RealDecks.all) {
            val filmIds = d.cards.filterIsInstance<FilmDef>().map { it.id }.toSet()
            val linked = d.cards.filterIsInstance<PersonDef>().count { p -> p.castingLinks.any { it in filmIds } }
            assertTrue("${d.name} : $linked personnes liées", linked >= 2)
        }
    }

    @Test fun costCurves() {
        val films = { deck: List<CardDef> -> deck.filterIsInstance<FilmDef>().map { it.cost }.toSet() }
        assertEquals(setOf(1, 2, 3), films(RealDecks.PALIER_1))
        assertEquals(setOf(1, 2, 3, 4, 5), films(RealDecks.FULL_CURVE))
    }

    @Test fun realDecksPlayAFullGameWithRoomEffects() {
        val ai = com.saturne.cut.domain.battle.ai.GreedyAi()
        for (a in RealDecks.all) for (b in RealDecks.all) {
            val end = com.saturne.cut.domain.battle.sim.GameRunner.play(a.cards, b.cards, ai, ai, RealBattleConfig.WITH_ROOMS, 7L)
            assertNotNull(end.outcome)
        }
    }

    @Test fun roomDrawUsesOnlyEnabledEffectsNeverNeutral() {
        val drawn = HashSet<RoomEffect>()
        repeat(300) { seed ->
            val s = com.saturne.cut.domain.battle.engine.BattleEngine.newGame(
                RealDecks.PALIER_1, RealDecks.FULL_CURVE, RealBattleConfig.WITH_ROOMS, Random(seed),
            )
            assertEquals(3, s.rooms.map { it.effect }.toSet().size)
            assertTrue(s.rooms.none { it.effect == RoomEffect.NEUTRAL })
            assertTrue(s.rooms.all { it.effect in RealBattleConfig.ENABLED_ROOM_EFFECTS })
            drawn += s.rooms.map { it.effect }
        }
        assertEquals(RealBattleConfig.ENABLED_ROOM_EFFECTS, drawn)
    }

    @Test fun roomInfoCoversEveryEffectAndRevealTurns() {
        for (e in RoomEffect.entries) {
            val info = RoomInfo.of(e)
            assertEquals(e, info.effect)
            assertTrue(info.cinemaName.isNotBlank() && info.effectText.isNotBlank() && info.emoji.isNotBlank())
        }
        assertEquals(RoomEffect.entries.toSet(), RoomInfo.IMPLEMENTED.toSet())
        assertEquals("IMAX : +1 ATK à tous les films et séries posés ici.", RoomInfo.of(RoomEffect.IMAX).effectText)
        assertEquals(listOf(1, 2, 3), (0..2).map { RoomInfo.revealTurn(it) })
    }
}
