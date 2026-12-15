package com.saturne.cut.tools.ai

import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.toBattleDef
import com.saturne.cut.data.local.toBuilderCard
import com.saturne.cut.data.local.toDeckCard
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.deck.BuilderCard
import com.saturne.cut.domain.deck.DeckGenerator
import com.saturne.cut.domain.deck.DeckPool
import com.saturne.cut.domain.deck.DeckRecipe
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.domain.deck.PoolEntry
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.tools.balance.BalancePool
import kotlin.random.Random

/**
 * Decks variés du banc d'essai des IA : vraies cartes de la base, converties comme dans l'app (`toBattleDef`, donc avec
 * capacités mythiques, sagas et liens de casting), au coût maximum de chaque case (composition-decks.md).
 * Les synergies et les mythiques sont forcées dans une partie des decks pour que les parties les fassent jouer.
 * Ce ne sont PAS les recettes des niveaux de difficulté.
 */
class AiBenchDecks private constructor(
    private val cards: Map<Int, CardEntity>,
    private val links: Map<Int, List<Int>>,
) {
    private val mythicRarity = CardRarity.MYTHIC.ordinal + 1
    private val plain = cards.values.filter { it.rarityId != mythicRarity }.sortedBy { it.id }
    val mythics: List<CardEntity> = cards.values.filter { it.rarityId == mythicRarity }.sortedBy { it.id }
    private val films: Map<Int, List<CardEntity>> = plain.filter { it.mediaType != MediaTypeCode.PERSON }.groupBy { it.cost!! }
    private val persons: Map<Int, List<CardEntity>> = plain.filter { it.mediaType == MediaTypeCode.PERSON }.groupBy { it.cost!! }
    private val sagas: List<List<CardEntity>> = plain.filter { it.sagaId != null }.groupBy { it.sagaId }.values.filter { it.size >= 2 }

    /** Cartes d'un deck, films puis personnes. Déterministe pour un [random] donné. */
    fun draw(random: Random): List<CardEntity> {
        val filmSlots = DeckStructure.FILM_MAX_COSTS
        val chosen = arrayOfNulls<CardEntity>(filmSlots.size)
        val used = HashSet<Int>()

        /** Met [card] dans une case libre à son coût exact ; faux s'il n'y en a pas. */
        fun place(card: CardEntity, cost: Int = card.cost!!): Boolean {
            val slot = filmSlots.indices.firstOrNull { chosen[it] == null && filmSlots[it] == cost }
            if (slot == null || !used.add(card.id)) return false
            chosen[slot] = card
            return true
        }

        val people = DeckStructure.PERSON_MAX_COSTS.map { max -> persons.getValue(max).filter { it.id !in used }.random(random).also { used += it.id } }

        if (random.nextDouble() < MYTHIC_SHARE) {
            val mythic = mythics.random(random)
            // La mythique de coût 6 entre dans la plus grosse case de films
            place(mythic, mythic.cost!!.coerceAtMost(filmSlots.max()))
        }
        var linked = 0
        for (person in people.shuffled(random)) {
            if (linked == MAX_LINKED_FILMS) break
            val works = links[person.id].orEmpty().mapNotNull { cards[it] }.filter { it.rarityId != mythicRarity }.shuffled(random)
            if (works.any { place(it) }) linked++
        }
        if (random.nextDouble() < SAGA_SHARE) {
            var placed = 0
            for (film in sagas.random(random).shuffled(random)) if (placed < 2 && place(film)) placed++
        }
        for (i in filmSlots.indices) if (chosen[i] == null) {
            chosen[i] = films.getValue(filmSlots[i]).filter { it.id !in used }.random(random).also { used += it.id }
        }
        val deck = chosen.map { it!! } + people
        check(DeckRules.layout(deck.map { it.toDeckCard()!! }).isComplete) { "deck hors structure : ${deck.map { it.id }}" }
        return deck
    }

    /** Collection de [size] cartes distinctes, tirées uniformément. */
    fun collection(size: Int, random: Random): List<CardEntity> =
        cards.values.sortedBy { it.id }.shuffled(random).take(size)

    /** Deck rempli au hasard dans [owned], case par case ; null si une case n'a aucune carte. */
    fun randomDeck(owned: List<CardEntity>, random: Random): List<CardEntity>? {
        val deck = ArrayList<CardEntity>()
        for (slot in DeckStructure.slots.sortedBy { it.maxCost }) {
            val current = deck.map { it.toDeckCard()!! }
            deck += owned.filter { DeckRules.accepts(slot, it.toDeckCard()!!) && DeckRules.addError(current, it.toDeckCard()!!) == null }
                .randomOrNull(random) ?: return null
        }
        return deck
    }

    fun builderCard(card: CardEntity): BuilderCard = card.toBuilderCard(links[card.id].orEmpty())!!

    /** Définitions de combat, avec les liens de casting entre les cartes du deck (comme `DeckRepository.toBattleDeck`). */
    fun battle(deck: List<CardEntity>): List<CardDef> {
        val inDeck = deck.mapTo(HashSet()) { it.id }
        return deck.map { it.toBattleDef(castingWorkIds = links[it.id].orEmpty().filter { id -> id in inDeck })!! }
    }

    fun drawBattle(random: Random): List<CardDef> = battle(draw(random))

    /** Définitions de combat d'un deck donné par identifiants de la base. */
    fun battleOf(ids: List<Int>): List<CardDef> = battle(ids.map { cards.getValue(it) })

    /** Les cartes de la base vues par le générateur de decks des niveaux. */
    val pool: DeckPool by lazy {
        DeckPool.fromNotoriety(cards.values.map { PoolEntry(it.toDeckCard()!!, it.notorietyScore ?: 0.0, it.sagaId, links[it.id].orEmpty()) })
    }

    fun ofRecipe(recipe: DeckRecipe, random: Random): List<CardDef> =
        battle(DeckGenerator.generate(pool, recipe, random).map { cards.getValue(it.id) })

    companion object {
        const val MYTHIC_SHARE = 0.5
        const val SAGA_SHARE = 0.5
        const val MAX_LINKED_FILMS = 2

        fun load(): AiBenchDecks {
            val cards = BalancePool.queryCsv(
                "ai-bench-ranked-cards.csv",
                "SELECT id, media_type, rarity_id, cost, atk, pv, actor_bonus, director_bonus, saga_id, release_year, person_role, notoriety_score " +
                    "FROM cards WHERE cost IS NOT NULL ORDER BY id",
            ).associate { line ->
                val f = line.split(',')
                val id = f[0].toInt()
                id to CardEntity(
                    id = id, tmdbId = 0, mediaType = f[1].toInt(), title = "c$id", releaseYear = f[9].toIntOrNull(), imagePath = "",
                    rarityId = f[2].toInt(), notorietyScore = f[11].toDouble(), voteAverage = null, voteCount = null, mythicTitle = null, mythicDescription = null,
                    cost = f[3].toInt(), atk = f[4].toIntOrNull(), pv = f[5].toIntOrNull(), actorBonus = f[6].toIntOrNull(),
                    directorBonus = f[7].toIntOrNull(), sagaId = f[8].toIntOrNull(), personRole = f[10].toIntOrNull(),
                )
            }
            val links = BalancePool.queryCsv("ai-bench-links.csv", "SELECT person_card_id, work_card_id FROM card_links ORDER BY person_card_id, work_card_id")
                .map { it.split(',') }.groupBy({ it[0].toInt() }, { it[1].toInt() })
            return AiBenchDecks(cards, links)
        }
    }
}
