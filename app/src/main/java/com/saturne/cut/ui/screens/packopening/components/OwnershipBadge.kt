package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Badge affiché sur la carte en cours de révélation dans le pack.
 * Prend le texte "NEW" pour les nouvelles cartes et se place en haut au milieu.
 */
@Composable
fun OwnershipBadge(
    isNew: Boolean,
    ownedCount: Int = 1,
    modifier: Modifier = Modifier,
    text: String = if (isNew) "NEW" else "×$ownedCount"
) {
    val bgColor = if (isNew) Color(0xFF2E7D32) else Color(0xFF2B283A)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp
        )
    }
}

/**
 * Pastille verte affichée en haut à droite des nouvelles cartes lors du résumé du pack.
 */
@Composable
fun SummaryNewBadge(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(12.dp)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Color(0xFF2E7D32))
            .border(1.5.dp, Color.White, CircleShape)
    )
}

/**
 * Pastille affichée en haut à droite des cartes en doublon lors du résumé du pack,
 * indiquant le nombre d'exemplaires possédés (ex: ×2).
 */
@Composable
fun SummaryDuplicateBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF2B283A))
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "×$count",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 12.sp
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun OwnershipBadgesPreview() {
    Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OwnershipBadge(isNew = true)
        Box(modifier = Modifier.padding(12.dp)) {
            SummaryNewBadge()
        }
        Box(modifier = Modifier.padding(12.dp)) {
            SummaryDuplicateBadge(count = 2)
        }
    }
}
