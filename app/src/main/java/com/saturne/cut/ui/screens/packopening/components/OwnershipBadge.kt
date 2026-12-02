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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R

/** Taille du libellé, alignée sur les autres badges de carte de l'app. */
private val OWNERSHIP_BADGE_FONT_SIZE_SP = 12.sp

/**
 * Badge « NOUVELLE » affiché sur la carte en cours de révélation quand elle n'était pas encore possédée.
 * Sans nombre d'exemplaires : le système de doublons est abandonné.
 */
@Composable
fun OwnershipBadge(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF2E7D32))
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(
            text = stringResource(R.string.owned_badge_new),
            color = Color.White,
            fontSize = OWNERSHIP_BADGE_FONT_SIZE_SP,
            maxLines = 1,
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

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun OwnershipBadgesPreview() {
    Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OwnershipBadge()
        Box(modifier = Modifier.padding(12.dp)) {
            SummaryNewBadge()
        }
    }
}
