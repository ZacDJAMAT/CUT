package com.saturne.cut.data.repository

import com.saturne.cut.domain.collection.TitleSearch
import android.content.Context
import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.CutDatabase
import com.saturne.cut.data.local.KindFilterCode
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.PersonRoleCode
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.collection.CardGroupCount
import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.StarterSlot
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.Dispatchers
import java.util.Collections
import kotlinx.coroutines.withContext

data class CardWeight(val id: Int, val weight: Double)

/** Sous la limite historique de 999 paramètres de SQLite (Android 10 et moins). */
private const val MAX_IDS_PER_QUERY = 500

class LocalCardRepository(context: Context) {
    private val db by lazy { CutDatabase.create(context) }
    private var cachedWeightedPool: Map<CardRarity, List<CardWeight>>? = null
    /** Pools par type de pack ; la clé `null` est le catalogue complet. Synchronisé : lu depuis plusieurs fils d'I/O. */
    private val cachedRarityIds: MutableMap<PackFamily?, Map<CardRarity, List<Int>>> =
        Collections.synchronizedMap(HashMap())

    suspend fun loadWeightedPool(): Result<Map<CardRarity, List<CardWeight>>> = withContext(Dispatchers.IO) {
        runCatching {
            cachedWeightedPool?.let { return@runCatching it }

            val dao = db.cardDao()
            val pool = CardRarity.entries.associateWith { rarity ->
                val rarityId = rarity.ordinal + 1
                val tuples = dao.getIdAndNotorietyByRarity(rarityId)

                tuples.map { (id, notorietyScore) ->
                    val score = notorietyScore ?: 10.0
                    val weight = 1.0 / (1.0 + (score / 100.0))
                    CardWeight(id = id, weight = weight.coerceAtLeast(0.01))
                }
            }
            cachedWeightedPool = pool
            pool
        }
    }

    /**
     * Identifiants groupés par rareté, du catalogue complet ([family] null, packs gratuits) ou des cartes d'un type de
     * pack. Une rareté sans carte de ce type a une liste vide (voir `PackRules.forPool`).
     * Temps d'exécution : < 5 ms grâce à l'index couvrant `idx_cards_rarity`.
     */
    suspend fun getOrLoadRarityIdPool(family: PackFamily? = null): Result<Map<CardRarity, List<Int>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                cachedRarityIds[family]?.let { return@runCatching it }

                val dao = db.cardDao()
                val mediaType = family?.mediaType()
                val pool = CardRarity.entries.associateWith { rarity ->
                    val rarityId = rarity.ordinal + 1 // 1 = COMMON ... 5 = MYTHIC
                    if (mediaType == null) dao.idsByRarity(rarityId) else dao.idsByRarityAndType(rarityId, mediaType)
                }
                cachedRarityIds[family] = pool
                pool
            }
        }

    /** Identifiants des cartes qui respectent une case de pack de départ (lecture seule). */
    suspend fun starterCandidates(slot: StarterSlot): List<Int> = withContext(Dispatchers.IO) {
        val (mediaType, personRole) = when (slot.kind) {
            CardKind.MOVIE -> MediaTypeCode.MOVIE to null
            CardKind.SERIES -> MediaTypeCode.TV to null
            CardKind.ACTOR -> MediaTypeCode.PERSON to PersonRoleCode.ACTOR
            CardKind.DIRECTOR -> MediaTypeCode.PERSON to PersonRoleCode.DIRECTOR
        }
        db.cardDao().idsForStarterSlot(slot.rarity.ordinal + 1, mediaType, personRole, slot.maxCost)
    }

    suspend fun getCardKinds(): Result<Map<Int, CardKind>> = withContext(Dispatchers.IO) {
        runCatching {
            db.cardDao().getAllCardMediaTypes().associate { tuple ->
                val kind = when (tuple.mediaType) {
                    MediaTypeCode.MOVIE -> CardKind.MOVIE
                    MediaTypeCode.TV -> CardKind.SERIES
                    else -> CardKind.ACTOR
                }
                tuple.id to kind
            }
        }
    }

    /**
     * Hydrate uniquement les 5 cartes gagnantes d'un booster en préservant l'ordre exact des slots.
     */
    suspend fun getCardsBySqlIds(ids: List<Int>): List<CutCardModel> = withContext(Dispatchers.IO) {
        val entitiesById = db.cardDao().byIds(ids).associateBy { it.id }
        ids.mapNotNull { id -> entitiesById[id]?.toModel() }
    }

    /**
     * Cartes complètes pour des identifiants de la collection (texte), dans leur ordre ; un identifiant inconnu du catalogue est ignoré.
     * Par tranches : SQLite limite le nombre de paramètres d'une requête `IN (...)` sur les anciens Android.
     */
    suspend fun getCardsByCollectionIds(ids: List<String>): List<CutCardModel> =
        ids.mapNotNull { it.toIntOrNull() }.chunked(MAX_IDS_PER_QUERY).flatMap { getCardsBySqlIds(it) }

    /** Codes de filtre du catalogue (voir [KindFilterCode]) : acteurs et réalisateurs sont filtrés séparément. */
    private fun kindsToMediaTypes(kinds: Set<CardKind>): List<Int> = kinds.map { kind ->
        when (kind) {
            CardKind.MOVIE -> KindFilterCode.MOVIE
            CardKind.SERIES -> KindFilterCode.TV
            CardKind.ACTOR -> KindFilterCode.ACTOR
            CardKind.DIRECTOR -> KindFilterCode.DIRECTOR
        }
    }

    /** Taille du catalogue par rareté et par type (total de la progression de la collection). */
    suspend fun catalogGroupCounts(): List<CardGroupCount> = withContext(Dispatchers.IO) {
        db.cardDao().catalogGroupCounts()
    }

    /** Nombre total de cartes du catalogue correspondant aux filtres. */
    suspend fun countCatalogCards(
        query: String,
        selectedKinds: Set<CardKind>,
        selectedRarities: Set<CardRarity>
    ): Int = withContext(Dispatchers.IO) {
        val mediaTypes = kindsToMediaTypes(selectedKinds)
        val rarityIds = selectedRarities.map { it.ordinal + 1 }
        val trimmed = query.trim()
        db.cardDao().countFilteredCards(
            query = TitleSearch.globPattern(trimmed),
            hasQuery = if (trimmed.isNotBlank()) 1 else 0,
            mediaTypes = mediaTypes.ifEmpty { listOf(-1) },
            hasTypes = if (mediaTypes.isNotEmpty()) 1 else 0,
            rarityIds = rarityIds.ifEmpty { listOf(-1) },
            hasRarities = if (rarityIds.isNotEmpty()) 1 else 0
        )
    }

    /** Charge une page du catalogue complet (possédées ou non). */
    suspend fun getCatalogPage(
        query: String,
        selectedKinds: Set<CardKind>,
        selectedRarities: Set<CardRarity>,
        sortBy: String,
        limit: Int,
        offset: Int
    ): List<CutCardModel> = withContext(Dispatchers.IO) {
        val mediaTypes = kindsToMediaTypes(selectedKinds)
        val rarityIds = selectedRarities.map { it.ordinal + 1 }
        val trimmed = query.trim()
        db.cardDao().getFilteredCardsPage(
            query = TitleSearch.globPattern(trimmed),
            hasQuery = if (trimmed.isNotBlank()) 1 else 0,
            mediaTypes = mediaTypes.ifEmpty { listOf(-1) },
            hasTypes = if (mediaTypes.isNotEmpty()) 1 else 0,
            rarityIds = rarityIds.ifEmpty { listOf(-1) },
            hasRarities = if (rarityIds.isNotEmpty()) 1 else 0,
            sortBy = sortBy,
            limit = limit,
            offset = offset
        ).map { it.toModel() }
    }

    /**
     * Recherche et filtrage unifiés directement dans la base de données SQLite.
     * Si un filtre est vide (null), il est ignoré par la base.
     */
    suspend fun getCards(
        query: String = "",
        selectedKinds: Set<CardKind> = emptySet(),
        selectedRarities: Set<CardRarity> = emptySet(),
    ): Result<List<CutCardModel>> = runCatching {

        val mediaTypesList = kindsToMediaTypes(selectedKinds)

        val rarityIdsList = selectedRarities.map { rarity ->
            rarity.ordinal + 1
        }

        val trimmedQuery = query.trim()
        val hasQuery = if (trimmedQuery.isNotBlank()) 1 else 0
        val hasTypes = if (mediaTypesList.isNotEmpty()) 1 else 0
        val hasRarities = if (rarityIdsList.isNotEmpty()) 1 else 0

        val entities = db.cardDao().getFilteredCards(
            query = trimmedQuery,
            hasQuery = hasQuery,
            mediaTypes = mediaTypesList.ifEmpty { listOf(-1) },
            hasTypes = hasTypes,
            rarityIds = rarityIdsList.ifEmpty { listOf(-1) },
            hasRarities = hasRarities,
            limit = 50
        )

        entities.map { it.toModel() }
    }.recoverCatching {
        throw IllegalStateException("Erreur lors de la lecture de la base de données : ${it.localizedMessage}", it)
    }
}

/** Colonne `media_type` des cartes d'un type de pack. */
private fun PackFamily.mediaType(): Int = when (this) {
    PackFamily.MOVIES -> MediaTypeCode.MOVIE
    PackFamily.SERIES -> MediaTypeCode.TV
    PackFamily.PEOPLE -> MediaTypeCode.PERSON
}

private fun CardEntity.toModel() = CutCardModel(
    id = id.toString(),
    name = title,
    kind = when (mediaType) {
        MediaTypeCode.MOVIE -> CardKind.MOVIE
        MediaTypeCode.TV -> CardKind.SERIES
        else -> if (personRole == PersonRoleCode.DIRECTOR) CardKind.DIRECTOR else CardKind.ACTOR
    },
    rarity = CardRarity.entries.getOrElse((rarityId - 1).coerceAtLeast(0)) { CardRarity.COMMON },
    imageUrl = TmdbNetworkClient.buildPosterUrl(imagePath),
    subtitle = releaseYear?.toString(),
    mythRecord = mythicTitle,
    mythDescription = mythicDescription,
    notorietyScore = notorietyScore,
    tmdbId = tmdbId,
    releaseDate = releaseDate,
    genres = genres?.split('|')?.filter { it.isNotBlank() }.orEmpty(),
    birthDate = birthDate,
    deathDate = deathDate,
    birthPlace = birthPlace
)