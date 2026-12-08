package com.saturne.cut.domain.battle.catalog

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.domain.deck.DeckStructure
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
        val mythics = MythicTestDecks.all.flatMap { it.cards }.filter { it.rarity == CardRarity.MYTHIC }
        val defs = (RealCardCatalog.all + mythics).distinctBy { it.id }
        for (def in defs) {
            val v = CardVisuals.find(def.id)
            assertNotNull("visuel manquant : ${def.id}", v)
            assertEquals(def.kind, v!!.kind)
            assertTrue(v.title.isNotBlank())
            assertTrue(v.imagePath.startsWith("/"))
            assertEquals(def.kind.isPerson, v.releaseYear == null)
        }
        assertEquals(defs.map { it.id }.toSet(), CardVisuals.all.keys)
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

    /**
     * Les 5 decks de l'IA : même palier (3) et même courbe de coûts, au maximum de chaque case de la structure de deck
     * (composition-decks.md), avec 3 légendaires (le film de coût 5 et les 2 personnes de coût 5) et 1 épique.
     */
    @Test fun fiveBalancedDecksShareTierAndCostCurve() {
        assertEquals(5, RealDecks.all.size)
        assertEquals(RealDecks.all.size, RealDecks.all.map { it.id }.toSet().size)
        assertTrue(RealDecks.all.all { it.tier == 5 })
        for (d in RealDecks.all) {
            val films = d.cards.filterIsInstance<FilmDef>()
            val persons = d.cards.filterIsInstance<PersonDef>()
            assertEquals(d.name, DeckStructure.FILM_MAX_COSTS, films.map { it.cost }.sorted())
            assertEquals(d.name, DeckStructure.PERSON_MAX_COSTS, persons.map { it.cost }.sorted())
            assertEquals("${d.name} : légendaires", 3, d.cards.count { it.rarity == CardRarity.LEGENDARY })
            assertEquals("${d.name} : épiques", 1, d.cards.count { it.rarity == CardRarity.EPIC })
            assertTrue("${d.name} : coûts par rareté", films.all { c ->
                when (c.rarity) {
                    CardRarity.COMMON -> c.cost == 1
                    CardRarity.RARE -> c.cost in 2..3
                    CardRarity.EPIC -> c.cost == 4
                    CardRarity.LEGENDARY -> c.cost == 5
                    else -> false
                }
            })
        }
    }

    /** Les decks de l'IA respectent la structure imposée au joueur. */
    @Test fun aiDecksFollowTheDeckStructure() {
        for (d in RealDecks.all) {
            val cards = d.cards.mapIndexed { i, c ->
                DeckCard(i, isPerson = c.kind.isPerson, cost = c.cost, isMythic = c.rarity == CardRarity.MYTHIC)
            }
            assertTrue(d.name, DeckRules.layout(cards).isComplete)
        }
    }

    /** Chacun des 5 decks d'équilibrage a au moins 2 films liés à une de ses personnes : le casting joue dans leurs parties. */
    @Test fun balanceDecksHaveActiveCastingLinks() {
        for (d in RealDecks.all) {
            val persons = d.cards.filterIsInstance<PersonDef>()
            val linkedFilms = d.cards.filterIsInstance<FilmDef>().filter { f -> persons.any { f.id in it.castingLinks } }
            assertTrue("${d.name} : films liés ${linkedFilms.map { it.id }}", linkedFilms.size >= 2)
        }
    }

    /** Les 5 decks ont des styles différents : le deck de PV a au moins 1,4 fois les PV du deck d'ATK, et inversement pour l'ATK. */
    @Test fun balanceDecksDifferByFilmProfile() {
        fun films(id: String) = RealDecks.all.first { it.id == id }.cards.filterIsInstance<FilmDef>()
        val wall = films("muraille"); val blockbusters = films("blockbusters")
        assertTrue(wall.sumOf { it.pv } >= 1.4 * blockbusters.sumOf { it.pv })
        assertTrue(blockbusters.sumOf { it.atk } >= 1.4 * wall.sumOf { it.atk })
        // Chaque deck a son propre jeu de films (pas de deck qui en reprend un autre)
        val sets = RealDecks.all.map { d -> d.cards.filterIsInstance<FilmDef>().map { it.id }.toSet() }
        for (i in sets.indices) for (j in i + 1 until sets.size) assertTrue("decks $i et $j trop proches", (sets[i] intersect sets[j]).size <= 2)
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

    @Test fun roomShortTextsFitOnTheStela() {
        RoomEffect.entries.forEach { e ->
            val text = RoomInfo.of(e).shortText
            // Convention : texte plus long choisi par l'utilisateur
            val max = if (e == RoomEffect.CONVENTION) 33 else RoomInfo.SHORT_TEXT_MAX
            assertTrue("$e : « $text »", text.length in 1..max)
        }
    }

    @Test fun spentRoomEffects() {
        val config = BattleConfig()
        fun spent(e: RoomEffect, turn: Int, finished: Boolean = false) = RoomRules.isEffectSpent(e, turn, finished, config)
        assertTrue(spent(RoomEffect.PIRACY, 1))
        assertTrue(!spent(RoomEffect.SCRIPT_LEAK, 6, finished = true))
        assertTrue(!spent(RoomEffect.REMAKE, 4) && spent(RoomEffect.REMAKE, 5))
        assertTrue(!spent(RoomEffect.MATINEE, 3) && spent(RoomEffect.MATINEE, 4))
        assertTrue(!spent(RoomEffect.TRAVELING_CINEMA, 4) && spent(RoomEffect.TRAVELING_CINEMA, 5))
        assertTrue(!spent(RoomEffect.CRITIC, 6) && spent(RoomEffect.CRITIC, 6, finished = true))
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
