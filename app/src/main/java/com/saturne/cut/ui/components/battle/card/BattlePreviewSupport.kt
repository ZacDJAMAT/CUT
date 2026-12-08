package com.saturne.cut.ui.components.battle.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.saturne.cut.ui.components.battle.BattleColors
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/* Outils des aperçus Compose du combat : une face de carte d'exemple et le fond du plateau. */
// --- Aperçus ------------------------------------------------------------------------------------

internal fun previewFace(
    id: String = "p", title: String = "Inception", kind: CardKind = CardKind.MOVIE, rarity: CardRarity = CardRarity.RARE,
    cost: Int = 3, atk: Int = 4, pv: Int = 5, pvMax: Int = 5, status: CardStatus = CardStatus.ALIVE, bonus: PersonBonusUi? = null,
    atkBase: Int = atk, costBase: Int = cost, pvBase: Int = pvMax, stickers: List<StickerKind> = emptyList(),
) = CardFaceUi(id, title, null, cost, kind, rarity, atk, pv, pvMax, status, bonus, atkBase = atkBase, costBase = costBase, pvBase = pvBase, stickers = stickers)

@Composable
internal fun BattlePreviewSurface(content: @Composable () -> Unit) {
    Box(Modifier.background(BattleColors.Ink).padding(14.dp)) { content() }
}
