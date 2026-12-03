package com.saturne.cut.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.CutDatabase
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.battleId
import com.saturne.cut.data.local.toBattleDef
import com.saturne.cut.data.local.toBuilderCard
import com.saturne.cut.data.local.toDeckCard
import com.saturne.cut.data.local.toVisual
import com.saturne.cut.data.local.user.DeckEntity
import com.saturne.cut.data.local.user.UserDatabase
import com.saturne.cut.domain.battle.fixtures.CardVisuals
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.deck.DeckBuilder
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.domain.deck.DeckStructure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Decks du joueur (base utilisateur) et lecture de leurs cartes (catalogue). Les règles de [DeckRules] sont appliquées ici. */
class DeckRepository(context: Context) {
    private val userDatabase = UserDatabase.getDatabase(context)
    private val deckDao = userDatabase.deckDao()
    private val collectionDao = userDatabase.collectionDao()
    private val catalog by lazy { CutDatabase.create(context) }

    fun observeDecks(): Flow<List<DeckEntity>> = deckDao.observeDecks()

    /** Ids des cartes possédées, mis à jour à chaque ajout à la collection. */
    fun observeOwnedCards() = collectionDao.observeAllCards()

    /** Cartes du catalogue par id ; la lecture est découpée pour rester sous la limite de variables de SQLite. */
    suspend fun cards(ids: Collection<Int>): Map<Int, CardEntity> = withContext(Dispatchers.IO) {
        ids.distinct().chunked(SQL_CHUNK).flatMap { catalog.cardDao().byIds(it) }.associateBy { it.id }
    }

    /** Liens de casting entre ces cartes : id de la personne -> ids des films et séries liés. */
    suspend fun castingLinks(ids: List<Int>): Map<Int, List<Int>> = withContext(Dispatchers.IO) {
        catalog.cardDao().linksAmong(ids).groupBy({ it.personCardId }, { it.workCardId })
    }

    suspend fun catalogPage(query: String, mediaTypes: List<Int>, costMask: Int, offset: Int, limit: Int): List<CardEntity> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            catalog.cardDao().deckCatalogPage(trimmed, if (trimmed.isEmpty()) 0 else 1, mediaTypes, if (mediaTypes.isEmpty()) 0 else 1, costMask, limit, offset)
        }

    /**
     * Le joueur a toujours ses [DeckStructure.MAX_DECKS] decks, vides au départ : les onglets de l'écran des decks sont fixes.
     * Complète ce qui manque et choisit le premier deck si aucun ne l'est. Sans effet quand tout est en place.
     */
    suspend fun ensureDecks() = userDatabase.withTransaction {
        val missing = DeckStructure.MAX_DECKS - deckDao.count()
        val now = System.currentTimeMillis()
        repeat(missing.coerceAtLeast(0)) { deckDao.insert(DeckEntity(name = "Deck", createdAt = now)) }
        if (deckDao.activeCount() == 0) deckDao.allDecks().firstOrNull()?.let { deckDao.setActive(it.id) }
    }

    /** Affiche ce deck dans l'éditeur : c'est aussi celui avec lequel on joue. */
    suspend fun setActive(deckId: Long) = deckDao.setActive(deckId)

    /** Ajoute une carte possédée si la structure l'accepte ; sinon ne change rien. */
    suspend fun addCard(deckId: Long, cardId: Int) {
        val ids = deckDao.byId(deckId)?.cardIdList() ?: return
        val byId = cards(ids + cardId)
        val card = byId[cardId]?.toDeckCard() ?: return
        userDatabase.withTransaction {
            // Relu dans la transaction : deux ajouts rapprochés ne doivent pas s'écraser
            val deck = deckDao.byId(deckId) ?: return@withTransaction
            if (collectionDao.getCollectedCardById(cardId.toString()) == null) return@withTransaction
            val current = deck.cardIdList()
            val known = byId + cards(current - byId.keys)
            if (DeckRules.addError(current.mapNotNull { known[it]?.toDeckCard() }, card) != null) return@withTransaction
            deckDao.update(deck.copy(cardIds = (current + cardId).joinToString(",")))
        }
    }

    suspend fun removeCard(deckId: Long, cardId: Int) = userDatabase.withTransaction {
        val deck = deckDao.byId(deckId) ?: return@withTransaction
        deckDao.update(deck.copy(cardIds = (deck.cardIdList() - cardId).joinToString(",")))
    }

    /** Remplace [outId] par la carte possédée [cardId] si la structure l'accepte ; sinon ne change rien. */
    suspend fun replaceCard(deckId: Long, outId: Int, cardId: Int) {
        val ids = deckDao.byId(deckId)?.cardIdList() ?: return
        val known = cards(ids + cardId)
        val card = known[cardId]?.toDeckCard() ?: return
        userDatabase.withTransaction {
            val deck = deckDao.byId(deckId) ?: return@withTransaction
            if (collectionDao.getCollectedCardById(cardId.toString()) == null) return@withTransaction
            val current = deck.cardIdList()
            val out = known[outId]?.toDeckCard() ?: return@withTransaction
            val swapped = DeckRules.replace(current.mapNotNull { known[it]?.toDeckCard() }, out, card) ?: return@withTransaction
            deckDao.update(deck.copy(cardIds = swapped.joinToString(",") { it.id.toString() }))
        }
    }

    /**
     * Remplit les cases libres du deck avec les meilleures cartes possédées ([DeckBuilder]) ; les cartes en place restent. Sans
     * effet si la collection ne suffit pas, ou si le deck a changé pendant le calcul.
     */
    suspend fun autoBuild(deckId: Long) {
        val before = deckDao.byId(deckId)?.cardIds ?: return
        val ids = deckDao.byId(deckId)?.cardIdList() ?: return
        val owned = collectionDao.observeAllCards().first().mapNotNull { it.id.toIntOrNull() }.toSet()
        val byId = cards(owned + ids)
        val allLinks = withContext(Dispatchers.IO) { catalog.cardDao().allLinks() }
        val built = withContext(Dispatchers.Default) {
            val links = allLinks.groupBy({ it.personCardId }, { it.workCardId })
            fun builderCard(id: Int) = byId[id]?.toBuilderCard(links[id].orEmpty())
            val current = ids.mapNotNull(::builderCard)
            if (current.size != ids.size) null else DeckBuilder.complete(current, owned.mapNotNull(::builderCard))
        } ?: return
        userDatabase.withTransaction {
            val deck = deckDao.byId(deckId) ?: return@withTransaction
            if (deck.cardIds != before) return@withTransaction
            deckDao.update(deck.copy(cardIds = built.joinToString(",") { it.id.toString() }))
        }
    }

    /** Retire toutes les cartes du deck. */
    suspend fun clear(deckId: Long) = userDatabase.withTransaction {
        deckDao.byId(deckId)?.let { deckDao.update(it.copy(cardIds = "")) }
    }

    /**
     * Deck prêt à jouer, ou null s'il est incomplet ou hors structure. Les personnes reçoivent les liens de casting réels avec
     * les films du deck, et les affiches sont enregistrées pour l'écran de partie.
     */
    suspend fun toBattleDeck(deck: DeckEntity, number: Int): NamedDeck? = withContext(Dispatchers.IO) {
        val ids = deck.cardIdList()
        val byId = cards(ids)
        val entities = ids.mapNotNull { byId[it] }
        if (entities.size != ids.size || !DeckRules.layout(entities.mapNotNull { it.toDeckCard() }).isComplete) return@withContext null
        val links = castingLinks(ids)
        val defs = entities
            .sortedWith(compareBy({ it.mediaType == MediaTypeCode.PERSON }, { it.cost }, { it.id }))
            .map { it.toBattleDef(castingWorkIds = links[it.id].orEmpty()) ?: return@withContext null }
        CardVisuals.register(entities.associate { battleId(it.id) to it.toVisual() })
        NamedDeck(playerDeckId(deck.id), "Deck $number", tier = 0, cards = defs)
    }

    companion object {
        private const val SQL_CHUNK = 900

        /** Identifiant de combat d'un deck du joueur, distinct de ceux des decks fournis avec l'app. */
        fun playerDeckId(id: Long): String = "player-$id"
    }
}
