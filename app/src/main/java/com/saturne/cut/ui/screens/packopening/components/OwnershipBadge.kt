package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OwnershipBadge(
    isNew: Boolean,
    ownedCount: Int,
    unlockedFullArt: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        unlockedFullArt -> Color(0xFFBF9A4A)
        isNew -> Color(0xFF2E7D32)
        else -> Color(0xFF373547)
    }
    val text = when {
        unlockedFullArt -> "★ FULL ART DÉBLOQUÉ (x$ownedCount)"
        isNew -> "NOUVEAU !"
        else -> "DOUBLON ($ownedCount/3 Full Art)"
    }

    Box(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
