package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.theme.toPalette

/** [modifier] : si [sized] est faux, l'appelant impose la taille (la taille de booster n'est plus appliquée). */
@Composable
fun CutCardBack(rarity: CardRarity, modifier: Modifier = Modifier, sized: Boolean = true) {
    val palette = rarity.toPalette()

    Box(
        modifier = modifier
            .then(if (sized) Modifier.width(CardDimensions.Width).aspectRatio(CardDimensions.ASPECT_RATIO) else Modifier)
            .shadow(18.dp, RoundedCornerShape(CardDimensions.Corner))
            .clip(RoundedCornerShape(CardDimensions.Corner))
            .background(palette.background)
            .padding(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFF0C0A12))
                .border(2.dp, palette.accent.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CARTE MYSTÈRE",
                color = palette.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )

            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(palette.background.copy(alpha = 0.3f))
                    .border(2.dp, palette.accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CUT",
                    color = palette.accent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Serif
                )
            }

            Text(
                text = rarity.label.uppercase(),
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
        }
    }
}
