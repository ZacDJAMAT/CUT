package com.saturne.cut.ui.screens.packopening

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.screens.packopening.components.SealedBoosterPackView
import com.saturne.cut.ui.screens.packopening.components.TopGachaHud
import com.saturne.cut.ui.screens.packopening.components.animations.rememberPackSpotlight

internal object PackOpeningColors {
    val Background = Color(0xFF0A090F)
    val Gold = Color(0xFFBF9A4A)
    val ErrorText = Color(0xFFF0B8B0)
}

/**
 * Sachet scellé, recréé à chaque nouveau pack ([key]) pour repartir d'un état neuf (lévitation, découpe, ouverture).
 * Voir [SealedBoosterPackView] pour les rappels. Le projecteur est obtenu au-dessus de la clé et partagé : son shader
 * n'est compilé qu'une fois pour tous les packs.
 */
@Composable
internal fun SealedPackLayer(
    pack: BoosterPackResult,
    onCutTick: () -> Unit,
    onCut: () -> Unit,
    onOpened: (skipped: Boolean) -> Unit,
    onExited: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
) {
    val spotlight = rememberPackSpotlight()
    key(pack) {
        SealedBoosterPackView(
            bestRarity = pack.packGlowRarity,
            spotlight = spotlight,
            onCutTick = onCutTick,
            onCut = onCut,
            onOpened = onOpened,
            onExited = onExited,
            onFocusChange = onFocusChange,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun LoadingPoolView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(color = PackOpeningColors.Gold)
        Text(text = "Préparation des bobines TMDB...", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
    }
}

@Composable
internal fun PoolErrorView(message: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = message ?: "Erreur inconnue", color = PackOpeningColors.ErrorText, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text("Réessayer")
        }
    }
}

@Composable
internal fun FadingHud(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        TopGachaHud(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        )
    }
}

@Composable
internal fun SkipToSummaryButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        TextButton(onClick = onClick, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
            Text("PASSER", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(4.dp))
            Icon(imageVector = Icons.Default.FastForward, contentDescription = "Passer", modifier = Modifier.height(16.dp))
        }
    }
}
