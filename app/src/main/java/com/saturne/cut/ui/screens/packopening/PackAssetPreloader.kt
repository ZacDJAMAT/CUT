package com.saturne.cut.ui.screens.packopening

import android.content.Context
import coil.imageLoader
import coil.request.ImageRequest
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.data.repository.CardDetailsRepository
import com.saturne.cut.data.repository.LegendaryInfoRepository
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.backdropRequest
import com.saturne.cut.ui.screens.packopening.components.reveal.isHiddenRarity
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Pré-charge les affiches et fonds TMDB des 5 cartes dès que le sachet apparaît, via le chargeur d'images partagé
 * de l'application : celui qu'utilise `AsyncImage`, donc les cartes s'affichent depuis son cache.
 */
internal suspend fun preloadPackAssets(context: Context, pack: BoosterPackResult) = coroutineScope {
    val imageLoader = context.imageLoader
    pack.cards.forEach { card ->
        // Détails (pays, dates) calculés d'avance pour la révélation légendaire
        if (card.rarity.isHiddenRarity()) {
            launch { LegendaryInfoRepository.load(card) }
            // Image de fond affichée à la fin de la révélation
            launch {
                TmdbNetworkClient.buildBackdropUrl(CardDetailsRepository.load(card)?.backdropPath)?.let { url ->
                    imageLoader.enqueue(backdropRequest(context, url))
                }
            }
        }
        listOfNotNull(card.imageUrl, card.backdropUrl).forEach { url ->
            imageLoader.enqueue(ImageRequest.Builder(context).data(url).build())
        }
    }
}
