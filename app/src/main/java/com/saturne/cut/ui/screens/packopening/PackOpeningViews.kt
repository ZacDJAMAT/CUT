package com.saturne.cut.ui.screens.packopening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.screens.packopening.components.SealedBoosterPackView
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
    restingPackModifier: Modifier = Modifier,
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
            restingPackModifier = restingPackModifier,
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
