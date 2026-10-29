package com.saturne.cut.data.repository

import android.content.Context
import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.CutDatabase
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

class LocalCardRepository(context: Context) {
    private val db by lazy { CutDatabase.create(context) }

    /**
     * Recherche et filtrage unifiés directement dans la base de données SQLite.
     * Si un filtre est vide (null), il est ignoré par la base.
     */
    suspend fun getCards(
        query: String = "",
        selectedKinds: Set<CardKind> = emptySet(),
        selectedRarities: Set<CardRarity> = emptySet()
    ): Result<List<CutCardModel>> = runCatching {

        // 1. Conversion des types (CardKind -> MediaTypeCode)
        val mediaTypesList = selectedKinds.map { kind ->
            when (kind) {
                CardKind.MOVIE -> MediaTypeCode.MOVIE
                CardKind.SERIES -> MediaTypeCode.TV
                CardKind.ACTOR, CardKind.DIRECTOR -> MediaTypeCode.PERSON
            }
        }

        // 2. Conversion des raretés (CardRarity -> rarity_id de 1 à 5)
        val rarityIdsList = selectedRarities.map { rarity ->
            rarity.ordinal + 1 // Common = 1, Rare = 2, Epic = 3, Legendary = 4, Mythic = 5
        }

        val trimmedQuery = query.trim()
        val hasQuery = if (trimmedQuery.isNotBlank()) 1 else 0
        val hasTypes = if (mediaTypesList.isNotEmpty()) 1 else 0
        val hasRarities = if (rarityIdsList.isNotEmpty()) 1 else 0

        // Appel de la requête SQL sécurisée avec drapeaux
        val entities = db.cardDao().getFilteredCards(
            query = trimmedQuery,
            hasQuery = hasQuery,
            mediaTypes = if (mediaTypesList.isEmpty()) listOf(-1) else mediaTypesList,
            hasTypes = hasTypes,
            rarityIds = if (rarityIdsList.isEmpty()) listOf(-1) else rarityIdsList,
            hasRarities = hasRarities,
            limit = 50
        )

        entities.map { it.toModel() }
    }.recoverCatching {
        throw IllegalStateException("Erreur lors de la lecture de la base de données : ${it.localizedMessage}", it)
    }

    private companion object {
        const val SEARCH_LIMIT = 50
    }
}

private fun CardEntity.toModel() = CutCardModel(
    id = "${mediaType}_$tmdbId",
    name = title,
    kind = when (mediaType) {
        MediaTypeCode.MOVIE -> CardKind.MOVIE
        MediaTypeCode.TV -> CardKind.SERIES
        else -> CardKind.ACTOR
    },
    rarity = CardRarity.entries[rarityId - 1],
    imageUrl = TmdbNetworkClient.buildPosterUrl(imagePath),
    subtitle = releaseYear?.toString(),
    mythRecord = mythicTitle,
    notorietyScore = notorietyScore
)