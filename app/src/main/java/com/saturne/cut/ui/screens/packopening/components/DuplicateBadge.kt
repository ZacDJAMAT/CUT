package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import java.text.NumberFormat
import java.util.Locale

private val BADGE_SHAPE = RoundedCornerShape(16.dp)
private val BADGE_FILL = Color(0xE6101410)
private val BADGE_BORDER = Color(0xFF8FB9A0)
private val BADGE_LABEL = Color(0xFFDCE8DF)
private val BILLET_SIZE_DP = 34.dp
/** Échelle de départ du rebond d'apparition. */
private const val INITIAL_SCALE = 0.6f
private val LABEL_SIZE_SP = 11.sp
private val AMOUNT_SIZE_SP = 22.sp
private val AMOUNT_GRADIENT = listOf(Color(0xFFFFFFFF), Color(0xFFCFE3D6))
private val AMOUNT_SHADOW = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), blurRadius = 3f)

/**
 * Badge « DOUBLON » d'une carte déjà possédée, sur deux lignes : le libellé, puis un billet et les billets gagnés (« +50 »).
 * Il s'affiche sur la carte au moment où elle explose.
 *
 * Il apparaît avec un léger rebond. Pas de version sans animation : la séquence qui l'affiche n'est pas jouée quand les
 * animations sont réduites.
 */
@Composable
fun DuplicateBadge(billets: Int, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(INITIAL_SCALE) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
    }
    val format = remember { NumberFormat.getIntegerInstance(Locale.FRANCE) }
    val description = stringResource(R.string.pack_duplicate_badge) + ", " +
        pluralStringResource(R.plurals.wallet_billets_description, billets, billets)
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .shadow(8.dp, BADGE_SHAPE)
            .background(BADGE_FILL, BADGE_SHAPE)
            .border(1.dp, BADGE_BORDER.copy(alpha = 0.6f), BADGE_SHAPE)
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.pack_duplicate_badge),
            color = BADGE_LABEL,
            fontSize = LABEL_SIZE_SP,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.6.sp,
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(R.drawable.ic_currency_billet),
                contentDescription = null,
                modifier = Modifier.padding(end = 4.dp).size(BILLET_SIZE_DP).clearAndSetSemantics {},
            )
            Text(
                "+${format.format(billets)}",
                style = TextStyle(
                    brush = Brush.verticalGradient(AMOUNT_GRADIENT),
                    fontSize = AMOUNT_SIZE_SP,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    shadow = AMOUNT_SHADOW,
                ),
                maxLines = 1,
            )
        }
    }
}
