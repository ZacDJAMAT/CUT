package com.saturne.cut.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.R

// Proportions du logo CUT (viewBox du SVG d'origine)
private const val LOGO_ASPECT_RATIO = 1533.79f / 1812.5f

/** Logo CUT (Cinema Ultimate Team) à une hauteur donnée, proportions respectées. */
@Composable
fun CutLogo(
    modifier: Modifier = Modifier,
    height: Dp = 32.dp
) {
    Image(
        painter = painterResource(id = R.drawable.logo_cut),
        contentDescription = "CUT",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .height(height)
            .aspectRatio(LOGO_ASPECT_RATIO)
    )
}
