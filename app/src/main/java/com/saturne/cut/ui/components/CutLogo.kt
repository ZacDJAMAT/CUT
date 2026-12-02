package com.saturne.cut.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.R

// Proportions du logo CUT (viewBox du SVG d'origine) ; lues aussi par la barre du haut pour aligner son titre
internal const val LOGO_ASPECT_RATIO = 1533.79f / 1812.5f

/**
 * Logo CUT (Cinema Ultimate Team) à une hauteur donnée, proportions respectées.
 * [contentDescription] vaut « CUT » par défaut ; `null` quand le logo est décoratif (un titre voisin dit déjà où l'on est).
 */
@Composable
fun CutLogo(
    modifier: Modifier = Modifier,
    height: Dp = 32.dp,
    contentDescription: String? = stringResource(R.string.logo_cut),
) {
    Image(
        painter = painterResource(id = R.drawable.logo_cut),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .height(height)
            .aspectRatio(LOGO_ASPECT_RATIO)
    )
}
