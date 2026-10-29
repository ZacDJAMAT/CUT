package com.saturne.cut.data.repository

import android.content.Context
import com.saturne.cut.data.local.CardDrawer
import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.CutDatabase
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.toFtsPrefixQuery
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

/** Même contrat que [CardRepository], mais lit la base pré-packagée `cut_database.db` (aucun appel API). */
class LocalCardRepository(context: Context) {
    private val db by lazy { CutDatabase.create(context) }
    private val drawer by lazy { CardDrawer(db.cardDao()) }

    /** Un pack de 14 cartes tirées selon les poids de rareté. */
    suspend fun fetchSampleCards(): Result<List<CutCardModel>> = access {
        drawer.drawPack(PACK_SIZE).map { it.toModel() }
    }

    suspend fun searchCards(query: String): Result<List<CutCardModel>> = access {
        val fts = query.toFtsPrefixQuery() ?: return@access emptyList()
        db.cardDao().search(fts, SEARCH_LIMIT).map { it.toModel() }
    }

    private suspend fun <T> access(block: suspend () -> T): Result<T> = runCatching { block() }.recoverCatching {
        throw IllegalStateException(
            "Base locale illisible (${it.localizedMessage}). Vérifiez que assets/databases/cut_database.db existe " +
                "(tools/data_pipeline) et que son identity_hash correspond au schéma Room.",
            it,
        )
    }

    private companion object {
        const val PACK_SIZE = 14
        const val SEARCH_LIMIT = 40
    }
}

private fun CardEntity.toModel() = CutCardModel(
    id = "${mediaType}_$tmdbId",
    name = title,
    kind = when (mediaType) {
        MediaTypeCode.MOVIE -> CardKind.MOVIE
        MediaTypeCode.TV -> CardKind.SERIES
        else -> CardKind.ACTOR // la base ne distingue pas acteur/réalisateur
    },
    rarity = CardRarity.entries[rarityId - 1],
    imageUrl = TmdbNetworkClient.buildPosterUrl(imagePath),
    subtitle = releaseYear?.toString(),
    mythRecord = mythicTitle,
    notorietyScore = notorietyScore
)
