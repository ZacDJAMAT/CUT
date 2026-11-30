package com.saturne.cut.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.rememberFilmReelScroll

// Bloc pellicule de la carte CUT : perforations et affiche 2:3.

@Composable
internal fun FilmReelSection(
    imageUrl: String?,
    contentDescription: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    legendary: LegendaryRevealState? = null
) {
    // Les bords de la bobine défilent pendant la révélation légendaire, comme les images
    val reelScroll = rememberFilmReelScroll(active = legendary != null && legendary.playVideo && !legendary.finished)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF060509))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Perforations gauches de la pellicule
        FilmPerforations(
            color = accentColor,
            scroll = reelScroll,
            modifier = Modifier
                .width(12.dp)
                .aspectRatio(12f / 300f)
        )

        // Zone de l'affiche (Format 2:3)
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (legendary != null) {
                LegendaryPoster(
                    imageUrl = imageUrl,
                    contentDescription = contentDescription,
                    accentColor = accentColor,
                    state = legendary
                )
            } else if (imageUrl != null) {
                // Une même affiche demandée plus grande (aperçu d'une carte) montre d'abord celle déjà en mémoire : jamais de vide
                val context = LocalContext.current
                val request = remember(context, imageUrl) {
                    ImageRequest.Builder(context).data(imageUrl).memoryCacheKey(imageUrl).placeholderMemoryCacheKey(imageUrl).build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                NoImagePlaceholder()
            }
        }

        // Perforations droites de la pellicule
        FilmPerforations(
            color = accentColor,
            scroll = reelScroll,
            modifier = Modifier
                .width(12.dp)
                .aspectRatio(12f / 300f)
        )
    }
}

@Composable
private fun FilmPerforations(
    color: Color,
    modifier: Modifier = Modifier,
    /** Avancement (0..1) d'un cran de perforation vers le bas. */
    scroll: Float = 0f
) {
    Canvas(modifier = modifier) {
        val stepPx = 12.dp.toPx()
        val radiusPx = 1.6.dp.toPx()
        var currentY = 6.dp.toPx() + scroll * stepPx - stepPx
        while (currentY < size.height) {
            drawCircle(
                color = color.copy(alpha = 0.5f),
                radius = radiusPx,
                center = Offset(x = size.width / 2f, y = currentY)
            )
            currentY += stepPx
        }
    }
}
