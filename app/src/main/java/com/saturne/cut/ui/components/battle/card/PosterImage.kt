package com.saturne.cut.ui.components.battle.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.effects.desaturate
import com.saturne.cut.ui.components.battle.fixedSp
import com.saturne.cut.ui.components.battle.posterInitials
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.theme.toPalette

fun CardKind.icon(): ImageVector = when (this) {
    CardKind.MOVIE -> Icons.Filled.Movie
    CardKind.SERIES -> Icons.Filled.Tv
    CardKind.ACTOR -> Icons.Filled.Person
    CardKind.DIRECTOR -> Icons.Filled.Videocam
}

fun CardSize.tmdbSize(): TmdbImageSize = when (this) {
    // Un seul palier pour le plateau et la main : un seul téléchargement par affiche, partagé par le cache disque
    CardSize.BOARD -> TmdbImageSize.W342
    CardSize.HAND -> TmdbImageSize.W342
    CardSize.DETAIL -> TmdbImageSize.W500
}

private val DesaturateFilter: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.08f) })

/**
 * Affiche de carte. Le fond de remplacement (dégradé de rareté, initiales, icône de type) est
 * toujours dessiné dessous : hors ligne ou pendant le chargement, rien de vide.
 * Utilise le singleton Coil de l'application (context.imageLoader), jamais un ImageLoader local.
 * Taille de décodage = taille d'affichage (pas de pleine résolution pour une miniature).
 */
@Composable
fun PosterImage(
    posterPath: String?,
    title: String,
    rarity: CardRarity,
    kind: CardKind,
    displayWidth: Dp,
    displayHeight: Dp,
    tmdbSize: TmdbImageSize,
    modifier: Modifier = Modifier,
    desaturate: Boolean = false,
) {
    val palette = remember(rarity) { rarity.toPalette() }
    val brush = remember(palette) { Brush.verticalGradient(listOf(palette.accent.copy(alpha = 0.9f), palette.background, Color.Black.copy(alpha = 0.85f).compositeOver(palette.background))) }
    val initials = remember(title) { posterInitials(title) }
    Box(modifier = modifier.background(brush), contentAlignment = Alignment.Center) {
        // Image de remplacement
        Icon(kind.icon(), contentDescription = null, tint = Color.White.copy(alpha = 0.22f), modifier = Modifier.size(displayWidth * 0.55f))
        Text(
            initials, color = Color.White.copy(alpha = 0.92f), fontWeight = FontWeight.Black,
            fontSize = fixedSp(displayWidth * 0.28f), maxLines = 1,
        )
        val url = remember(posterPath, tmdbSize) { TmdbNetworkClient.buildPosterUrl(posterPath, tmdbSize) }
        if (url != null && !LocalInspectionMode.current) {
            val context = LocalContext.current
            val density = LocalDensity.current
            val motion = rememberMotionEnabled()
            val request = remember(url, displayWidth, displayHeight, motion) {
                val w = with(density) { displayWidth.roundToPx() }
                val h = with(density) { displayHeight.roundToPx() }
                ImageRequest.Builder(context).data(url).size(Size(w, h)).crossfade(motion).build()
            }
            AsyncImage(
                model = request,
                imageLoader = context.imageLoader,
                contentDescription = null, // décrit par la carte
                contentScale = ContentScale.Crop,
                colorFilter = if (desaturate) DesaturateFilter else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
