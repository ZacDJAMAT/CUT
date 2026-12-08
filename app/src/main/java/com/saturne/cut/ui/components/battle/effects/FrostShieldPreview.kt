package com.saturne.cut.ui.components.battle.effects

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.previewFace
import kotlinx.coroutines.delay

/*
 * Aperçus du bouclier de givre de Temps figé : le verre apparaît sur la carte, tient, puis éclate en éclats qui tournent et tombent.
 * « en boucle » rejoue le cycle complet sur plusieurs cartes (mode interactif ou appareil) ; « étapes » fige quatre instants côte à côte.
 * Dans le jeu, les éclats sont découpés par la bordure de la carte.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val PAUSE_MILLIS = 700L

private val sampleCards = listOf(
    previewFace(id = "frost-a", title = "Matrix", rarity = CardRarity.MYTHIC, atk = 48, pv = 27, pvMax = 27, cost = 6),
    previewFace(id = "frost-b", title = "Inception", rarity = CardRarity.RARE),
    previewFace(id = "frost-c", title = "Le Parrain", rarity = CardRarity.EPIC, atk = 7, pv = 9, pvMax = 9, cost = 4),
)

/** Une carte et son bouclier piloté par [elapsedMs]. */
@Composable
private fun FrozenCard(face: CardFaceUi, size: CardSize, elapsedMs: () -> Float) {
    Box {
        BattleCard(face, size)
        FrostShield(elapsedMs, corner = 8.dp, seed = face.id.hashCode(), modifier = Modifier.matchParentSize())
    }
}

@Composable
private fun ShieldLoop(size: CardSize) {
    val elapsed = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            elapsed.snapTo(0f)
            elapsed.animateTo(FROST_TOTAL_MS, tween(FROST_TOTAL_MS.toInt(), easing = LinearEasing))
            delay(PAUSE_MILLIS)
        }
    }
    BattlePreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { sampleCards.forEach { FrozenCard(it, size) { elapsed.value } } }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, uiMode = NIGHT, name = "Bouclier de givre : se brise, en boucle (main)")
@Composable private fun ShieldLoopHandPreview() = ShieldLoop(CardSize.HAND)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, uiMode = NIGHT, name = "Bouclier de givre : se brise, en boucle (plateau)")
@Composable private fun ShieldLoopBoardPreview() = ShieldLoop(CardSize.BOARD)

/** Quatre instants : verre intact, éclair du choc, éclats en vol, derniers éclats qui s'effacent. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, uiMode = NIGHT, name = "Bouclier de givre : étapes de la brisure")
@Composable
private fun ShieldStepsPreview() {
    val steps = listOf(
        "Intact" to FROST_SHATTER_AT_MS - 100f,
        "Éclair" to FROST_SHATTER_AT_MS + FROST_SHATTER_MS * 0.08f,
        "Éclats" to FROST_SHATTER_AT_MS + FROST_SHATTER_MS * 0.45f,
        "S'efface" to FROST_SHATTER_AT_MS + FROST_SHATTER_MS * 0.8f,
    )
    BattlePreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            steps.forEach { (label, elapsed) ->
                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FrozenCard(sampleCards[0], CardSize.BOARD) { elapsed }
                    Text(label, color = MatrixPale, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}
